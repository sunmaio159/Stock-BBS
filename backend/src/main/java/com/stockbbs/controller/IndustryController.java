package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.IndustryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/industry")
public class IndustryController {
  private final IndustryService industryService;

  public IndustryController(IndustryService industryService) {
    this.industryService = industryService;
  }

  @GetMapping("/list")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> list() {
    return ResponseEntity.ok(ApiResponse.success(industryService.getIndustryList()));
  }

  @GetMapping("/chain/{industryCode}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> chain(@PathVariable String industryCode) {
    return ResponseEntity.ok(ApiResponse.success(industryService.getIndustryChain(industryCode)));
  }

  @GetMapping("/stock/{code}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> stockIndustry(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(industryService.getStockIndustry(code)));
  }
}
