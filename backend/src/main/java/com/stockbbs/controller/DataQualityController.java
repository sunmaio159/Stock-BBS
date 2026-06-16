package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.DataQualityCheckResult;
import com.stockbbs.service.DataQualityService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/data-quality")
public class DataQualityController {
  private final DataQualityService dataQualityService;

  public DataQualityController(DataQualityService dataQualityService) {
    this.dataQualityService = dataQualityService;
  }

  @PostMapping("/check")
  public ResponseEntity<ApiResponse<Map<String, Object>>> check() {
    return ResponseEntity.ok(ApiResponse.success(dataQualityService.runChecks()));
  }

  @GetMapping("/results")
  public ResponseEntity<ApiResponse<List<DataQualityCheckResult>>> results(
      @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "100") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(dataQualityService.getRecentResults(status, limit != null ? limit : 100)));
  }

  @GetMapping("/summary")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> summary() {
    return ResponseEntity.ok(ApiResponse.success(dataQualityService.getSummary()));
  }
}
