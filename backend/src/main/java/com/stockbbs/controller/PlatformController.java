package com.stockbbs.controller;

import com.stockbbs.service.PlatformAnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/platform")
public class PlatformController {

  private final PlatformAnalyticsService platformAnalyticsService;

  public PlatformController(PlatformAnalyticsService platformAnalyticsService) {
    this.platformAnalyticsService = platformAnalyticsService;
  }

  @GetMapping("/profile/{code}")
  public ResponseEntity<Map<String, Object>> profile(@PathVariable String code) {
    return ResponseEntity.ok(platformAnalyticsService.getProfile(code));
  }

  @GetMapping("/hot-rank")
  public ResponseEntity<List<Map<String, Object>>> hotRank(
      @RequestParam(defaultValue = "1") Integer days,
      @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(platformAnalyticsService.getHotRank(days != null ? days : 1, limit != null ? limit : 20));
  }

  @GetMapping("/collect-health")
  public ResponseEntity<List<Map<String, Object>>> collectHealth(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(platformAnalyticsService.getCollectHealth(limit != null ? limit : 20));
  }

  @GetMapping("/alerts")
  public ResponseEntity<List<?>> alerts(
      @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(platformAnalyticsService.getAlerts(status, limit != null ? limit : 50));
  }

  @PostMapping("/alerts/scan")
  public ResponseEntity<Map<String, Object>> scanAlerts() {
    return ResponseEntity.ok(platformAnalyticsService.scanAlerts());
  }
}
