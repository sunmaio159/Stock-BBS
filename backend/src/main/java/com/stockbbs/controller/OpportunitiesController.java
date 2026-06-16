package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.OpportunitySignal;
import com.stockbbs.service.OpportunityService;
import com.stockbbs.service.ScreenerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/opportunities")
public class OpportunitiesController {
  private final ScreenerService screenerService;
  private final OpportunityService opportunityService;

  public OpportunitiesController(ScreenerService screenerService, OpportunityService opportunityService) {
    this.screenerService = screenerService;
    this.opportunityService = opportunityService;
  }

  /** 当天机会信号（原始对象格式） */
  @GetMapping("/today")
  public ResponseEntity<ApiResponse<List<OpportunitySignal>>> today(@RequestParam(defaultValue = "100") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(screenerService.todaySignals(limit != null ? limit : 100)));
  }

  /** 机会信号列表（Map 格式，供前端直接消费） */
  @GetMapping("/list")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> list(
          @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(opportunityService.findOpportunities(limit)));
  }
}
