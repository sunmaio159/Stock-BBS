package com.stockbbs.service;

import com.stockbbs.model.DataQualityCheckResult;

import java.util.List;
import java.util.Map;

public interface DataQualityService {

  Map<String, Object> runChecks();

  List<DataQualityCheckResult> getRecentResults(String status, int limit);

  List<Map<String, Object>> getSummary();
}
