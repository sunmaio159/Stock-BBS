package com.stockbbs.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.stockbbs.crawler.CrawlRateLimiter;
import com.stockbbs.model.Post;
import com.stockbbs.service.CrawlerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * East Money Guba crawler - 2026-06 new API.
 *
 * New API: GET gbcdn.dfcfw.com/gbapi/webarticlelist_api_HighQuality_Articlelist.js
 * ?ps=20&p=1&code={stockCode}
 * Returns JS variable: var NAME={"ret":[...],"rc":1,"count":N,...};
 * Post array is under resultJson.path("ret").
 */
@Service
public class GubaCrawlerService implements CrawlerService {

    private static final Logger log = LoggerFactory.getLogger(GubaCrawlerService.class);

    // ==================== New API (2026-06) ====================
    private static final String NEW_LIST_API =
            "https://gbcdn.dfcfw.com/gbapi/webarticlelist_api_HighQuality_Articlelist.js"
            + "?ps=%d&p=%d&code=%s";

    private static final String DETAIL_API =
            "https://push2.eastmoney.com/api/query/guba/get_article_content?"
            + "article_id=%s";

    private static final String HTML_LIST_PAGE =
            "https://guba.eastmoney.com/list,%s.html";

    private static final String HTML_LATEST_REPLY_PAGE =
            "https://guba.eastmoney.com/list,%s_%d.html";

    private static final String HTML_LATEST_POST_PAGE =
            "https://guba.eastmoney.com/list,%s,%d.html";

    private static final int MAX_RETRIES = 3;
    private static final int RETRY_BASE_MS = 2000;
    private static final int LIST_PAGE_SIZE = 30;
    private static final int LIST_MAX_PAGES = 2;

    private static final String[] USER_AGENTS = {
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:127.0) Gecko/20100101 Firefox/127.0",
            "Mozilla/5.0 (Linux; Android 14; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36",
    };

    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Pattern ARTICLE_LIST_PATTERN =
            Pattern.compile("var\\s+article_list\\s*=\\s*(\\{.*?\\})\\s*;", Pattern.DOTALL);

    private final RestTemplate restTemplate;
    private final CrawlRateLimiter rateLimiter;
    private final Executor crawlExecutor;
    private final ObjectMapper objectMapper;
    private final Random random = new Random();
    private final Cache detailCache;
    private final Map<String, Map<String, Object>> lastCrawlStats = new ConcurrentHashMap<>();

    public GubaCrawlerService(RestTemplate restTemplate,
                              CrawlRateLimiter rateLimiter,
                              @Qualifier("crawlExecutor") Executor crawlExecutor,
                              CacheManager cacheManager) {
        this.restTemplate = restTemplate;
        this.rateLimiter = rateLimiter;
        this.crawlExecutor = crawlExecutor;
        this.objectMapper = new ObjectMapper();
        this.detailCache = cacheManager.getCache("detailContent");
    }

    @PostConstruct
    public void init() {
        restTemplate.getInterceptors().add(new UserAgentInterceptor());
    }

    // ==================== Public API ====================

    @Override
    public List<Post> crawlPosts(String stockCode) throws Exception {
        log.info("[crawl] start stockCode={}", stockCode);

        List<JsonNode> latestPostItems = fetchListFromNewApi(stockCode);
        List<JsonNode> htmlItems = fetchListFromHtmlPage(stockCode);
        Map<String, JsonNode> mergedItems = new LinkedHashMap<>();
        mergeItems(mergedItems, latestPostItems, null);
        mergeItems(mergedItems, htmlItems, null);
        List<JsonNode> items = new ArrayList<>(mergedItems.values());
        if (items.isEmpty()) {
            log.warn("[crawl] no posts for stockCode={}", stockCode);
            return Collections.emptyList();
        }

        // Pass 1: build Post objects from list (no I/O)
        List<Post> posts = items.parallelStream()
                .map(item -> buildPost(item, stockCode))
                .collect(Collectors.toList());

        // Pass 2: concurrently pre-fetch full content for posts with empty content
        List<CompletableFuture<Void>> detailFutures = posts.stream()
                .filter(p -> p.getContent() == null || p.getContent().isBlank())
                .filter(p -> p.getFid() != null && !p.getFid().isBlank())
                .map(p -> CompletableFuture.runAsync(() -> {
                    String detail = fetchDetailContent(p.getFid());
                    if (detail != null && !detail.isBlank()) {
                        p.setContent(detail);
                    }
                }, crawlExecutor))
                .toList();

        CompletableFuture.allOf(detailFutures.toArray(new CompletableFuture[0]))
            .exceptionally(ex -> {
                log.warn("[crawl] detail fetch partial failure: {}", ex.getMessage());
                return null;
            })
            .join();

        log.info("[crawl] stockCode={} done posts={} details={}", stockCode, posts.size(), detailFutures.size());
        return posts;
    }

    @Override
    public List<Post> crawlAll(List<String> stockCodes) throws Exception {
        List<Post> all = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (String stockCode : stockCodes) {
            if (stockCode == null || stockCode.isBlank()) {
                skipped.add(stockCode);
                continue;
            }
            try {
                List<Post> posts = crawlPosts(stockCode.trim());
                all.addAll(posts);
            } catch (Exception ex) {
                log.warn("[crawl] crawlAll skip stockCode={} error={}", stockCode, ex.getMessage());
                skipped.add(stockCode);
            }
        }
        log.info("[crawl] crawlAll done requested={} skipped={} totalPosts={}",
                stockCodes.size(), skipped.size(), all.size());
        return all;
    }

    @Override
    public Map<String, Object> getLastCrawlStats(String stockCode) {
        return lastCrawlStats.getOrDefault(stockCode, Map.of());
    }

    @Override
    public String getSource() {
        return "eastmoney_guba_api";
    }

    // ==================== New API ====================

    private List<JsonNode> fetchListFromNewApi(String stockCode) throws Exception {
        Map<String, JsonNode> deduped = new LinkedHashMap<>();
        for (int page = 1; page <= LIST_MAX_PAGES; page++) {
            String url = String.format(NEW_LIST_API, LIST_PAGE_SIZE, page, stockCode);
            log.info("[crawl-new] GET url={}", url);

            String raw = fetchWithRetry(url, "list:" + stockCode + ":page:" + page);
            if (raw == null || raw.isBlank()) {
                log.warn("[crawl-new] stockCode={} page={} got empty response", stockCode, page);
                continue;
            }

            String jsonStr = stripJsVariableAssignment(raw);
            log.info("[crawl-new] page={} rawLen={} jsonPrefix={}", page, raw.length(),
                    jsonStr.substring(0, Math.min(120, jsonStr.length())));

            JsonNode root = objectMapper.readTree(jsonStr);
            int rc = root.path("rc").asInt(0);
            int count = root.path("count").asInt(0);
            String msg = root.path("me").asText("");

            if (rc == 0 && count == 0) {
                log.info("[crawl-new] stockCode={} page={} no posts rc={} count={} msg={}",
                        stockCode, page, rc, count, msg);
                continue;
            }

            if (rc != 1 && rc != 0) {
                log.warn("[crawl-new] stockCode={} page={} unexpected rc={} msg={}", stockCode, page, rc, msg);
            }

            mergeItems(deduped, extractListItems(root, stockCode, "new-page-" + page), "LATEST_POST");
        }
        List<JsonNode> items = new ArrayList<>(deduped.values());
        lastCrawlStats.put(stockCode, Map.of(
                "latestReply", Map.of("label", "最新评论", "fetched", 0, "pages", LIST_MAX_PAGES),
                "latestPost", Map.of("label", "最新发帖", "fetched", items.size(), "pages", LIST_MAX_PAGES),
                "uniqueFetched", items.size()
        ));
        log.info("[crawl-new] stockCode={} parsed {} unique items from first {} pages", stockCode, items.size(), LIST_MAX_PAGES);
        return items;
    }

    private List<JsonNode> fetchListFromHtmlPage(String stockCode) throws Exception {
        Map<String, JsonNode> deduped = new LinkedHashMap<>();
        Map<String, JsonNode> latestReply = new LinkedHashMap<>();
        Map<String, JsonNode> latestPost = new LinkedHashMap<>();
        for (int page = 1; page <= LIST_MAX_PAGES; page++) {
            fetchHtmlListPage(stockCode, String.format(HTML_LATEST_REPLY_PAGE, stockCode, page),
                    "html-reply-page-" + page, latestReply, "LATEST_REPLY");
            fetchHtmlListPage(stockCode, String.format(HTML_LATEST_POST_PAGE, stockCode, page),
                    "html-post-page-" + page, latestPost, "LATEST_POST");
        }
        mergeItems(deduped, new ArrayList<>(latestPost.values()), null);
        mergeItems(deduped, new ArrayList<>(latestReply.values()), null);
        if (deduped.isEmpty()) {
            fetchHtmlListPage(stockCode, String.format(HTML_LIST_PAGE, stockCode), "html-default", deduped, "LATEST_POST");
        }
        List<JsonNode> items = new ArrayList<>(deduped.values());
        lastCrawlStats.put(stockCode, Map.of(
                "latestReply", Map.of("label", "最新评论", "fetched", latestReply.size(), "pages", LIST_MAX_PAGES),
                "latestPost", Map.of("label", "最新发帖", "fetched", latestPost.size(), "pages", LIST_MAX_PAGES),
                "uniqueFetched", items.size()
        ));
        log.info("[crawl-html] stockCode={} parsed {} unique items from reply/post first {} pages",
                stockCode, items.size(), LIST_MAX_PAGES);
        return items;
    }

    private void fetchHtmlListPage(String stockCode, String url, String label, Map<String, JsonNode> deduped, String postSource) throws Exception {
        log.info("[crawl-html] GET label={} url={}", label, url);
        String raw = fetchWithRetry(url, label + ":" + stockCode);
        if (raw == null || raw.isBlank()) {
            log.warn("[crawl-html] stockCode={} label={} got empty response", stockCode, label);
            return;
        }

        Matcher matcher = ARTICLE_LIST_PATTERN.matcher(raw);
        if (!matcher.find()) {
            log.warn("[crawl-html] stockCode={} label={} article_list missing", stockCode, label);
            return;
        }

        JsonNode root = objectMapper.readTree(matcher.group(1));
        mergeItems(deduped, extractListItems(root, stockCode, label), postSource);
    }

    private void mergeItems(Map<String, JsonNode> target, List<JsonNode> items, String postSource) {
        for (JsonNode item : items) {
            String fid = orEmpty(item, "post_id", "articleno", "article_id");
            if (fid.isBlank()) {
                continue;
            }
            JsonNode sourceItem = withPostSource(item, postSource);
            JsonNode existing = target.get(fid);
            if (existing == null) {
                target.put(fid, sourceItem);
            } else {
                mergePostSource(existing, sourceItem.path("post_source").asText(""));
            }
        }
    }

    private JsonNode withPostSource(JsonNode item, String postSource) {
        if (postSource == null || postSource.isBlank()) {
            return item;
        }
        ObjectNode copy = item.deepCopy();
        copy.put("post_source", postSource);
        return copy;
    }

    private void mergePostSource(JsonNode item, String postSource) {
        if (!(item instanceof ObjectNode objectNode) || postSource == null || postSource.isBlank()) {
            return;
        }
        String existing = objectNode.path("post_source").asText("");
        if (existing.isBlank()) {
            objectNode.put("post_source", postSource);
        } else if (!List.of(existing.split(",")).contains(postSource)) {
            objectNode.put("post_source", existing + "," + postSource);
        }
    }

    private List<JsonNode> extractListItems(JsonNode root, String stockCode, String source) {
        // Try "ret" first (standard API response field), fallback to "re" for legacy compatibility
        JsonNode ret = root.path("ret");
        if (ret.isMissingNode() || !ret.isArray()) {
            ret = root.path("re");
        }
        if (ret.isMissingNode() || !ret.isArray() || ret.isEmpty()) {
            log.warn("[crawl-{}] stockCode={} ret/re empty/missing", source, stockCode);
            return Collections.emptyList();
        }

        List<JsonNode> items = new ArrayList<>();
        for (JsonNode item : ret) {
            items.add(item);
        }
        return items;
    }

    // ==================== Post building ====================

    private Post buildPost(JsonNode item, String stockCode) {
        Post post = new Post();

        // fid: compatible with old/new field names
        String fid = orEmpty(item, "post_id", "articleno", "article_id");
        post.setFid(fid);

        // title
        post.setTitle(orEmpty(item, "post_title", "title", "subject"));

        // author - prefer post_user.user_nickname (2026-06 format), fallback old field
        JsonNode userNode = item.path("post_user");
        String author = "";
        if (!userNode.isMissingNode() && userNode.isObject()) {
            author = userNode.path("user_nickname").asText("");
        }
        if (author.isEmpty()) {
            author = orEmpty(item, "user_nick", "author", "uname");
        }
        post.setAuthor(author);

        post.setContent(orEmpty(item, "post_content", "content"));

        // reads/comments/likes
        post.setReadCount(firstInt(item, "post_click_count", "post_read_count", "read_count"));
        post.setCommentCount(firstInt(item, "post_comment_count", "comment_count"));
        post.setLikeCount(firstInt(item, "post_like_count", "like_count"));

        // publish time
        post.setPublishTime(parsePublishTime(item));

        post.setStockCode(stockCode);
        post.setPostSource(orEmpty(item, "post_source"));
        post.setCollectTime(LocalDateTime.now());
        post.setUpdateTime(LocalDateTime.now());

        return post;
    }

    private static String orEmpty(JsonNode node, String... fields) {
        for (String f : fields) {
            String v = node.path(f).asText("");
            if (!v.isEmpty()) return v;
        }
        return "";
    }

    private static int firstInt(JsonNode node, String... fields) {
        for (String f : fields) {
            int v = node.path(f).asInt(0);
            if (v != 0) return v;
        }
        return 0;
    }

    // ==================== Detail content (Fallback) ====================

    private String fetchDetailContent(String articleId) {
        // 查缓存
        if (detailCache != null) {
            Cache.ValueWrapper cached = detailCache.get(articleId);
            if (cached != null) {
                String cachedContent = (String) cached.get();
                if (cachedContent != null) return cachedContent;
            }
        }

        String detailUrl = String.format(DETAIL_API, articleId);
        try {
            String detailJson = restTemplate.getForObject(detailUrl, String.class);
            if (detailJson == null || detailJson.isBlank()) return "";
            JsonNode root = objectMapper.readTree(detailJson);
            JsonNode data = root.path("data");
            String content = data.path("post_content").asText("");
            log.info("[crawl-detail] fid={} contentLen={}", articleId, content.length());

            // 写缓存 (非空内容才缓存)
            if (detailCache != null && !content.isBlank()) {
                detailCache.put(articleId, content);
            }
            return content;
        } catch (Exception ex) {
            log.warn("[crawl-detail] fid={} failed: {}", articleId, ex.getMessage());
            return "";
        }
    }

    // ==================== Network ====================

    private String fetchWithRetry(String url, String label) throws Exception {
        int attempt = 0;
        Exception lastException;
        do {
            attempt++;
            rateLimiter.acquire();
            try {
                String response = restTemplate.getForObject(url, String.class);
                rateLimiter.recordSuccess();
                return response;
            } catch (Exception ex) {
                lastException = ex;
                int statusCode = extractStatusCode(ex);
                log.warn("[crawl-retry] {} attempt={}/{} failed statusCode={} url={}",
                        label, attempt, MAX_RETRIES, statusCode,
                        url.substring(0, Math.min(100, url.length())));

                if (statusCode == 403 || statusCode == 429) {
                    rateLimiter.recordFailure();
                }

                long delay = (statusCode == 403 || statusCode == 429)
                        ? RETRY_BASE_MS * (1L << attempt) * 2L
                        : RETRY_BASE_MS * (1L << attempt);

                if (attempt < MAX_RETRIES) {
                    log.info("[crawl-retry] {} waiting {}ms", label, delay);
                    sleep(delay);
                }
            }
        } while (attempt < MAX_RETRIES);

        throw new RuntimeException("[crawl-retry] " + label
                + " failed after " + MAX_RETRIES + " retries, last url=" + url, lastException);
    }

    private int extractStatusCode(Exception ex) {
        if (ex instanceof org.springframework.web.client.HttpServerErrorException e) {
            return e.getStatusCode().value();
        }
        if (ex instanceof org.springframework.web.client.HttpClientErrorException e) {
            return e.getStatusCode().value();
        }
        if (ex instanceof org.springframework.web.client.ResourceAccessException e) {
            return e.getMessage().contains("timed out") ? 0 : 503;
        }
        // 最后尝试从消息中解析
        String msg = ex.getMessage();
        if (msg != null) {
            try {
                for (String part : msg.split(" ")) {
                    part = part.trim();
                    if (part.matches("\\d{3}")) return Integer.parseInt(part);
                }
            } catch (Exception ignored) {}
        }
        return 0;
    }

    // ==================== Utilities ====================

    public static String stripJsVariableAssignment(String js) {
        if (js == null || js.isBlank()) return "{}";
        int start = js.indexOf('{');
        if (start < 0) return "{}";

        int endBrace = js.lastIndexOf('}');
        if (endBrace < start) return "{}";

        int semiAfter = js.indexOf(';', endBrace + 1);
        int end = (semiAfter > endBrace) ? endBrace + 1 : js.length();

        return js.substring(start, end);
    }

    private LocalDateTime parsePublishTime(JsonNode item) {
        String[] tsFields = {"post_publish_time", "post_time", "publish_time", "create_time"};
        for (String field : tsFields) {
            JsonNode tsNode = item.path(field);
            if (!tsNode.isMissingNode() && tsNode.canConvertToLong()) {
                long ts = tsNode.asLong();
                if (ts > 1_000_000_000_000L) ts = ts / 1000;
                if (ts > 1_000_000_000L) {
                    return LocalDateTime.ofInstant(Instant.ofEpochSecond(ts), ZoneId.of("Asia/Shanghai"));
                }
            }
        }

        String[] strFields = {"post_display_time", "display_time", "create_time_str"};
        for (String field : strFields) {
            String timeStr = item.path(field).asText("");
            if (!timeStr.isEmpty()) {
                try {
                    return LocalDateTime.parse(timeStr, TIMESTAMP_FORMATTER);
                } catch (Exception ignored) {}
                try {
                    return LocalDateTime.parse(timeStr, DateTimeFormatter.ISO_DATE_TIME);
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private void sleep(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
    }

    // ==================== User-Agent Interceptor ====================

    private class UserAgentInterceptor implements ClientHttpRequestInterceptor {
        @Override
        public ClientHttpResponse intercept(org.springframework.http.HttpRequest request,
                                            byte[] body,
                                            org.springframework.http.client.ClientHttpRequestExecution execution)
                throws IOException {
            String ua = USER_AGENTS[random.nextInt(USER_AGENTS.length)];
            request.getHeaders().set("User-Agent", ua);
            request.getHeaders().set("Accept", "application/json, text/plain, */*");
            request.getHeaders().set("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
            request.getHeaders().set("Referer", "https://guba.eastmoney.com/");
            return execution.execute(request, body);
        }
    }
}
