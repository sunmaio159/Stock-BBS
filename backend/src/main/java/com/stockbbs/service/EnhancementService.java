package com.stockbbs.service;

import java.util.List;
import java.util.Map;

public interface EnhancementService {

  Map<String, Object> fallbackPlan(String businessType);

  Map<String, Object> runFallback(String businessType, String code);

  List<Map<String, Object>> sectors(int limit);

  List<Map<String, Object>> sectorStocks(String sectorCode);

  List<Map<String, Object>> hotSectors(int limit);

  List<Map<String, Object>> themeRotation(int limit);

  List<Map<String, Object>> industryChain(String themeCode);

  List<Map<String, Object>> capitalRank(int limit);

  List<Map<String, Object>> capitalDetails(String stockCode);

  List<Map<String, Object>> capitalAbnormal(int limit);

  List<Map<String, Object>> lhbDaily(int limit);

  List<Map<String, Object>> lhbDetail(String tradeDate);

  List<Map<String, Object>> lhbTraderAnalysis(String stockCode);

  Map<String, Object> lhbSeatRank(String seatName);

  List<Map<String, Object>> limitUpToday(int limit);

  List<Map<String, Object>> latestNews(int limit);

  List<Map<String, Object>> eventTimeline(String stockCode, int limit);

  List<Map<String, Object>> latestEvents(int limit);

  Map<String, Object> extractEvents();

  Map<String, Object> scoreEvents();

  List<Map<String, Object>> factorDefinitions(int limit);

  List<Map<String, Object>> factorRanks(String factorCode, int limit);

  List<Map<String, Object>> factorIc(String factorCode, int limit);

  Map<String, Object> evaluateFactor(String factorCode);

  List<Map<String, Object>> strategies(int limit);

  Map<String, Object> saveStrategy(Map<String, Object> body);

  List<Map<String, Object>> compareBacktests(List<String> taskCodes);

  List<Map<String, Object>> equityCurve(String taskCode, int limit);

  List<Map<String, Object>> agentRunLogs(int limit);

  List<Map<String, Object>> agentAssets(String reportCode, int limit);

  Map<String, Object> renderAgentReport(String reportCode);

  List<Map<String, Object>> search(String keyword, int limit);

  List<Map<String, Object>> searchTrends(int limit);

  Map<String, Object> rebuildSearch();

  List<Map<String, Object>> knowledgeQuery(String keyword, int limit);

  List<Map<String, Object>> roles();

  List<Map<String, Object>> permissions();

  List<Map<String, Object>> rolePermissionBindings();

  List<Map<String, Object>> loginLogs(int limit);

  List<Map<String, Object>> secrets(int limit);
}
