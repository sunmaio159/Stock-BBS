package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.FoundationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/metadata")
public class MetadataController {
  private final FoundationService foundationService;

  public MetadataController(FoundationService foundationService) {
    this.foundationService = foundationService;
  }

  @GetMapping("/tables")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> tables() {
    return ResponseEntity.ok(ApiResponse.success(foundationService.metadataTables()));
  }

  @GetMapping("/tables/{tableName}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> table(@PathVariable String tableName) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.metadataTable(tableName)));
  }

  @GetMapping("/indicators")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> indicators() {
    return ResponseEntity.ok(ApiResponse.success(foundationService.metadataIndicators()));
  }

  @PostMapping("/indicators")
  public ResponseEntity<ApiResponse<Map<String, Object>>> saveIndicator(@RequestBody Map<String, Object> body) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.saveMetadataIndicator(body)));
  }

  @GetMapping("/lineage/{tableName}")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> lineage(@PathVariable String tableName) {
    return ResponseEntity.ok(ApiResponse.success(foundationService.metadataLineage(tableName)));
  }
}
