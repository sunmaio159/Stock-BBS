package com.stockbbs.service;

import com.stockbbs.model.Post;

import java.util.List;
import java.util.Map;

public interface PostService {
  Map<String, Object> getPosts(String stockCode, String keyword, String postSource, int page, int size);
  Map<String, Object> refreshPosts(List<String> stockCodes) throws Exception;
  Map<String, Object> getOverview(String stockCode);
  List<Map<String, Object>> getOverviewBatch(List<String> stockCodes);
  List<String> getMonitorCodes();
  List<String> getDueMonitorCodes();
  void markMonitorCodesCollected(List<String> stockCodes);
  Post savePost(Post post);
  List<Map<String, Object>> getSentimentHistory(String stockCode, int days);
}
