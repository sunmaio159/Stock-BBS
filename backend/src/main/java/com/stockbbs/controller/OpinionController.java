package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/opinion")
public class OpinionController {
  private final ResearchPlatformService researchPlatformService;

  public OpinionController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @GetMapping("/{code}/topics")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> topics(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.opinionTopics(code)));
  }

  @GetMapping("/{code}/bull-bear")
  public ResponseEntity<ApiResponse<Map<String, Object>>> bullBear(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.bullBear(code)));
  }
}
