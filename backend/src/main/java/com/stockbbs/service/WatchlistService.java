package com.stockbbs.service;

import java.util.List;
import java.util.Map;

public interface WatchlistService {

  /** 获取用户自选股列表 */
  List<Map<String, Object>> list(Long userId, String group);

  /** 添加自选股 */
  Map<String, Object> add(Long userId, String stockCode, String stockName, String group);

  /** 删除自选股 */
  void remove(Long id);

  /** 更新自选股设置 */
  Map<String, Object> update(Long id, Map<String, Object> body);

  /** 获取自选股实时行情（含提醒检测） */
  List<Map<String, Object>> getQuotesWithAlerts(Long userId);

  /** 获取提醒日志 */
  List<Map<String, Object>> getAlerts(Long userId, int limit);

  /** 标记提醒为已读 */
  void markAlertRead(Long alertId);

  /** 获取分组列表 */
  List<String> getGroups(Long userId);

  /** 执行价格快照和异动检测（定时任务调用） */
  void snapshotAndDetect();
}
