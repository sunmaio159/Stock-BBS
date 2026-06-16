package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/news")
public class NewsController {
  private final ResearchPlatformService researchPlatformService;

  public NewsController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @GetMapping("/search")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> search(
      @RequestParam(defaultValue = "") String keyword,
      @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.newsSearch(keyword, limit != null ? limit : 20)));
  }
}
