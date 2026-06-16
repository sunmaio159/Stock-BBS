package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.FoundationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class FoundationOpsController {
  private final FoundationService foundationService;

  public FoundationOpsController(FoundationService foundationService) {
    this.foundationService = foundationService;
  }

  @GetMapping("/api/quality/issues")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> issues(@RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.qualityIssues(limit != null ? limit : 50)));
  }

  @PostMapping("/api/data/backfill")
  public ResponseEntity<ApiResponse<Map<String, Object>>> backfill(@RequestBody(required = false) Map<String, Object> body) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.createBackfillTask(body == null ? Map.of() : body)));
  }

  @PostMapping("/api/data/recalc")
  public ResponseEntity<ApiResponse<Map<String, Object>>> recalc(@RequestBody(required = false) Map<String, Object> body) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.createRecalcTask(body == null ? Map.of() : body)));
  }

  @PostMapping("/api/backup/run")
  public ResponseEntity<ApiResponse<Map<String, Object>>> backup() {
    return ResponseEntity.ok(ApiResponse.success(foundationService.runBackup()));
  }

  @GetMapping("/api/backup/records")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> backups(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.backupRecords(limit != null ? limit : 20)));
  }

  @GetMapping("/api/agent/templates")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> agentTemplates(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.agentTemplates(limit != null ? limit : 20)));
  }

  @PostMapping("/api/agent/templates")
  public ResponseEntity<ApiResponse<Map<String, Object>>> saveAgentTemplate(@RequestBody Map<String, Object> body) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.saveAgentTemplate(body)));
  }
}
