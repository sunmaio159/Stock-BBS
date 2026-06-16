package com.stockbbs.service;

import java.util.List;
import java.util.Map;

public interface FoundationService {

  List<Map<String, Object>> sources();

  Map<String, Object> testSource(Long id);

  Map<String, Object> toggleSource(Long id, boolean enabled);

  List<Map<String, Object>> sourceHealth();

  List<Map<String, Object>> sourceCallLogs(int limit);

  Map<String, Object> todayCalendar();

  List<Map<String, Object>> tradeDays(int limit);

  Map<String, Object> prevTradeDay(String date);

  Map<String, Object> nextTradeDay(String date);

  Map<String, Object> syncCalendar();

  List<Map<String, Object>> metadataTables();

  Map<String, Object> metadataTable(String tableName);

  List<Map<String, Object>> metadataIndicators();

  Map<String, Object> saveMetadataIndicator(Map<String, Object> body);

  List<Map<String, Object>> metadataLineage(String tableName);

  List<Map<String, Object>> qualityIssues(int limit);

  Map<String, Object> createBackfillTask(Map<String, Object> body);

  Map<String, Object> createRecalcTask(Map<String, Object> body);

  Map<String, Object> runBackup();

  List<Map<String, Object>> backupRecords(int limit);

  List<Map<String, Object>> agentTemplates(int limit);

  Map<String, Object> saveAgentTemplate(Map<String, Object> body);
}
