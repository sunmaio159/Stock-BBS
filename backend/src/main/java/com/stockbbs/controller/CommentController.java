package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.Comment;
import com.stockbbs.service.CommentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/comments")
public class CommentController {

  private final CommentService commentService;

  public CommentController(CommentService commentService) {
    this.commentService = commentService;
  }

  @GetMapping("/post/{postFid}")
  public ResponseEntity<ApiResponse<List<Comment>>> getByPostFid(@PathVariable String postFid) {
    return ResponseEntity.ok(ApiResponse.success(commentService.getCommentsByPostFid(postFid)));
  }

  @GetMapping("/stock/{stockCode}")
  public ResponseEntity<ApiResponse<List<Comment>>> getByStock(
      @PathVariable String stockCode,
      @RequestParam(defaultValue = "0") Integer page,
      @RequestParam(defaultValue = "20") Integer size) {
    return ResponseEntity.ok(ApiResponse.success(commentService.getPageByStockCode(stockCode, page, size)));
  }

  @GetMapping("/reply/{replyId}")
  public ResponseEntity<ApiResponse<Comment>> getByReplyId(@PathVariable String replyId) {
    return commentService.findByReplyId(replyId)
        .map(c -> ResponseEntity.ok(ApiResponse.success(c)))
        .orElse(ResponseEntity.status(404).body(ApiResponse.notFound("评论不存在：" + replyId)));
  }

  @GetMapping("/post/{postFid}/count")
  public ResponseEntity<ApiResponse<Map<String, Object>>> count(@PathVariable String postFid) {
    return ResponseEntity.ok(ApiResponse.success(Map.of("postFid", postFid, "count", commentService.countByPostFid(postFid))));
  }

  @PostMapping("/crawl/post/{postFid}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> crawlPost(
      @PathVariable String postFid,
      @RequestParam(required = false) String stockCode) {
    return ResponseEntity.ok(ApiResponse.success(commentService.crawlComments(stockCode, postFid)));
  }

  @PostMapping("/crawl/stock/{stockCode}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> crawlStock(@PathVariable String stockCode) {
    return ResponseEntity.ok(ApiResponse.success(commentService.crawlStockComments(stockCode)));
  }

  @DeleteMapping("/post/{postFid}")
  public ResponseEntity<ApiResponse<Map<String, String>>> delete(@PathVariable String postFid) {
    commentService.deleteByPostFid(postFid);
    return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", "true", "postFid", postFid)));
  }
}
