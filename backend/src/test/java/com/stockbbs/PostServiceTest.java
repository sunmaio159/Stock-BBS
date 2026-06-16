package com.stockbbs;

import com.stockbbs.mapper.PostMapper;
import com.stockbbs.mapper.SentimentMapper;
import com.stockbbs.mapper.StockConfigMapper;
import com.stockbbs.model.Post;
import com.stockbbs.model.Sentiment;
import com.stockbbs.model.StockConfig;
import com.stockbbs.service.CrawlerService;
import com.stockbbs.service.SentimentService;
import com.stockbbs.service.impl.PostServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

  @Mock private PostMapper postMapper;
  @Mock private SentimentMapper sentimentMapper;
  @Mock private SentimentService sentimentService;
  @Mock private CrawlerService crawlerService;
  @Mock private StockConfigMapper stockConfigMapper;

  private final Executor crawlExecutor = Runnable::run;
  private PostServiceImpl postService;

  @BeforeEach
  void setUp() {
    postService = new PostServiceImpl(postMapper, sentimentMapper, sentimentService,
        crawlerService, stockConfigMapper, crawlExecutor);
  }

  @Test
  void getPosts_withCodeAndKeyword_shouldFilter() {
    String code = "600519";
    String keyword = "茅台";
    when(postMapper.findByCondition(eq(code), eq(keyword), eq("LATEST_POST"))).thenReturn(
        List.of(createPost("600519", "茅台利好", "test")));

    Map<String, Object> result = postService.getPosts(code, keyword, "LATEST_POST", 0, 10);

    assertEquals(1L, result.get("totalElements"));
  }

  @Test
  void getPosts_emptyCode_shouldReturnAll() {
    when(postMapper.findByCondition(anyString(), eq(""), eq("LATEST_POST"))).thenReturn(List.of());

    Map<String, Object> result = postService.getPosts("", "", "LATEST_POST", 0, 10);

    assertEquals(0L, result.get("totalElements"));
    verify(postMapper).findByCondition(anyString(), eq(""), eq("LATEST_POST"));
  }

  @Test
  void refreshPosts_newPosts_shouldAdd() throws Exception {
    Post newPost = createPost("600519", "title", "content");
    newPost.setFid("fid001");
    newPost.setPublishTime(LocalDateTime.now());

    when(crawlerService.crawlPosts("600519")).thenReturn(List.of(newPost));
    when(stockConfigMapper.findByStockCodeIn(List.of("600519")))
        .thenReturn(List.of(createConfig("600519", "贵州茅台", "贵州茅台吧")));
    when(postMapper.findByFid("fid001")).thenReturn(null);
    when(postMapper.insert(any(Post.class))).thenAnswer(i -> { i.getArgument(0, Post.class).setId(1L); return 1; });
    when(sentimentMapper.findBatchScores(eq(List.of(1L)), eq(Sentiment.Source.CONTENT.name())))
        .thenReturn(List.of());
    when(sentimentService.predict(any(Post.class), anyString())).thenReturn(createSentiment());
    when(sentimentMapper.insertBatch(anyList())).thenReturn(1);

    Map<String, Object> result = postService.refreshPosts(List.of("600519"));

    assertEquals(1, result.get("requested"));
    assertEquals(1, result.get("added"));

    ArgumentCaptor<Post> postCaptor = ArgumentCaptor.forClass(Post.class);
    verify(postMapper).insert(postCaptor.capture());
    assertEquals("贵州茅台", postCaptor.getValue().getStockName());
    assertEquals("贵州茅台吧", postCaptor.getValue().getGubaName());
  }

  @Test
  void refreshPosts_existingPostUnchanged_shouldNotUpdate() throws Exception {
    Post existing = createPost("600519", "title", null);
    existing.setFid("fid001");
    existing.setPublishTime(LocalDateTime.now());
    existing.setPostSource("LATEST_POST");

    Post crawled = createPost("600519", "title", null);
    crawled.setFid("fid001");
    crawled.setPublishTime(LocalDateTime.now());

    when(crawlerService.crawlPosts("600519")).thenReturn(List.of(crawled));
    when(stockConfigMapper.findByStockCodeIn(List.of("600519")))
        .thenReturn(List.of(createConfig("600519", "贵州茅台", "贵州茅台吧")));
    when(postMapper.findByFid("fid001")).thenReturn(existing);

    Map<String, Object> result = postService.refreshPosts(List.of("600519"));

    assertEquals(1, result.get("unchanged"));
  }

  @Test
  void refreshPosts_existingPostWithNullContent_shouldUpdateContent() throws Exception {
    Post existing = createPost("600519", "title", null);
    existing.setFid("fid001");
    existing.setPublishTime(LocalDateTime.now());

    Post crawled = createPost("600519", "title", "new content");
    crawled.setFid("fid001");
    crawled.setPublishTime(LocalDateTime.now());

    when(crawlerService.crawlPosts("600519")).thenReturn(List.of(crawled));
    when(stockConfigMapper.findByStockCodeIn(List.of("600519")))
        .thenReturn(List.of(createConfig("600519", "贵州茅台", "贵州茅台吧")));
    when(postMapper.findByFid("fid001")).thenReturn(existing);
    when(postMapper.update(any(Post.class))).thenReturn(1);
    when(sentimentMapper.findBatchScores(anyList(), eq(Sentiment.Source.CONTENT.name())))
        .thenReturn(List.of());
    when(sentimentService.predict(any(Post.class), anyString())).thenReturn(createSentiment());
    when(sentimentMapper.insertBatch(anyList())).thenReturn(1);

    Map<String, Object> result = postService.refreshPosts(List.of("600519"));

    assertEquals(1, result.get("updated"));
    assertEquals("new content", existing.getContent());
  }

  @Test
  void getOverview_noPosts_shouldReturnDefault() {
    String code = "000001";
    when(stockConfigMapper.findByStockCode(code)).thenReturn(createConfig(code, "平安银行", "平安银行吧"));
    when(postMapper.findTop5ByStockCodeAndPublishTimeNotNullOrderByPublishTimeDesc(code))
        .thenReturn(List.of());

    Map<String, Object> result = postService.getOverview(code);

    assertEquals(code, result.get("stockCode"));
    assertEquals("平安银行", result.get("stockName"));
    assertEquals("平安银行吧", result.get("gubaName"));
    assertEquals(0L, result.get("total"));
    assertEquals("无数据", result.get("sentimentSummary"));
  }

  @Test
  void getOverview_withPosts_shouldCalculateSentiment() {
    String code = "600519";
    Post p1 = createPost(code, "利好", "涨停");
    p1.setId(1L);
    p1.setPublishTime(LocalDateTime.of(2026, 6, 10, 10, 0));

    when(stockConfigMapper.findByStockCode(code)).thenReturn(createConfig(code, "贵州茅台", "贵州茅台吧"));
    when(postMapper.findTop5ByStockCodeAndPublishTimeNotNullOrderByPublishTimeDesc(code))
        .thenReturn(List.of(p1));
    when(postMapper.countByStockCode(code)).thenReturn(1L);
    // Now uses getBatchSentimentScores → findBatchScores
    when(sentimentMapper.findBatchScores(eq(List.of(1L)), eq(Sentiment.Source.CONTENT.name())))
        .thenReturn(List.of(Map.of("postId", 1L, "score", 6.0)));

    Map<String, Object> result = postService.getOverview(code);

    assertEquals(code, result.get("stockCode"));
    assertEquals("贵州茅台", result.get("stockName"));
    assertEquals("贵州茅台吧", result.get("gubaName"));
    assertEquals(1L, result.get("total"));
    assertTrue(((String) result.get("sentimentSummary")).contains("6.00"));
  }

  @Test
  void getOverview_noSentiment_shouldDefaultToZero() {
    String code = "600519";
    Post p1 = createPost(code, "title", "content");
    p1.setId(1L);
    p1.setPublishTime(LocalDateTime.now());

    when(stockConfigMapper.findByStockCode(code)).thenReturn(createConfig(code, "贵州茅台", "贵州茅台吧"));
    when(postMapper.findTop5ByStockCodeAndPublishTimeNotNullOrderByPublishTimeDesc(code))
        .thenReturn(List.of(p1));
    when(postMapper.countByStockCode(code)).thenReturn(1L);
    // Empty batch scores → default to 0
    when(sentimentMapper.findBatchScores(eq(List.of(1L)), eq(Sentiment.Source.CONTENT.name())))
        .thenReturn(List.of());

    Map<String, Object> result = postService.getOverview(code);

    assertTrue(((String) result.get("sentimentSummary")).contains("0.00"));
  }

  @Test
  void getDueMonitorCodes_shouldReturnDueCodesWithoutUpdatingCollectTime() {
    StockConfig due = new StockConfig();
    due.setStockCode("600519");
    due.setCollectInterval(60);
    due.setLastCollectTime(LocalDateTime.now().minusMinutes(61));

    StockConfig notDue = new StockConfig();
    notDue.setStockCode("000858");
    notDue.setCollectInterval(60);
    notDue.setLastCollectTime(LocalDateTime.now().minusMinutes(10));

    StockConfig firstRun = new StockConfig();
    firstRun.setStockCode("601318");
    firstRun.setCollectInterval(30);
    firstRun.setLastCollectTime(null);

    when(stockConfigMapper.findByIsMonitor(1)).thenReturn(List.of(due, notDue, firstRun));

    List<String> result = postService.getDueMonitorCodes();

    assertEquals(List.of("600519", "601318"), result);
    verify(stockConfigMapper, never()).update(any(StockConfig.class));
  }

  @Test
  void markMonitorCodesCollected_shouldUpdateLastCollectTime() {
    StockConfig config = createConfig("600519", "贵州茅台", "贵州茅台吧");
    when(stockConfigMapper.findByStockCodeIn(List.of("600519"))).thenReturn(List.of(config));

    postService.markMonitorCodesCollected(List.of("600519"));

    assertNotNull(config.getLastCollectTime());
    verify(stockConfigMapper).update(config);
  }

  @Test
  void analyzeBatch_newPosts_shouldAnalyzeAndSave() throws Exception {
    Post post = createPost("600519", "title", "content");
    post.setFid("fid001");
    // simulate insert sets ID
    when(crawlerService.crawlPosts("600519")).thenReturn(List.of(post));
    when(stockConfigMapper.findByStockCodeIn(List.of("600519")))
        .thenReturn(List.of(createConfig("600519", "贵州茅台", "贵州茅台吧")));
    when(postMapper.findByFid("fid001")).thenReturn(null);
    when(postMapper.insert(any(Post.class))).thenAnswer(i -> { i.getArgument(0, Post.class).setId(1L); return 1; });
    when(sentimentMapper.findBatchScores(eq(List.of(1L)), eq(Sentiment.Source.CONTENT.name())))
        .thenReturn(List.of());
    when(sentimentService.predict(any(Post.class), anyString())).thenReturn(createSentiment());
    when(sentimentMapper.insertBatch(anyList())).thenReturn(1);

    postService.refreshPosts(List.of("600519"));

    verify(sentimentMapper).findBatchScores(eq(List.of(1L)), eq(Sentiment.Source.CONTENT.name()));
    verify(sentimentMapper).insertBatch(anyList());
  }

  @Test
  void analyzeBatch_existingPosts_shouldSkipAnalysis() throws Exception {
    Post post = createPost("600519", "title", "content");
    post.setFid("fid001");
    when(crawlerService.crawlPosts("600519")).thenReturn(List.of(post));
    when(stockConfigMapper.findByStockCodeIn(List.of("600519")))
        .thenReturn(List.of(createConfig("600519", "贵州茅台", "贵州茅台吧")));
    when(postMapper.findByFid("fid001")).thenReturn(null);
    when(postMapper.insert(any(Post.class))).thenAnswer(i -> { i.getArgument(0, Post.class).setId(1L); return 1; });
    // postId=1 already has analysis
    when(sentimentMapper.findBatchScores(eq(List.of(1L)), eq(Sentiment.Source.CONTENT.name())))
        .thenReturn(List.of(Map.of("postId", 1L, "score", 3.0)));

    postService.refreshPosts(List.of("600519"));

    verify(sentimentMapper).findBatchScores(eq(List.of(1L)), eq(Sentiment.Source.CONTENT.name()));
    verify(sentimentMapper, never()).insertBatch(anyList());
  }

  private Post createPost(String code, String title, String content) {
    Post post = new Post();
    post.setStockCode(code);
    post.setTitle(title);
    post.setContent(content);
    post.setUpdateTime(LocalDateTime.now());
    return post;
  }

  private StockConfig createConfig(String code, String stockName, String gubaName) {
    StockConfig config = new StockConfig();
    config.setStockCode(code);
    config.setStockName(stockName);
    config.setGubaName(gubaName);
    config.setIsMonitor(1);
    config.setCollectInterval(60);
    return config;
  }

  private Sentiment createSentiment() {
    Sentiment sentiment = new Sentiment();
    sentiment.setLabel(Sentiment.Label.NEUTRAL);
    sentiment.setScore(0.0);
    return sentiment;
  }
}
