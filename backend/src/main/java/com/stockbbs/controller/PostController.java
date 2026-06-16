package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.PostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/posts")
public class PostController {

  private static final Logger log = LoggerFactory.getLogger(PostController.class);

  private final PostService postService;

  public PostController(PostService postService) {
    this.postService = postService;
  }

  @GetMapping("/{code}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> overview(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(postService.getOverview(code)));
  }

  @PostMapping("/overview-batch")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> overviewBatch(@RequestBody List<String> codes) {
    if (codes != null && codes.size() > 100) {
      codes = codes.subList(0, 100);
    }
    return ResponseEntity.ok(ApiResponse.success(postService.getOverviewBatch(codes)));
  }

  @GetMapping
  public ResponseEntity<ApiResponse<Map<String, Object>>> list(
      @RequestParam(required = false, defaultValue = "600519") String code,
      @RequestParam(required = false, defaultValue = "") String keyword,
      @RequestParam(required = false, defaultValue = "LATEST_POST") String source,
      @RequestParam(defaultValue = "0") Integer page,
      @RequestParam(defaultValue = "10") Integer size) {
    return ResponseEntity.ok(ApiResponse.success(postService.getPosts(code, keyword, source, page != null ? page : 0, size != null ? size : 10)));
  }

  @PostMapping("/crawl")
  public ResponseEntity<ApiResponse<Map<String, Object>>> crawl(@RequestBody Map<String, List<String>> body) {
    List<String> codes = body.getOrDefault("codes", List.of());
    if (codes.size() > 50) {
      return ResponseEntity.badRequest().body(ApiResponse.badRequest("单次最多抓取 50 只股票"));
    }
    try {
      return ResponseEntity.ok(ApiResponse.success(postService.refreshPosts(codes)));
    } catch (Exception e) {
      log.error("[crawl] failed for codes={}: {}", codes, e.getMessage(), e);
      return ResponseEntity.internalServerError().body(ApiResponse.internalError("采集失败：" + e.getMessage()));
    }
  }

  @GetMapping("/{code}/sentiment/history")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> sentimentHistory(
      @PathVariable String code,
      @RequestParam(defaultValue = "7") Integer days) {
    return ResponseEntity.ok(ApiResponse.success(postService.getSentimentHistory(code, days)));
  }
}
