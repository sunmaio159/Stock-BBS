package com.stockbbs.controller;

import com.stockbbs.model.AlertRule;
import com.stockbbs.model.AlertRuleCondition;
import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.AlertRuleService;
import com.stockbbs.service.PlatformAnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/platform")
public class PlatformController {

  private final PlatformAnalyticsService platformAnalyticsService;
  private final AlertRuleService alertRuleService;

  public PlatformController(PlatformAnalyticsService platformAnalyticsService, AlertRuleService alertRuleService) {
    this.platformAnalyticsService = platformAnalyticsService;
    this.alertRuleService = alertRuleService;
  }

  @GetMapping("/profile/{code}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> profile(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(platformAnalyticsService.getProfile(code)));
  }

  @GetMapping("/hot-rank")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> hotRank(
      @RequestParam(defaultValue = "1") Integer days,
      @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(platformAnalyticsService.getHotRank(days, limit)));
  }

  @GetMapping("/collect-health")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> collectHealth(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(platformAnalyticsService.getCollectHealth(limit)));
  }

  @GetMapping("/alerts")
  public ResponseEntity<ApiResponse<List<?>>> alerts(
      @RequestParam(required = false) String status,
      @RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(platformAnalyticsService.getAlerts(status, limit)));
  }

  @PostMapping("/alerts/scan")
  public ResponseEntity<ApiResponse<Map<String, Object>>> scanAlerts() {
    return ResponseEntity.ok(ApiResponse.success(platformAnalyticsService.scanAlerts()));
  }

  @GetMapping("/alerts/rules")
  public ResponseEntity<ApiResponse<List<AlertRule>>> alertRules() {
    return ResponseEntity.ok(ApiResponse.success(alertRuleService.listRules()));
  }

  @PutMapping("/alerts/rules/{id}")
  public ResponseEntity<ApiResponse<AlertRule>> updateAlertRule(@PathVariable Long id, @RequestBody AlertRule rule) {
    rule.setId(id);
    List<AlertRuleCondition> conditions = rule.getConditions();
    if (conditions != null && !conditions.isEmpty()) {
      alertRuleService.updateConditions(id, conditions);
      rule.setConditions(null);
    }
    return ResponseEntity.ok(ApiResponse.success(alertRuleService.updateRule(rule)));
  }

  @PostMapping("/alerts/rules/{id}/toggle")
  public ResponseEntity<ApiResponse<AlertRule>> toggleAlertRule(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
    return ResponseEntity.ok(ApiResponse.success(alertRuleService.toggleRule(id, Boolean.TRUE.equals(body.get("enabled")))));
  }

  @PutMapping("/alerts/{id}/close")
  public ResponseEntity<ApiResponse<Map<String, Object>>> closeAlert(@PathVariable Long id) {
    platformAnalyticsService.closeAlert(id);
    return ResponseEntity.ok(ApiResponse.success(Map.of("closed", id)));
  }
}
