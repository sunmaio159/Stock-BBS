package com.stockbbs.controller;

import com.stockbbs.mapper.CollectTaskMapper;
import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.CollectTask;
import com.stockbbs.model.CollectTaskRun;
import com.stockbbs.model.DataSourceStatus;
import com.stockbbs.service.DataQualityService;
import com.stockbbs.service.FactorService;
import com.stockbbs.service.MarketService;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/collect")
public class CollectController {
  private final CollectTaskMapper collectTaskMapper;
  private final MarketService marketService;
  private final FactorService factorService;
  private final DataQualityService dataQualityService;

  public CollectController(CollectTaskMapper collectTaskMapper, MarketService marketService,
      FactorService factorService, DataQualityService dataQualityService) {
    this.collectTaskMapper = collectTaskMapper;
    this.marketService = marketService;
    this.factorService = factorService;
    this.dataQualityService = dataQualityService;
  }

  @GetMapping("/tasks")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> tasks() {
    return ResponseEntity.ok(ApiResponse.success(collectTaskMapper.findTaskSummaries()));
  }

  @PostMapping("/tasks/{id}/run")
  public ResponseEntity<ApiResponse<Map<String, Object>>> runTask(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
    CollectTask task = collectTaskMapper.findById(id);
    if (task == null) {
      return ResponseEntity.status(404).body(ApiResponse.notFound("采集任务不存在：" + id));
    }
    if ("MARKET_KLINE_DAY".equals(task.getTaskType())) {
      String code = stringValue(body, "stockCode");
      return ResponseEntity.ok(ApiResponse.success(marketService.collectKline(code, 120)));
    }
    if ("MARKET_QUOTE".equals(task.getTaskType())) {
      Object codesValue = body == null ? null : body.get("codes");
      List<String> codes = codesValue instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
      return ResponseEntity.ok(ApiResponse.success(marketService.collectQuotes(codes)));
    }
    if ("FACTOR_DAILY".equals(task.getTaskType())) {
      Object codesValue = body == null ? null : body.get("codes");
      List<String> codes = codesValue instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
      return ResponseEntity.ok(ApiResponse.success(factorService.calculateDaily(codes)));
    }
    if ("DATA_QUALITY".equals(task.getTaskType())) {
      return ResponseEntity.ok(ApiResponse.success(dataQualityService.runChecks()));
    }
    return ResponseEntity.badRequest().body(ApiResponse.badRequest("不支持的任务类型：" + task.getTaskType()));
  }

  @GetMapping("/tasks/{id}/runs")
  public ResponseEntity<ApiResponse<List<CollectTaskRun>>> runs(@PathVariable Long id, @RequestParam(defaultValue = "50") Integer limit) {
    int safeLimit = limit == null || limit <= 0 || limit > 200 ? 50 : limit;
    return ResponseEntity.ok(ApiResponse.success(collectTaskMapper.findRuns(id, safeLimit)));
  }

  @GetMapping("/sources")
  public ResponseEntity<ApiResponse<List<DataSourceStatus>>> sources() {
    return ResponseEntity.ok(ApiResponse.success(collectTaskMapper.findSources()));
  }

  @DeleteMapping("/tasks/{id}")
  @Transactional
  public ResponseEntity<ApiResponse<Map<String, Object>>> deleteTask(@PathVariable Long id) {
    CollectTask task = collectTaskMapper.findById(id);
    if (task == null) {
      return ResponseEntity.status(404).body(ApiResponse.notFound("采集任务不存在：" + id));
    }
    collectTaskMapper.deleteRunsByTaskId(id);
    collectTaskMapper.deleteTaskById(id);
    return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", id)));
  }

  private String stringValue(Map<String, Object> body, String key) {
    Object value = body == null ? null : body.get(key);
    return value == null ? "" : String.valueOf(value);
  }
}
