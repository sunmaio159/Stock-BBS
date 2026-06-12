package com.stockbbs.service;

import java.util.List;
import java.util.Map;

public interface PlatformAnalyticsService {

  Map<String, Object> getProfile(String stockCode);

  List<Map<String, Object>> getHotRank(int days, int limit);

  List<Map<String, Object>> getCollectHealth(int limit);

  List<?> getAlerts(String status, int limit);

  Map<String, Object> scanAlerts();
}
