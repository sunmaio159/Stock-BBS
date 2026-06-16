package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.EnhancementService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class EnhancementController {
  private final EnhancementService enhancementService;

  public EnhancementController(EnhancementService enhancementService) {
    this.enhancementService = enhancementService;
  }

  @GetMapping("/api/sources/fallback-plan/{businessType}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> fallbackPlan(@PathVariable String businessType) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.fallbackPlan(businessType)));
  }

  @PostMapping("/api/sources/fallback-run")
  public ResponseEntity<ApiResponse<Map<String, Object>>> fallbackRun(@RequestBody(required = false) Map<String, Object> body) {
    String businessType = body == null ? "MARKET_QUOTE" : String.valueOf(body.getOrDefault("businessType", "MARKET_QUOTE"));
    String code = body == null ? "" : String.valueOf(body.getOrDefault("code", ""));
    return ResponseEntity.ok(ApiResponse.success(enhancementService.runFallback(businessType, code)));
  }

  @GetMapping("/api/sectors")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> sectors(@RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.sectors(limit != null ? limit : 50)));
  }

  @GetMapping("/api/sectors/{id}/stocks")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> sectorStocks(@PathVariable String id) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.sectorStocks(id)));
  }

  @GetMapping("/api/sectors/rank/hot")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> hotSectors(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.hotSectors(limit != null ? limit : 20)));
  }

  @GetMapping("/api/themes/rotation")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> themeRotation(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.themeRotation(limit != null ? limit : 20)));
  }

  @GetMapping("/api/industry-chain/{themeCode}")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> industryChain(@PathVariable String themeCode) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.industryChain(themeCode)));
  }

  @GetMapping("/api/capital/rank")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> capitalRank(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.capitalRank(limit != null ? limit : 20)));
  }

  @GetMapping("/api/capital/{code}")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> capitalDetails(@PathVariable String code) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.capitalDetails(code)));
  }

  @GetMapping("/api/capital/abnormal")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> capitalAbnormal(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.capitalAbnormal(limit != null ? limit : 20)));
  }

  @GetMapping("/api/lhb/daily")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> lhbDaily(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.lhbDaily(limit != null ? limit : 20)));
  }

  @GetMapping("/api/lhb/detail")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> lhbDetail(@RequestParam(defaultValue = "") String tradeDate) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.lhbDetail(tradeDate)));
  }

  @GetMapping("/api/lhb/{stockCode}/traders")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> lhbTraderAnalysis(@PathVariable String stockCode) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.lhbTraderAnalysis(stockCode)));
  }

  @GetMapping("/api/lhb/seats/{seatName:.+}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> lhbSeatRank(@PathVariable String seatName) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.lhbSeatRank(seatName)));
  }

  @GetMapping("/api/limit-up/today")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> limitUpToday(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.limitUpToday(limit != null ? limit : 20)));
  }

  @GetMapping("/api/news/latest")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> latestNews(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.latestNews(limit != null ? limit : 20)));
  }

  @GetMapping("/api/events/latest")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> latestEvents(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.latestEvents(limit != null ? limit : 20)));
  }

  @PostMapping("/api/events/score")
  public ResponseEntity<ApiResponse<Map<String, Object>>> scoreEvents() {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.scoreEvents()));
  }

  @GetMapping("/api/factors/definitions")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> factorDefinitions(@RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.factorDefinitions(limit != null ? limit : 50)));
  }

  @GetMapping("/api/factors/history")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> factorHistory(
      @RequestParam(defaultValue = "total_score") String factorCode,
      @RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.factorIc(factorCode, limit != null ? limit : 50)));
  }

  @PostMapping("/api/factors/evaluate")
  public ResponseEntity<ApiResponse<Map<String, Object>>> evaluateFactor(@RequestBody(required = false) Map<String, Object> body) {
    String code = body == null ? "total_score" : String.valueOf(body.getOrDefault("factorCode", "total_score"));
    return ResponseEntity.ok(ApiResponse.success(enhancementService.evaluateFactor(code)));
  }

  @GetMapping("/api/strategies")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> strategies(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.strategies(limit != null ? limit : 20)));
  }

  @PostMapping("/api/strategies")
  public ResponseEntity<ApiResponse<Map<String, Object>>> saveStrategy(@RequestBody Map<String, Object> body) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.saveStrategy(body)));
  }

  @GetMapping("/api/backtests/{id}/equity-curve")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> equityCurve(@PathVariable String id, @RequestParam(defaultValue = "200") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.equityCurve(id, limit != null ? limit : 200)));
  }

  @PostMapping("/api/backtests/compare")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> compareBacktests(@RequestBody(required = false) Map<String, List<String>> body) {
    List<String> taskCodes = body == null ? List.of() : body.getOrDefault("taskCodes", List.of());
    if (taskCodes.size() > 20) {
      return ResponseEntity.badRequest().body(ApiResponse.badRequest("最多对比 20 个回测"));
    }
    return ResponseEntity.ok(ApiResponse.success(enhancementService.compareBacktests(taskCodes)));
  }

  @GetMapping("/api/agent/run-logs")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> agentRunLogs(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.agentRunLogs(limit != null ? limit : 20)));
  }

  @GetMapping("/api/agent/assets/{reportCode}")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> agentAssets(@PathVariable String reportCode, @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.agentAssets(reportCode, limit != null ? limit : 20)));
  }

  @PostMapping("/api/agent/reports/{id}/render")
  public ResponseEntity<ApiResponse<Map<String, Object>>> renderReport(@PathVariable String id) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.renderAgentReport(id)));
  }

  @GetMapping("/api/search")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> search(@RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.search(keyword, limit != null ? limit : 20)));
  }

  @GetMapping("/api/search/trends")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> searchTrends(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.searchTrends(limit != null ? limit : 20)));
  }

  @PostMapping("/api/search/reindex")
  public ResponseEntity<ApiResponse<Map<String, Object>>> reindex() {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.rebuildSearch()));
  }

  @GetMapping("/api/knowledge/query")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> knowledgeQuery(@RequestParam(defaultValue = "") String keyword, @RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.knowledgeQuery(keyword, limit != null ? limit : 20)));
  }

  @GetMapping("/api/admin/roles")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> roles() {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.roles()));
  }

  @GetMapping("/api/admin/permissions")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> permissions() {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.permissions()));
  }

  @GetMapping("/api/admin/role-permissions")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> rolePermissions() {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.rolePermissionBindings()));
  }

  @GetMapping("/api/admin/audit-logs")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> auditLogs(@RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.loginLogs(limit != null ? limit : 50)));
  }

  @GetMapping("/api/admin/secrets")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> secrets(@RequestParam(defaultValue = "20") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(enhancementService.secrets(limit != null ? limit : 20)));
  }
}
