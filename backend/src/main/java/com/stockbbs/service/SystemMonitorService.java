package com.stockbbs.service;

import java.util.List;
import java.util.Map;

public interface SystemMonitorService {

  Map<String, Object> health();

  Map<String, Object> metrics();

  List<Map<String, Object>> recentErrors(int limit);
}
