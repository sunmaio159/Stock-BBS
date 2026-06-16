package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.CollectLog;
import com.stockbbs.model.StockConfig;
import com.stockbbs.mapper.CollectLogMapper;
import com.stockbbs.mapper.StockConfigMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/config")
public class StockConfigController {

  private final StockConfigMapper stockConfigMapper;
  private final CollectLogMapper collectLogMapper;

  public StockConfigController(StockConfigMapper stockConfigMapper,
      CollectLogMapper collectLogMapper) {
    this.stockConfigMapper = stockConfigMapper;
    this.collectLogMapper = collectLogMapper;
  }

  @GetMapping("/stocks")
  public ResponseEntity<ApiResponse<List<StockConfig>>> getMonitoredStocks(
      @RequestParam(required = false, defaultValue = "1") Integer isMonitor) {
    return ResponseEntity.ok(ApiResponse.success(stockConfigMapper.findByIsMonitor(isMonitor)));
  }

  @GetMapping("/stocks/codes")
  public ResponseEntity<ApiResponse<Map<String, String>>> getMonitoredCodeNameMap() {
    List<StockConfig> configs = stockConfigMapper.findByIsMonitor(1);
    Map<String, String> map = configs.stream()
        .collect(Collectors.toMap(StockConfig::getStockCode, StockConfig::getStockName));
    return ResponseEntity.ok(ApiResponse.success(map));
  }

  @PutMapping("/stocks")
  @Transactional
  public ResponseEntity<ApiResponse<StockConfig>> updateStockConfig(@RequestBody StockConfig updated) {
    if (updated.getStockCode() == null || updated.getStockCode().isBlank()) {
      return ResponseEntity.badRequest().body(ApiResponse.badRequest("stockCode is required"));
    }
    StockConfig existing = stockConfigMapper.findByStockCode(updated.getStockCode());
    if (existing == null) {
      return ResponseEntity.status(404).body(ApiResponse.notFound("股票配置不存在：" + updated.getStockCode()));
    }
    if (updated.getStockName() != null) existing.setStockName(updated.getStockName());
    if (updated.getGubaName() != null) existing.setGubaName(updated.getGubaName());
    if (updated.getIsMonitor() != null) existing.setIsMonitor(updated.getIsMonitor());
    if (updated.getCollectInterval() != null) existing.setCollectInterval(updated.getCollectInterval());
    stockConfigMapper.update(existing);
    return ResponseEntity.ok(ApiResponse.success(existing));
  }

  @PostMapping("/stocks")
  @Transactional
  public ResponseEntity<ApiResponse<Map<String, Object>>> addStockConfigs(@RequestBody List<StockConfig> configs) {
    if (configs == null || configs.isEmpty()) {
      return ResponseEntity.ok(ApiResponse.success(Map.of("saved", 0, "configs", List.of())));
    }
    if (configs.size() > 200) {
      return ResponseEntity.badRequest().body(ApiResponse.badRequest("单次最多添加 200 个股票配置"));
    }

    Map<String, StockConfig> uniqueMap = new LinkedHashMap<>();
    for (StockConfig c : configs) {
      if (c.getStockCode() == null || c.getStockCode().isBlank()) continue;
      c.setIsMonitor(c.getIsMonitor() != null ? c.getIsMonitor() : 1);
      c.setCollectInterval(c.getCollectInterval() != null ? c.getCollectInterval() : 60);
      uniqueMap.put(c.getStockCode(), c);
    }

    List<String> allCodes = new ArrayList<>(uniqueMap.keySet());
    List<StockConfig> existing = stockConfigMapper.findByStockCodeIn(allCodes);
    Set<String> existingCodes = new HashSet<>();
    List<StockConfig> updatedList = new ArrayList<>();
    for (StockConfig e : existing) {
      existingCodes.add(e.getStockCode());
      StockConfig updated = uniqueMap.get(e.getStockCode());
      if (updated.getStockName() != null && !updated.getStockName().isEmpty()) e.setStockName(updated.getStockName());
      if (updated.getGubaName() != null && !updated.getGubaName().isEmpty()) e.setGubaName(updated.getGubaName());
      stockConfigMapper.update(e);
      updatedList.add(e);
    }

    List<StockConfig> toInsert = new ArrayList<>();
    for (String code : allCodes) {
      if (!existingCodes.contains(code)) {
        stockConfigMapper.insert(uniqueMap.get(code));
        toInsert.add(uniqueMap.get(code));
      }
    }

    List<StockConfig> allSaved = new ArrayList<>(updatedList);
    allSaved.addAll(toInsert);
    return ResponseEntity.ok(ApiResponse.success(Map.of("saved", allSaved.size(), "configs", allSaved)));
  }

  @DeleteMapping("/stocks/{code}")
  @Transactional
  public ResponseEntity<ApiResponse<Map<String, Object>>> deleteStockConfig(@PathVariable String code) {
    StockConfig config = stockConfigMapper.findByStockCode(code);
    if (config == null) {
      return ResponseEntity.status(404).body(ApiResponse.notFound("股票配置不存在：" + code));
    }
    stockConfigMapper.deleteByStockCode(code);
    return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", code)));
  }

  @GetMapping("/collect-logs")
  public ResponseEntity<ApiResponse<List<CollectLog>>> getCollectLogs(
      @RequestParam(defaultValue = "10") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(collectLogMapper.findTop10ByOrderByCollectTimeDesc()));
  }
}
