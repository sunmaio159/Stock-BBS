package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/backtest")
public class BacktestController {
  private final ResearchPlatformService researchPlatformService;

  public BacktestController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @PostMapping("/run")
  public ResponseEntity<ApiResponse<Map<String, Object>>> run(@RequestBody(required = false) Map<String, Object> body) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.runBacktest(body == null ? Map.of() : body)));
  }

  @GetMapping("/tasks")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> tasks(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.backtestTasks(limit != null ? limit : 20)));
  }

  @GetMapping("/{id}/metrics")
  public ResponseEntity<ApiResponse<Map<String, Object>>> metrics(@PathVariable Long id) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.backtestMetrics(id)));
  }

  @GetMapping("/{id}/trades")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> trades(@PathVariable Long id, @RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.backtestTrades(id, limit != null ? limit : 50)));
  }
}
