package com.stockbbs.service.impl;

import com.stockbbs.crawler.CommentCrawler;
import com.stockbbs.crawler.CookieManager;
import com.stockbbs.mapper.CommentMapper;
import com.stockbbs.model.Comment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 评论采集独立服务 — 每个帖子在一个独立事务中采集，
 * 单个帖子失败不会影响其他帖子的采集结果。
 */
@Service
public class CommentCrawlService {

  private static final Logger log = LoggerFactory.getLogger(CommentCrawlService.class);

  private final CommentMapper commentMapper;
  private final CommentCrawler commentCrawler;
  private final CookieManager cookieManager;

  public CommentCrawlService(CommentMapper commentMapper, CommentCrawler commentCrawler, CookieManager cookieManager) {
    this.commentMapper = commentMapper;
    this.commentCrawler = commentCrawler;
    this.cookieManager = cookieManager;
  }

  /**
   * 采集单个帖子的评论，在独立事务中执行。
   * 失败时仅回滚当前帖子的事务，不影响其他帖子。
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public Map<String, Object> crawlSingle(String stockCode, String postFid) {
    Map<String, Object> result = new HashMap<>();
    result.put("postFid", postFid);
    result.put("stockCode", stockCode);

    if (!cookieManager.isCookieValid()) {
      log.warn("[comment] Cookie invalid during batch crawl, attempting refresh...");
      cookieManager.refreshCookie();
      if (!cookieManager.isCookieValid()) {
        result.put("error", "Cookie无效");
        return result;
      }
    }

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
    log.info("[comment] crawlCommentsSingle postFid={} fetched={} added={}",
        postFid, result.get("fetched"), added);
    return result;
  }
}
