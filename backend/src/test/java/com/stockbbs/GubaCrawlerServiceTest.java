package com.stockbbs;

import com.stockbbs.crawler.CrawlRateLimiter;
import com.stockbbs.model.Post;
import com.stockbbs.service.impl.GubaCrawlerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * GubaCrawlerServiceTest —— mock RestTemplate, 适配 2026-06 新 API 格式。
 *
 * 新版 API 返回格式:
 *   var webarticlelist_api_HighQuality_Articlelist={"ret":[...],"rc":1,"count":N,...};
 *   需要通过 stripJsVariableAssignment 清洗。
 */
@ExtendWith(MockitoExtension.class)
class GubaCrawlerServiceTest {

    // ---- 新版 API Mock: 包含 ret 字段 + JS 变量包裹 ----
 private static final String MOCK_LIST_JSON = """
 var webarticlelist_api_HighQuality_Articlelist={"ret":[
 {"post_id":"100001","post_title":"标题1","post_user":{"user_nickname":"作者A"},"post_publish_time":1718001000,"post_content":"内容A","post_click_count":100,"post_comment_count":5,"post_like_count":20},
 {"post_id":"100002","post_title":"利好公告","post_user":{"user_nickname":"作者B"},"post_publish_time":1717992000,"post_content":"内容B","post_click_count":200,"post_comment_count":10,"post_like_count":50}
 ],"rc":1,"count":2,"me":"操作成功","hot_articles":[],"apis":0,"bar_rank":0,"stockbar_fans_count":0,"popularity":null,"loc_ext":null,"ret_ad":[],"ret_ad_type":[],"bar_info":{},"bar_name":"贵州茅台吧","bar_code":"600519","stockbar_desc":"","classic_reply":0,"intelligent_reply":0,"cachetag":null};
 """;

 private static final String MOCK_LIST_EMPTY_JSON = """
 var webarticlelist_api_HighQuality_Articlelist={"ret":[],"rc":0,"count":0,"me":"该吧还没有帖子","hot_articles":[],"apis":0,"bar_rank":0,"stockbar_fans_count":0,"popularity":null,"loc_ext":null,"ret_ad":[],"ret_ad_type":[],"bar_info":{},"bar_name":"","bar_code":"999999","stockbar_desc":"","classic_reply":0,"intelligent_reply":0,"cachetag":null};
 """;

    private static final String MOCK_LIST_RE_JSON = """
 var webarticlelist_api_HighQuality_Articlelist={"bar_info":{"ShortName":"贵州茅台"},"re":[
 {"post_id":"200001","post_title":"re字段标题","post_user":{"user_nickname":"作者C"},"post_publish_time":1718001000,"post_click_count":88,"post_comment_count":6,"post_like_count":3}
 ],"rc":1,"count":1,"me":"操作成功"};
 """;

    private static final String MOCK_HTML_LIST = """
        <!doctype html><html><body><script>
        var article_list={"re":[
        {"post_id":"300001","post_title":"HTML兜底标题","post_user":{"user_nickname":"作者D"},"post_publish_time":1718001000,"post_content":"HTML内容","post_click_count":12,"post_comment_count":4,"post_like_count":2}
        ],"count":1};
        </script></body></html>
        """;

    // ---- 旧版 API Mock (fallback 测试用) ----
    private static final String MOCK_OLD_LIST_JSON = """
        {"data":{"list":[
            {"post_id":"100001","post_title":"标题1","user_nick":"作者A","post_publish_time":1718001000,"post_content":"内容A","post_read_count":100,"post_comment_count":5,"post_like_count":20}
        ]}};
        """;

    private static final String MOCK_DETAIL_JSON = """
        {"data":{"post_content":"这是一段详细的帖子内容。"}}
        """;

    private static final CacheManager cacheManager = new ConcurrentMapCacheManager("detailContent");

    @Mock
    private RestTemplate restTemplate;

    private GubaCrawlerService crawler;
    private GubaCrawlerService emptyListCrawler;
    private GubaCrawlerService oldApiCrawler;

    @BeforeEach
    void setUp() {
        CrawlRateLimiter limiter = new CrawlRateLimiter(100, 3, 30_000L);
        crawler = new GubaCrawlerService(restTemplate, limiter, Executors.newFixedThreadPool(3), cacheManager);
        emptyListCrawler = new GubaCrawlerService(restTemplate, limiter, Executors.newFixedThreadPool(3), cacheManager);
        oldApiCrawler = new GubaCrawlerService(restTemplate, limiter, Executors.newFixedThreadPool(3), cacheManager);
    }

    @Test
    void getSource_shouldReturnEastmoney() {
        assertEquals("eastmoney_guba_api", crawler.getSource());
    }

    @Test
    void crawlPosts_validCode_shouldReturnParsedPosts() throws Exception {
        // 新 URL 包含 webarticlelist_api
        when(restTemplate.getForObject(contains("webarticlelist_api"), eq(String.class)))
                .thenReturn(MOCK_LIST_JSON);

        List<Post> posts = crawler.crawlPosts("600519");

        assertEquals(2, posts.size());

        Post p1 = posts.get(0);
        assertEquals("100001", p1.getFid());
        assertEquals("600519", p1.getStockCode());
        assertEquals("标题1", p1.getTitle());
        assertEquals("作者A", p1.getAuthor());
        assertEquals(100, p1.getReadCount());
        assertEquals(5, p1.getCommentCount());
        assertEquals(20, p1.getLikeCount());
        assertNotNull(p1.getPublishTime());

        Post p2 = posts.get(1);
        assertEquals("100002", p2.getFid());
        assertEquals("利好公告", p2.getTitle());
    }

    @Test
    void crawlPosts_currentReField_shouldReturnParsedPosts() throws Exception {
        when(restTemplate.getForObject(contains("webarticlelist_api"), eq(String.class)))
                .thenReturn(MOCK_LIST_RE_JSON);
        when(restTemplate.getForObject(contains("article_content"), eq(String.class)))
                .thenThrow(new RuntimeException("模拟详情页失败"));
        when(restTemplate.getForObject(contains("guba.eastmoney.com/list"), eq(String.class)))
                .thenReturn("");

        List<Post> posts = crawler.crawlPosts("600519");

        assertEquals(1, posts.size());
        assertEquals("200001", posts.get(0).getFid());
        assertEquals("re字段标题", posts.get(0).getTitle());
        assertEquals("作者C", posts.get(0).getAuthor());
    }

    @Test
    void crawlPosts_newApiEmpty_shouldFallbackToHtmlArticleList() throws Exception {
        when(restTemplate.getForObject(contains("webarticlelist_api"), eq(String.class)))
                .thenReturn(MOCK_LIST_EMPTY_JSON);
        when(restTemplate.getForObject(contains("guba.eastmoney.com/list"), eq(String.class)))
                .thenReturn(MOCK_HTML_LIST);

        List<Post> posts = crawler.crawlPosts("000001");

        assertEquals(1, posts.size());
        assertEquals("300001", posts.get(0).getFid());
        assertEquals("HTML兜底标题", posts.get(0).getTitle());
        assertEquals("作者D", posts.get(0).getAuthor());
        assertEquals("HTML内容", posts.get(0).getContent());
    }

    @Test
    void crawlPosts_emptyList_shouldReturnEmpty() throws Exception {
        when(restTemplate.getForObject(contains("webarticlelist_api"), eq(String.class)))
                .thenReturn(MOCK_LIST_EMPTY_JSON);

        List<Post> posts = emptyListCrawler.crawlPosts("999999");
        assertNotNull(posts);
        assertTrue(posts.isEmpty(), "Should return empty list when bar has no posts");
    }

    @Test
    void crawlAll_emptyList_shouldReturnEmpty() throws Exception {
        List<Post> posts = crawler.crawlAll(List.of());
        assertNotNull(posts);
        assertTrue(posts.isEmpty());
    }

    @Test
    void crawlAll_nullInList_shouldSkip() throws Exception {
        when(restTemplate.getForObject(contains("webarticlelist_api"), eq(String.class)))
                .thenReturn(MOCK_LIST_JSON);

        List<String> mixedCodes = new ArrayList<>();
        mixedCodes.add(null);
        mixedCodes.add("600519");
        mixedCodes.add("");
        List<Post> posts = crawler.crawlAll(mixedCodes);
        assertNotNull(posts);
        assertEquals(2, posts.size(), "Should parse 2 posts from the only valid code 600519");
    }

    @Test
    void crawlPosts_parseFid_shouldExtractCorrectly() throws Exception {
        when(restTemplate.getForObject(contains("webarticlelist_api"), eq(String.class)))
                .thenReturn(MOCK_LIST_JSON);

        List<Post> posts = crawler.crawlPosts("000858");
        assertEquals(2, posts.size());
        assertNotNull(posts.get(0).getFid());
    }

    @Test
    void crawlAll_multipleCodes_shouldAccumulatePosts() throws Exception {
        when(restTemplate.getForObject(contains("webarticlelist_api"), eq(String.class)))
                .thenReturn(MOCK_LIST_JSON);

        List<Post> posts = crawler.crawlAll(List.of("600519", "000858"));
        assertEquals(4, posts.size(), "2 codes x 2 posts each = 4");
    }

    @Test
    void crawlPosts_detailFail_shouldFallbackToListContent() throws Exception {
        // 列表 API 返回内容为空的帖子, 触发详情 API; 详情 API 失败则 post_content 为空
 String emptyContentJson = """
 var webarticlelist_api_HighQuality_Articlelist={"ret":[
 {"post_id":"100001","post_title":"帖子No内容","post_user":{"user_nickname":"作者A"},"post_publish_time":1718001000,"post_content":"","post_click_count":0,"post_comment_count":0,"post_like_count":0}
 ],"rc":1,"count":1,"me":"操作成功","hot_articles":[],"apis":0,"bar_rank":0,"stockbar_fans_count":0,"popularity":null,"loc_ext":null,"ret_ad":[],"ret_ad_type":[],"bar_info":{},"bar_name":""};
 """;
        when(restTemplate.getForObject(contains("webarticlelist_api"), eq(String.class)))
                .thenReturn(emptyContentJson);
        when(restTemplate.getForObject(contains("article_content"), eq(String.class)))
                .thenThrow(new RuntimeException("模拟详情页失败"));
        when(restTemplate.getForObject(contains("guba.eastmoney.com/list"), eq(String.class)))
                .thenReturn("");

        List<Post> posts = crawler.crawlPosts("600519");
        assertEquals(1, posts.size());
        assertEquals("", posts.get(0).getContent(),
                "Should be empty when both list content and detail fail");
    }

    @Test
    void fetchWithRetry_after403s_shouldTriggerCircuitBreaker() {
        CrawlRateLimiter cbLimiter = new CrawlRateLimiter(100, 2, 60_000L);
        GubaCrawlerService cbCrawler = new GubaCrawlerService(restTemplate, cbLimiter, Executors.newFixedThreadPool(3), cacheManager);

        when(restTemplate.getForObject(anyString(), eq(String.class)))
                .thenThrow(new RuntimeException("403 Forbidden"));

        assertThrows(Exception.class, () -> {
            cbCrawler.crawlPosts("600519");
        }, "Should throw when circuit breaker opens after 2 consecutive 403s");
    }

    // ==================== stripJsVariableAssignment 工具测试 ====================

    @Test
    void stripJsVariableAssignment_shouldExtractJson() {
        String input = """
            var webarticlelist_api_HighQuality_Articlelist={"ret":[],"rc":1,"count":0,"me":"ok"};//at 2026/06/11 08:06:25
            """;
        String result = GubaCrawlerService.stripJsVariableAssignment(input);
        assertTrue(result.startsWith("{"));
        assertTrue(result.endsWith("}"));
        assertFalse(result.contains("var "));
        assertFalse(result.contains("//at"));
        assertTrue(result.contains("\"ret\""));
        assertTrue(result.contains("\"rc\":1"));
    }

    @Test
    void stripJsVariableAssignment_shouldHandleNullAndEdgeCases() {
        assertEquals("{}", GubaCrawlerService.stripJsVariableAssignment(null));
        assertEquals("{}", GubaCrawlerService.stripJsVariableAssignment(""));
        assertEquals("{}", GubaCrawlerService.stripJsVariableAssignment("no json here"));
        assertEquals("{\"rc\":1}", GubaCrawlerService.stripJsVariableAssignment("{\"rc\":1}"));
    }

    @Test
    void stripJsVariableAssignment_shouldHandleNoTimestampComment() {
        String input = "var xxx={\"rc\":1,\"count\":2};";
        String result = GubaCrawlerService.stripJsVariableAssignment(input);
        assertEquals("{\"rc\":1,\"count\":2}", result);
    }

    @Test
    void stripJsVariableAssignment_shouldHandleComplexNestedJson() {
        String input = """
            var webarticlelist_api_HighQuality_Articlelist={"ret":[{"a":1,"b":{"c":2}}],"rc":1,"count":1};//at 2026/06/11
            """;
        String result = GubaCrawlerService.stripJsVariableAssignment(input);
        assertTrue(result.contains("\"b\":{\"c\":2}"));
        assertTrue(result.contains("\"rc\":1"));
    }
}
