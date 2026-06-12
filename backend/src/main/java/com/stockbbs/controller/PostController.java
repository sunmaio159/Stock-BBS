package com.stockbbs.controller;

import com.stockbbs.service.PostService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/posts")
public class PostController {

  private final PostService postService;

  public PostController(PostService postService) {
    this.postService = postService;
  }

  @GetMapping("/{code}")
  public ResponseEntity<Map<String, Object>> overview(@PathVariable String code) {
    return ResponseEntity.ok(postService.getOverview(code));
  }

  @PostMapping("/overview-batch")
  public ResponseEntity<List<Map<String, Object>>> overviewBatch(@RequestBody List<String> codes) {
    return ResponseEntity.ok(postService.getOverviewBatch(codes));
  }

  @GetMapping
  public ResponseEntity<Map<String, Object>> list(
      @RequestParam(required = false, defaultValue = "600519") String code,
      @RequestParam(required = false, defaultValue = "") String keyword,
      @RequestParam(required = false, defaultValue = "LATEST_POST") String source,
      @RequestParam(defaultValue = "0") Integer page,
      @RequestParam(defaultValue = "10") Integer size) {
    return ResponseEntity.ok(postService.getPosts(code, keyword, source, page != null ? page : 0, size != null ? size : 10));
  }

  @PostMapping("/crawl")
  public ResponseEntity<Map<String, Object>> crawl(@RequestBody Map<String, List<String>> body) {
    List<String> codes = body.getOrDefault("codes", List.of());
    try {
      return ResponseEntity.ok(postService.refreshPosts(codes));
    } catch (Exception e) {
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
          "requested", codes.size(),
          "codes", codes,
          "fetched", 0,
          "added", 0,
          "updated", 0,
          "unchanged", 0,
          "saved", 0,
          "error", e.getMessage()
      ));
    }
  }

  @GetMapping("/{code}/sentiment/history")
  public ResponseEntity<List<Map<String, Object>>> sentimentHistory(
      @PathVariable String code,
      @RequestParam(defaultValue = "7") Integer days) {
    return ResponseEntity.ok(postService.getSentimentHistory(code, days));
  }
}
