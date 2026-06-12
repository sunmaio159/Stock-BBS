package com.stockbbs.service;

import com.stockbbs.model.Comment;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface CommentService {
  List<Comment> getCommentsByPostFid(String postFid);
  List<Comment> getPageByStockCode(String stockCode, int page, int size);
  Optional<Comment> findByReplyId(String replyId);
  Map<String, Object> crawlComments(String stockCode, String postFid);
  Map<String, Object> crawlStockComments(String stockCode);
  void deleteByPostFid(String postFid);
  long countByPostFid(String postFid);
}
