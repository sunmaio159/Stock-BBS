package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/sentiment")
public class SentimentUpgradeController {
  private final ResearchPlatformService researchPlatformService;

  public SentimentUpgradeController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @PostMapping("/reanalyze")
  public ResponseEntity<ApiResponse<Map<String, Object>>> reanalyze(@RequestParam(defaultValue = "600519") String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.rerunSentiment(code)));
  }
}
