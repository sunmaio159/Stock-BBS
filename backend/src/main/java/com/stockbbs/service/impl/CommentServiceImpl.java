package com.stockbbs.service.impl;

import com.stockbbs.crawler.CommentCrawler;
import com.stockbbs.crawler.CookieManager;
import com.stockbbs.mapper.CommentMapper;
import com.stockbbs.mapper.PostMapper;
import com.stockbbs.model.Comment;
import com.stockbbs.model.Post;
import com.stockbbs.service.CommentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class CommentServiceImpl implements CommentService {

  private static final Logger log = LoggerFactory.getLogger(CommentServiceImpl.class);

  private final CommentMapper commentMapper;
  private final PostMapper postMapper;
  private final CommentCrawler commentCrawler;
  private final CookieManager cookieManager;
  private final CommentCrawlService commentCrawlService;

  public CommentServiceImpl(CommentMapper commentMapper, PostMapper postMapper,
      CommentCrawler commentCrawler, CookieManager cookieManager,
      CommentCrawlService commentCrawlService) {
    this.commentMapper = commentMapper;
    this.postMapper = postMapper;
    this.commentCrawler = commentCrawler;
    this.cookieManager = cookieManager;
    this.commentCrawlService = commentCrawlService;
  }

  @Override
  public List<Comment> getCommentsByPostFid(String postFid) {
    return commentMapper.findByPostFidOrderByReplyFloorAsc(postFid);
  }

  @Override
  public List<Comment> getPageByStockCode(String stockCode, int page, int size) {
    if (size <= 0 || size > 100) size = 20;
    if (page < 0) page = 0;
    int offset = page * size;
    return commentMapper.findPageByStockCode(stockCode, offset, size);
  }

  public List<Comment> getRecentComments(String stockCode, int limit) {
    if (limit <= 0 || limit > 100) limit = 20;
    return commentMapper.findRecentByStockCode(stockCode, LocalDateTime.now().minusDays(30));
  }

  @Override
  public Optional<Comment> findByReplyId(String replyId) {
    return Optional.ofNullable(commentMapper.findByReplyId(replyId));
  }

  @Override
  @Transactional
  public Map<String, Object> crawlComments(String stockCode, String postFid) {
    Map<String, Object> result = new HashMap<>();
    result.put("postFid", postFid);
    result.put("stockCode", stockCode);

    if (!cookieManager.isCookieValid()) {
      log.warn("[comment] Cookie invalid, attempting refresh...");
      cookieManager.refreshCookie();
      if (!cookieManager.isCookieValid()) {
        result.put("error", "未找到有效东方财富 Cookie，请将浏览器 Cookie 写入项目根目录 guba_cookie.txt 后重试");
        return result;
      }
      result.put("cookieRefreshed", true);
    }

    if ((stockCode == null || stockCode.isBlank()) && postFid != null) {
      Post post = postMapper.findByFid(postFid);
      if (post != null) stockCode = post.getStockCode();
    }
    result.put("stockCode", stockCode);

    List<Comment> comments = commentCrawler.fetchComments(stockCode, postFid);
    int added = 0, updated = 0;
    for (Comment comment : comments) {
      if (comment.getReplyId() == null || comment.getReplyId().isBlank()) continue;
      Comment existing = commentMapper.findByReplyId(comment.getReplyId());
      if (existing == null) {
        commentMapper.insert(comment);
        added++;
      } else {
        if (comment.getLikeCount() != null && comment.getLikeCount() > existing.getLikeCount()) {
          existing.setLikeCount(comment.getLikeCount());
          commentMapper.update(existing);
          updated++;
        }
      }
    }

    List<Comment> hotComments = commentCrawler.fetchHotComments(stockCode, postFid);
    for (Comment hot : hotComments) {
      if (hot.getReplyId() == null || hot.getReplyId().isBlank()) continue;
      if (commentMapper.findByReplyId(hot.getReplyId()) == null) {
        commentMapper.insert(hot);
        added++;
      }
    }

    result.put("fetched", comments.size() + hotComments.size());
    result.put("added", added);
    result.put("updated", updated);
    result.put("timestamp", LocalDateTime.now().toString());
    log.info("[comment] crawlComments postFid={} fetched={} added={} updated={}",
        postFid, result.get("fetched"), added, updated);
    return result;
  }

  @Override
  @Transactional
  public Map<String, Object> crawlStockComments(String stockCode) {
    Map<String, Object> result = new HashMap<>();
    result.put("stockCode", stockCode);

    if (!cookieManager.isCookieValid()) {
      cookieManager.refreshCookie();
      if (!cookieManager.isCookieValid()) {
        result.put("error", "未找到有效东方财富 Cookie，请将浏览器 Cookie 写入项目根目录 guba_cookie.txt 后重试");
        return result;
      }
    }

    List<Post> posts = postMapper.findTop50ByStockCodeOrderByPublishTimeDesc(stockCode);
    if (posts.isEmpty()) {
      result.put("message", "no posts for this stock");
      return result;
    }

    int totalFetched = 0, totalAdded = 0;
    for (Post post : posts) {
      if (post.getFid() == null || post.getFid().isBlank()) continue;
      // Each post crawl runs in its own transaction via CommentCrawlService
      Map<String, Object> r = commentCrawlService.crawlSingle(stockCode, post.getFid());
      totalFetched += intValue(r.get("fetched"));
      totalAdded += intValue(r.get("added"));
    }

    result.put("postsCrawled", posts.size());
    result.put("totalFetched", totalFetched);
    result.put("totalAdded", totalAdded);
    return result;
  }

  private int intValue(Object value) {
    if (value instanceof Number n) return n.intValue();
    return 0;
  }

  @Override
  @Transactional
  public void deleteByPostFid(String postFid) {
    commentMapper.deleteByPostFid(postFid);
    log.info("[comment] deleted comments for postFid={}", postFid);
  }

  @Override
  public long countByPostFid(String postFid) {
    return commentMapper.countByPostFid(postFid);
  }
}
