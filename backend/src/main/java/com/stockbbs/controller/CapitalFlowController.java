package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/capital")
public class CapitalFlowController {
  private final ResearchPlatformService researchPlatformService;

  public CapitalFlowController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @GetMapping("/{code}/flow")
  public ResponseEntity<ApiResponse<Map<String, Object>>> flow(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.capitalFlow(code)));
  }

  @GetMapping("/northbound/rank")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> northboundRank(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.northboundRank(limit != null ? limit : 20)));
  }
}
