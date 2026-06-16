package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.FoundationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sources")
public class DataSourceController {
  private final FoundationService foundationService;

  public DataSourceController(FoundationService foundationService) {
    this.foundationService = foundationService;
  }

  @GetMapping
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> sources() {
    return ResponseEntity.ok(ApiResponse.success(foundationService.sources()));
  }

  @PostMapping("/{id}/test")
  public ResponseEntity<ApiResponse<Map<String, Object>>> test(@PathVariable Long id) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.testSource(id)));
  }

  @PostMapping("/{id}/enable")
  public ResponseEntity<ApiResponse<Map<String, Object>>> enable(@PathVariable Long id) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.toggleSource(id, true)));
  }

  @PostMapping("/{id}/disable")
  public ResponseEntity<ApiResponse<Map<String, Object>>> disable(@PathVariable Long id) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.toggleSource(id, false)));
  }

  @GetMapping("/health")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> health() {
    return ResponseEntity.ok(ApiResponse.success(foundationService.sourceHealth()));
  }

  @GetMapping("/call-logs")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> logs(@RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.sourceCallLogs(limit != null ? limit : 50)));
  }
}
