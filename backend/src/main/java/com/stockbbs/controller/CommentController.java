package com.stockbbs.controller;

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
  public ResponseEntity<List<Comment>> getByPostFid(@PathVariable String postFid) {
    return ResponseEntity.ok(commentService.getCommentsByPostFid(postFid));
  }

  @GetMapping("/stock/{stockCode}")
  public ResponseEntity<List<Comment>> getByStock(
      @PathVariable String stockCode,
      @RequestParam(defaultValue = "0") Integer page,
      @RequestParam(defaultValue = "20") Integer size) {
    return ResponseEntity.ok(commentService.getPageByStockCode(stockCode, page, size));
  }

  @GetMapping("/reply/{replyId}")
  public ResponseEntity<Comment> getByReplyId(@PathVariable String replyId) {
    return commentService.findByReplyId(replyId)
        .map(ResponseEntity::ok)
        .orElse(ResponseEntity.notFound().build());
  }

  @GetMapping("/post/{postFid}/count")
  public ResponseEntity<Map<String, Object>> count(@PathVariable String postFid) {
    return ResponseEntity.ok(Map.of("postFid", postFid, "count", commentService.countByPostFid(postFid)));
  }

  @PostMapping("/crawl/post/{postFid}")
  public ResponseEntity<Map<String, Object>> crawlPost(
      @PathVariable String postFid,
      @RequestParam(required = false) String stockCode) {
    return ResponseEntity.ok(commentService.crawlComments(stockCode, postFid));
  }

  @PostMapping("/crawl/stock/{stockCode}")
  public ResponseEntity<Map<String, Object>> crawlStock(@PathVariable String stockCode) {
    return ResponseEntity.ok(commentService.crawlStockComments(stockCode));
  }

  @DeleteMapping("/post/{postFid}")
  public ResponseEntity<Map<String, String>> delete(@PathVariable String postFid) {
    commentService.deleteByPostFid(postFid);
    return ResponseEntity.ok(Map.of("deleted", "true", "postFid", postFid));
  }
}
