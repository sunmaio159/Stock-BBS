package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.ResearchPlatformService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/agent")
public class AgentReportController {
  private final ResearchPlatformService researchPlatformService;

  public AgentReportController(ResearchPlatformService researchPlatformService) {
    this.researchPlatformService = researchPlatformService;
  }

  @PostMapping("/report/stock/{code}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> stockReport(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.generateStockReport(code)));
  }

  @PostMapping("/report/watchlist")
  public ResponseEntity<ApiResponse<Map<String, Object>>> watchlistReport() {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.generateWatchlistReport()));
  }

  @PostMapping("/push/wechat")
  public ResponseEntity<ApiResponse<Map<String, Object>>> pushWechat(@RequestBody(required = false) Map<String, String> body) {
    String reportCode = body == null ? null : body.get("reportCode");
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.pushWechat(reportCode)));
  }

  @PostMapping("/push/dingtalk")
  public ResponseEntity<ApiResponse<Map<String, Object>>> pushDingtalk(@RequestBody(required = false) Map<String, String> body) {
    String reportCode = body == null ? null : body.get("reportCode");
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.pushDingtalk(reportCode)));
  }

  @PostMapping("/push/test")
  public ResponseEntity<ApiResponse<Map<String, Object>>> pushTest(@RequestBody(required = false) Map<String, String> body) {
    String channel = body == null || !body.containsKey("channel") ? "WECHAT" : body.get("channel");
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.pushTest(channel)));
  }

  @GetMapping("/tasks")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> tasks(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.agentTasks(limit != null ? limit : 20)));
  }

  @PostMapping("/tasks/{taskCode}/run")
  public ResponseEntity<ApiResponse<Map<String, Object>>> runTask(@PathVariable String taskCode) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.runAgentTask(taskCode)));
  }

  @GetMapping("/push/logs")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> pushLogs(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.agentPushLogs(limit != null ? limit : 20)));
  }

  @GetMapping("/reports")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> reports(
      @RequestParam(required = false) String code,
      @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(researchPlatformService.agentReports(code, limit != null ? limit : 20)));
  }
}
