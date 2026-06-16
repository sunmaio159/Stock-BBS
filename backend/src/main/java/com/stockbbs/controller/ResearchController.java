package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/research")
public class ResearchController {
  private final ResearchPlatformService researchPlatformService;

  public ResearchController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @GetMapping("/overview/{code}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> overview(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.overview(code)));
  }
}
