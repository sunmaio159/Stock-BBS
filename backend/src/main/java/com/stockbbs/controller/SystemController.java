package com.stockbbs.controller;

import com.stockbbs.service.SystemMonitorService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/system")
public class SystemController {
  private final SystemMonitorService systemMonitorService;

  public SystemController(SystemMonitorService systemMonitorService) {
    this.systemMonitorService = systemMonitorService;
  }

  @GetMapping("/health")
  public ResponseEntity<Map<String, Object>> health() {
    return ResponseEntity.ok(systemMonitorService.health());
  }

  @GetMapping("/metrics")
  public ResponseEntity<Map<String, Object>> metrics() {
    return ResponseEntity.ok(systemMonitorService.metrics());
  }

  @GetMapping("/errors")
  public ResponseEntity<List<Map<String, Object>>> errors(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(systemMonitorService.recentErrors(limit != null ? limit : 20));
  }
}
