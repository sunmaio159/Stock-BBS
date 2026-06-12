package com.stockbbs.service;

import com.stockbbs.model.Post;

import java.util.List;

public interface CrawlerService {
    List<Post> crawlPosts(String stockCode) throws Exception;
    default java.util.Map<String, Object> getLastCrawlStats(String stockCode) { return java.util.Map.of(); }
    List<Post> crawlAll(List<String> stockCodes) throws Exception;
    String getSource();
}