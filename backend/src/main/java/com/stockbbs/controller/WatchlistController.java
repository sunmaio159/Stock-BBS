package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.WatchlistService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/watchlist")
public class WatchlistController {

  private final WatchlistService watchlistService;

  public WatchlistController(WatchlistService watchlistService) {
    this.watchlistService = watchlistService;
  }

  /** 获取用户自选股列表 */
  @GetMapping
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> list(
      @RequestParam(required = false) String group,
      @RequestParam(defaultValue = "1") Long userId) {
    return ResponseEntity.ok(ApiResponse.success(watchlistService.list(userId, group)));
  }

  /** 添加自选股 */
  @PostMapping
  public ResponseEntity<ApiResponse<Map<String, Object>>> add(@RequestBody Map<String, Object> body) {
    Long userId = Long.valueOf(body.get("userId").toString());
    String stockCode = (String) body.get("stockCode");
    String stockName = (String) body.get("stockName");
    String group = body.getOrDefault("group", "默认").toString();
    return ResponseEntity.ok(ApiResponse.success(watchlistService.add(userId, stockCode, stockName, group)));
  }

  /** 删除自选股 */
  @DeleteMapping("/{id}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> remove(@PathVariable Long id) {
    watchlistService.remove(id);
    return ResponseEntity.ok(ApiResponse.success(Map.of("deleted", id)));
  }

  /** 更新自选股设置（价格提醒、分组、排序等） */
  @PutMapping("/{id}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
    return ResponseEntity.ok(ApiResponse.success(watchlistService.update(id, body)));
  }

  /** 获取自选股实时行情 */
  @GetMapping("/quotes")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> quotes(
      @RequestParam(defaultValue = "1") Long userId) {
    return ResponseEntity.ok(ApiResponse.success(watchlistService.getQuotesWithAlerts(userId)));
  }

  /** 获取提醒日志 */
  @GetMapping("/alerts")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> alerts(
      @RequestParam(defaultValue = "1") Long userId,
      @RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(watchlistService.getAlerts(userId, limit)));
  }

  /** 标记提醒为已读 */
  @PutMapping("/alerts/{alertId}/read")
  public ResponseEntity<ApiResponse<Map<String, Object>>> markRead(@PathVariable Long alertId) {
    watchlistService.markAlertRead(alertId);
    return ResponseEntity.ok(ApiResponse.success(Map.of("read", alertId)));
  }

  /** 获取分组列表 */
  @GetMapping("/groups")
  public ResponseEntity<ApiResponse<List<String>>> groups(@RequestParam(defaultValue = "1") Long userId) {
    return ResponseEntity.ok(ApiResponse.success(watchlistService.getGroups(userId)));
  }
}
