package com.stockbbs.crawler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockbbs.model.Comment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 东方财富股吧评论爬虫。
 *
 * API:
 *   POST https://guba.eastmoney.com/api/getData
 *   ?code={stockCode}&path=reply/api/Reply/ArticleNewReplyList
 *
 *   请求体 (application/x-www-form-urlencoded):
 *   param=postid%3D{postId}%26sort%3D1%26sorttype%3D1%26p%3D{page}%26ps%3D{pageSize}
 *   &plat=Web&path=reply%2Fapi%2FReply%2FArticleNewReplyList&env=2&origin=&version=2022&product=Guba
 *
 * 热门评论:
 *   path=reply/api/Reply/ArticleHotReply
 *   param=postid%3D{postId}
 *
 * ⚠️  注意: 评论接口需要携带浏览器 cookie (session/验证), 无 cookie 时返回推荐股列表。
 *    建议配合浏览器自动化 (Selenium/Puppeteer) 先获取 cookie，或使用已登录的 Cookie 注入 RestTemplate。
 */
@Component
public class CommentCrawler {

    private static final Logger log = LoggerFactory.getLogger(CommentCrawler.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String REPLY_LIST_PATH = "reply/api/Reply/ArticleNewReplyList";
    private static final String HOT_REPLY_PATH = "reply/api/Reply/ArticleHotReply";

    private static final int DEFAULT_PAGE_SIZE = 30;
    private static final int MAX_PAGES = 5; // 单帖最多爬 5 页评论

    private final RestTemplate restTemplate;
    private final CookieManager cookieManager;
    private volatile String lastFailureReason;

    public CommentCrawler(RestTemplate restTemplate, CookieManager cookieManager) {
        this.restTemplate = restTemplate;
        this.cookieManager = cookieManager;
    }

    public String getLastFailureReason() {
        return lastFailureReason;
    }

    /**
     * 爬取指定帖子的评论列表。
     *
     * @param stockCode  股票代码
     * @param postId     帖子 ID (post_id / articleId)
     * @return 评论列表，可能在无 cookie 时返回空
     */
    public List<Comment> fetchComments(String stockCode, String postId) {
        return fetchComments(stockCode, postId, 1, DEFAULT_PAGE_SIZE);
    }

    /**
     * 带分页的评论爬取。
     */
    public List<Comment> fetchComments(String stockCode, String postId, int startPage, int pageSize) {
        if (stockCode == null || stockCode.isBlank() || postId == null || postId.isBlank()) {
            lastFailureReason = "缺少股票代码或帖子 ID";
            return List.of();
        }

        lastFailureReason = null;
        List<Comment> allComments = new ArrayList<>();
        for (int page = startPage; page <= MAX_PAGES; page++) {
            List<Comment> batch = fetchReplyListPage(stockCode, postId, page, pageSize);
            if (batch.isEmpty()) {
                log.info("[comment-crawl] stockCode={} postId={} page={}: empty, stopping",
                        stockCode, postId, page);
                break;
            }
            allComments.addAll(batch);
            log.info("[comment-crawl] stockCode={} postId={} page={}: got {} comments",
                    stockCode, postId, page, batch.size());

            if (batch.size() < pageSize) {
                break; // 最后一页
            }
        }
        return allComments;
    }

    /**
     * 爬取单个帖子的热门评论。
     */
    public List<Comment> fetchHotComments(String stockCode, String postId) {
        if (stockCode == null || stockCode.isBlank() || postId == null || postId.isBlank()) {
            lastFailureReason = "缺少股票代码或帖子 ID";
            return List.of();
        }

        lastFailureReason = null;
        String url = buildGetDataUrl(stockCode, HOT_REPLY_PATH);
        String body = buildParamBody("postid=" + postId, HOT_REPLY_PATH);

        log.info("[comment-crawl] hot stockCode={} postId={}", stockCode, postId);
        try {
            String response = postGetData(url, body);
            return parseReplyResponse(response, stockCode, postId, true);
        } catch (Exception ex) {
            log.warn("[comment-crawl] hot failed stockCode={} postId={} error={}",
                    stockCode, postId, ex.getMessage());
            return List.of();
        }
    }

    // ==================== 内部方法 ====================

    private List<Comment> fetchReplyListPage(String stockCode, String postId, int page, int pageSize) {
        String url = buildGetDataUrl(stockCode, REPLY_LIST_PATH);

        String paramStr = "postid=" + postId + "&sort=1&sorttype=1&p=" + page + "&ps=" + pageSize;
        String body = buildParamBody(paramStr, REPLY_LIST_PATH);

        log.debug("[comment-crawl] POST url={} body={}", url, body);
        try {
            String response = postGetData(url, body);
            return parseReplyResponse(response, stockCode, postId, false);
        } catch (Exception ex) {
            log.warn("[comment-crawl] page failed stockCode={} postId={} page={} error={}",
                    stockCode, postId, page, ex.getMessage());
            return List.of();
        }
    }

    /**
     * 解析回复 API 的 JSON 响应。
     *
     * 有 cookie 时的预期格式:
     *   {"re":true,"result":[{"replyId":"...","content":"...","author":"...",...}]}
     *
     * 无 cookie 时的 fallback 返回:
     *   {"re":true,"result":[{"security":"1$xxx$...","star":false},...]}  ← 推荐股列表
     */
    private List<Comment> parseReplyResponse(String response, String stockCode, String postId, boolean isHot) {
        if (response == null || response.isBlank()) {
            return List.of();
        }

        try {
            JsonNode root = MAPPER.readTree(response);
            JsonNode result = firstArray(root, "result", "re");

            if (result.isMissingNode() || !result.isArray() || result.isEmpty()) {
                lastFailureReason = "评论接口返回为空，可能帖子暂无可见评论或接口限制访问";
                log.debug("[comment-crawl] empty result for stockCode={} postId={}", stockCode, postId);
                return List.of();
            }

            // 检测是否为推荐股列表（无 cookie fallback）
            if (isRecommendationList(result.get(0))) {
                log.warn("[comment-crawl] received recommendation list instead of comments — "
                        + "cookie/session may be invalid for stockCode={} postId={}", stockCode, postId);
                return List.of();
            }

            List<Comment> comments = new ArrayList<>();
            for (JsonNode item : result) {
                Comment comment = parseCommentItem(item, stockCode, postId, isHot);
                if (comment != null) {
                    comments.add(comment);
                }
            }
            return comments;
        } catch (Exception ex) {
            log.warn("[comment-crawl] parse failed stockCode={} postId={} error={}",
                    stockCode, postId, ex.getMessage());
            return List.of();
        }
    }

    /**
     * 检测返回的是否为推荐股列表而非评论列表。
     * 推荐股条目格式: {"security":"1$600519$123","star":false}
     */
    private boolean isRecommendationList(JsonNode item) {
        return item.has("security") && item.has("star")
                && !item.has("replyId") && !item.has("content");
    }

    private Comment parseCommentItem(JsonNode item, String stockCode, String postId, boolean isHot) {
        try {
            Comment comment = new Comment();

            // replyId — 兼容多种字段名
            String replyId = orEmpty(item, "replyId", "reply_id", "id", "commentId", "comment_id");
            if (replyId.isEmpty()) return null; // 必须有 ID
            comment.setReplyId(replyId);

            comment.setPostFid(postId);
            comment.setStockCode(stockCode);

            // 作者
            comment.setAuthor(orEmpty(item, "author", "nick_name", "userName", "uname",
                    "replyer_name", "replyName"));
            if (comment.getAuthor().isEmpty()) {
                comment.setAuthor(item.path("reply_user").path("user_nickname").asText(""));
            }

            // 用户 ID
            comment.setUserId(orEmpty(item, "userId", "user_id"));

            // 内容
            comment.setContent(orEmpty(item, "content", "reply_content", "text", "body", "reply_text"));

            // 时间
            comment.setReplyTime(orEmpty(item, "replyTime", "post_time", "create_time",
                    "reply_time", "reply_publish_time", "time"));

            // 点赞
            comment.setLikeCount(firstInt(item, "likeCount", "like_count", "reply_like_count"));

            // 是否热评
            comment.setIsHot(isHot ? 1 : firstBoolInt(item, "isHot", "reply_is_top"));
            if (isHot) comment.setIsHot(1);

            // 是否楼主
            comment.setIsAuthor(firstBoolInt(item, "isAuthor", "reply_is_author"));

            // 楼层
            comment.setReplyFloor(firstInt(item, "replyFloor", "floor"));

            // 回复某人
            comment.setParentReplyId(orEmpty(item, "parentReplyId", "parent_reply_id", "replyId_parent"));
            comment.setReplyToName(orEmpty(item, "replyToName", "reply_to", "replyTo"));

            comment.setCollectTime(LocalDateTime.now());
            comment.setUpdateTime(LocalDateTime.now());

            return comment;
        } catch (Exception ex) {
            log.debug("[comment-crawl] skip item due to parse error: {}", ex.getMessage());
            return null;
        }
    }

    // ==================== HTTP 请求 ====================

    private String postGetData(String url, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.set("Accept", "application/json, text/plain, */*");
        headers.set("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
        headers.set("Referer", "https://guba.eastmoney.com/");
        headers.set("X-Requested-With", "XMLHttpRequest");

        String cookie = cookieManager.getCookie();
        if (cookie != null && !cookie.isBlank()) {
            headers.set(HttpHeaders.COOKIE, cookie);
        }

        HttpEntity<String> entity = new HttpEntity<>(body, headers);
        ResponseEntity<String> resp = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
        String bodyResult = resp.getBody();
        return bodyResult != null ? bodyResult : "";
    }

    // ==================== 工具方法 ====================

    private static String buildGetDataUrl(String stockCode, String path) {
        return "https://guba.eastmoney.com/api/getData?code=" + stockCode + "&path=" + path;
    }

    private static String buildParamBody(String paramValue, String path) {
        // param 值需要 URL-encode
        String encodedParam = paramValue.replace("=", "%3D").replace("&", "%26");
        String encodedPath = path.replace("/", "%2F");
        return "param=" + encodedParam
                + "&plat=Web&path=" + encodedPath
                + "&env=2&origin=&version=2022&product=Guba";
    }

    private static JsonNode firstArray(JsonNode node, String... fields) {
        for (String f : fields) {
            JsonNode value = node.path(f);
            if (value.isArray()) return value;
        }
        return MAPPER.missingNode();
    }

    private static int firstInt(JsonNode node, String... fields) {
        for (String f : fields) {
            if (node.has(f) && !node.path(f).isNull()) {
                return node.path(f).asInt(0);
            }
        }
        return 0;
    }

    private static int firstBoolInt(JsonNode node, String... fields) {
        for (String f : fields) {
            if (node.has(f) && !node.path(f).isNull()) {
                JsonNode value = node.path(f);
                return value.isBoolean() ? (value.asBoolean() ? 1 : 0) : value.asInt(0);
            }
        }
        return 0;
    }

    private static String orEmpty(JsonNode node, String... fields) {
        for (String f : fields) {
            if (node.has(f) && !node.path(f).isNull()) {
                String v = node.path(f).asText("");
                if (!v.isEmpty()) return v;
            }
        }
        return "";
    }
}
