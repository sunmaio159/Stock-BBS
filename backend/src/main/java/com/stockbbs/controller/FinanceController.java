package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finance")
public class FinanceController {
  private final ResearchPlatformService researchPlatformService;

  public FinanceController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @GetMapping("/{code}/summary")
  public ResponseEntity<ApiResponse<Map<String, Object>>> summary(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.financeSummary(code)));
  }

  @GetMapping("/{code}/reports")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> reports(@PathVariable String code, @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.financeReports(code, limit != null ? limit : 20)));
  }

  @GetMapping("/{code}/valuation")
  public ResponseEntity<ApiResponse<Map<String, Object>>> valuation(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.financeValuation(code)));
  }

  @PostMapping("/sync/{code}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> sync(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(Map.of("stockCode", code, "status", "LOCAL_MVP", "message", "财务同步已预留，本地 MVP 使用已入库指标")));
  }
}
