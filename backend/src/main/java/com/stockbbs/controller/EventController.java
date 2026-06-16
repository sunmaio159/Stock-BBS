package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/events")
public class EventController {
  private final ResearchPlatformService researchPlatformService;

  public EventController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @GetMapping("/{code}/timeline")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> timeline(@PathVariable String code, @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.eventsTimeline(code, limit != null ? limit : 20)));
  }

  @PostMapping("/extract")
  public ResponseEntity<ApiResponse<Map<String, Object>>> extract(@RequestBody(required = false) Map<String, Object> body) {
    Map<String, Object> safeBody = body == null ? Map.of() : body;
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.extractEvents(safeBody)));
  }

  @GetMapping("/{code}/digest")
  public ResponseEntity<ApiResponse<Map<String, Object>>> digest(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.eventDigest(code)));
  }
}
