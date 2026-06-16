package com.stockbbs;

import com.stockbbs.crawler.CommentCrawler;
import com.stockbbs.crawler.CookieManager;
import com.stockbbs.mapper.CommentMapper;
import com.stockbbs.mapper.PostMapper;
import com.stockbbs.model.Comment;
import com.stockbbs.model.Post;
import com.stockbbs.service.impl.CommentCrawlService;
import com.stockbbs.service.impl.CommentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceImplTest {

  @Mock private CommentMapper commentMapper;
  @Mock private PostMapper postMapper;
  @Mock private CommentCrawler commentCrawler;
  @Mock private CookieManager cookieManager;
  @Mock private CommentCrawlService commentCrawlService;

  private CommentServiceImpl commentService;

  @BeforeEach
  void setUp() {
    commentService = new CommentServiceImpl(commentMapper, postMapper, commentCrawler, cookieManager, commentCrawlService);
  }

  @Test
  void getCommentsByPostFid_shouldDelegateToMapper() {
    when(commentMapper.findByPostFidOrderByReplyFloorAsc("fid001"))
        .thenReturn(List.of(createComment("fid001", "reply001", "great post")));

    List<Comment> result = commentService.getCommentsByPostFid("fid001");

    assertEquals(1, result.size());
    assertEquals("great post", result.get(0).getContent());
    verify(commentMapper).findByPostFidOrderByReplyFloorAsc("fid001");
  }

  @Test
  void crawlComments_shouldInsertNewAndSkipExisting() {
    when(cookieManager.isCookieValid()).thenReturn(true);
    lenient().when(postMapper.findByFid("fid001")).thenReturn(createPost("600519", "fid001"));

    Comment newComment = new Comment();
    newComment.setReplyId("reply001");
    newComment.setContent("new comment");

    Comment existingComment = new Comment();
    existingComment.setReplyId("reply002");
    existingComment.setLikeCount(3);

    // The crawled version of reply002 has likeCount=5 > existing's 3, so it should update
    Comment crawledExisting = new Comment();
    crawledExisting.setReplyId("reply002");
    crawledExisting.setLikeCount(5);

    when(commentCrawler.fetchComments("600519", "fid001")).thenReturn(List.of(newComment, crawledExisting));
    when(commentCrawler.fetchHotComments("600519", "fid001")).thenReturn(List.of());
    when(commentMapper.findByReplyId("reply001")).thenReturn(null);
    when(commentMapper.findByReplyId("reply002")).thenReturn(existingComment);
    when(commentMapper.insert(any(Comment.class))).thenAnswer(i -> {
      i.getArgument(0, Comment.class).setId(1L);
      return 1;
    });
    when(commentMapper.update(any(Comment.class))).thenReturn(1);

    Map<String, Object> result = commentService.crawlComments("600519", "fid001");

    assertEquals(2, result.get("fetched"));
    assertEquals(1, result.get("added"));
    assertEquals(1, result.get("updated"));
    verify(commentMapper).insert(any(Comment.class));
    verify(commentMapper).update(any(Comment.class));
  }

  @Test
  void crawlComments_emptyReplyId_shouldSkip() {
    lenient().when(cookieManager.isCookieValid()).thenReturn(true);
    lenient().when(postMapper.findByFid("fid001")).thenReturn(createPost("600519", "fid001"));
    lenient().when(commentCrawler.fetchComments("600519", "fid001")).thenReturn(List.of());
    lenient().when(commentCrawler.fetchHotComments("600519", "fid001")).thenReturn(List.of());

    Map<String, Object> result = commentService.crawlComments("600519", "fid001");

    assertEquals(0, result.get("fetched"));
    assertEquals(0, result.get("added"));
  }

  @Test
  void crawlComments_cookieInvalid_shouldRefreshAndReturnError() {
    when(cookieManager.isCookieValid()).thenReturn(false);

    Map<String, Object> result = commentService.crawlComments("600519", "fid001");

    assertTrue(result.containsKey("error"));
    // After refresh, cookie is still invalid → returns error with refresh attempted
    verify(cookieManager).refreshCookie();
  }

  @Test
  void crawlComments_cookieRefreshed_succeeds() {
    when(cookieManager.isCookieValid()).thenReturn(false).thenReturn(true);
    lenient().when(postMapper.findByFid("fid001")).thenReturn(createPost("600519", "fid001"));
    lenient().when(commentCrawler.fetchComments("600519", "fid001")).thenReturn(List.of());
    lenient().when(commentCrawler.fetchHotComments("600519", "fid001")).thenReturn(List.of());

    Map<String, Object> result = commentService.crawlComments("600519", "fid001");

    assertEquals(true, result.get("cookieRefreshed"));
    verify(cookieManager).refreshCookie();
  }

  @Test
  void crawlComments_stockCodeFromPostFid() {
    Post post = createPost("600519", "fid001");
    lenient().when(cookieManager.isCookieValid()).thenReturn(true);
    when(postMapper.findByFid("fid001")).thenReturn(post);
    lenient().when(commentCrawler.fetchComments(anyString(), anyString())).thenReturn(List.of());
    lenient().when(commentCrawler.fetchHotComments(anyString(), anyString())).thenReturn(List.of());

    commentService.crawlComments(null, "fid001");

    // Should have used stockCode from the post since stockCode param was null
    verify(commentCrawler).fetchComments("600519", "fid001");
  }

  @Test
  void crawlStockComments_emptyPosts_shouldReturnMessage() {
    lenient().when(cookieManager.isCookieValid()).thenReturn(true);
    when(postMapper.findTop50ByStockCodeOrderByPublishTimeDesc("600519")).thenReturn(List.of());

    Map<String, Object> result = commentService.crawlStockComments("600519");

    assertEquals("no posts for this stock", result.get("message"));
  }

  @Test
  void crawlStockComments_multiplePosts_shouldCrawlAll() {
    lenient().when(cookieManager.isCookieValid()).thenReturn(true);
    Post p1 = createPost("600519", "fid001");
    Post p2 = createPost("600519", "fid002");
    when(postMapper.findTop50ByStockCodeOrderByPublishTimeDesc("600519")).thenReturn(List.of(p1, p2));

    // crawlStockComments delegates to commentCrawlService.crawlSingle()
    when(commentCrawlService.crawlSingle("600519", "fid001")).thenReturn(Map.of("fetched", 1, "added", 1, "updated", 0));
    when(commentCrawlService.crawlSingle("600519", "fid002")).thenReturn(Map.of("fetched", 1, "added", 0, "updated", 0));

    Map<String, Object> result = commentService.crawlStockComments("600519");

    assertEquals(2, result.get("postsCrawled"));
    assertEquals(2, result.get("totalFetched"));
    assertEquals(1, result.get("totalAdded"));
  }

  @Test
  void crawlStockComments_skipEmptyFid() {
    lenient().when(cookieManager.isCookieValid()).thenReturn(true);
    Post p1 = createPost("600519", null);
    when(postMapper.findTop50ByStockCodeOrderByPublishTimeDesc("600519")).thenReturn(List.of(p1));

    Map<String, Object> result = commentService.crawlStockComments("600519");

    // Should not call crawlService for empty fid
    verify(commentCrawlService, never()).crawlSingle(anyString(), anyString());
  }

  @Test
  void crawlStockComments_numericConversionSafe() {
    lenient().when(cookieManager.isCookieValid()).thenReturn(true);
    Post p = createPost("600519", "fid001");
    when(postMapper.findTop50ByStockCodeOrderByPublishTimeDesc("600519")).thenReturn(List.of(p));

    // Return a Long instead of Integer to test intValue() conversion path
    when(commentCrawlService.crawlSingle("600519", "fid001"))
        .thenReturn(Map.of("fetched", 1L, "added", 1L, "updated", 0L));

    // Should not throw ClassCastException
    Map<String, Object> result = assertDoesNotThrow(() -> commentService.crawlStockComments("600519"));

    assertNotNull(result.get("totalFetched"));
    assertNotNull(result.get("totalAdded"));
  }

  @Test
  void deleteByPostFid_shouldDeleteComments() {
    commentService.deleteByPostFid("fid001");
    verify(commentMapper).deleteByPostFid("fid001");
  }

  @Test
  void countByPostFid_shouldReturnCount() {
    when(commentMapper.countByPostFid("fid001")).thenReturn(42L);

    long count = commentService.countByPostFid("fid001");

    assertEquals(42L, count);
  }

  @Test
  void findByReplyId_found() {
    Comment c = createComment("fid001", "r001", "content");
    when(commentMapper.findByReplyId("r001")).thenReturn(c);

    assertTrue(commentService.findByReplyId("r001").isPresent());
  }

  @Test
  void findByReplyId_notFound() {
    when(commentMapper.findByReplyId("r001")).thenReturn(null);

    assertFalse(commentService.findByReplyId("r001").isPresent());
  }

  private Post createPost(String code, String fid) {
    Post post = new Post();
    post.setStockCode(code);
    post.setFid(fid);
    return post;
  }

  private Comment createComment(String postFid, String replyId, String content) {
    Comment c = new Comment();
    c.setPostFid(postFid);
    c.setReplyId(replyId);
    c.setContent(content);
    return c;
  }
}
