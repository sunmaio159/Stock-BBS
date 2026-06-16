package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.OpportunitySignal;
import com.stockbbs.model.ScreenResult;
import com.stockbbs.model.ScreenStrategy;
import com.stockbbs.service.ScreenerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/screener")
public class ScreenerController {
  private final ScreenerService screenerService;

  public ScreenerController(ScreenerService screenerService) {
    this.screenerService = screenerService;
  }

  @GetMapping("/strategies")
  public ResponseEntity<ApiResponse<List<ScreenStrategy>>> strategies() {
    return ResponseEntity.ok(ApiResponse.success(screenerService.listStrategies()));
  }

  @PostMapping("/run")
  public ResponseEntity<ApiResponse<Map<String, Object>>> run(@RequestBody(required = false) Map<String, Long> body) {
    if (body == null || body.get("strategyId") == null) {
      return ResponseEntity.badRequest().body(ApiResponse.badRequest("strategyId is required"));
    }
    return ResponseEntity.ok(ApiResponse.success(screenerService.runStrategy(body.get("strategyId"))));
  }

  @GetMapping("/results")
  public ResponseEntity<ApiResponse<List<ScreenResult>>> results(
      @RequestParam(required = false) Long strategyId,
      @RequestParam(defaultValue = "100") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(screenerService.recentResults(strategyId, limit != null ? limit : 100)));
  }

  @GetMapping("/opportunities/today")
  public ResponseEntity<ApiResponse<List<OpportunitySignal>>> opportunities(@RequestParam(defaultValue = "100") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(screenerService.todaySignals(limit != null ? limit : 100)));
  }
}
