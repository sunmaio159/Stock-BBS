package com.stockbbs.service;

import java.util.List;
import java.util.Map;

public interface ResearchPlatformService {

  Map<String, Object> overview(String code);

  Map<String, Object> financeSummary(String code);

  List<Map<String, Object>> financeReports(String code, int limit);

  Map<String, Object> financeValuation(String code);

  Map<String, Object> capitalFlow(String code);

  List<Map<String, Object>> northboundRank(int limit);

  List<Map<String, Object>> eventsTimeline(String code, int limit);

  List<Map<String, Object>> newsSearch(String keyword, int limit);

  List<Map<String, Object>> opinionTopics(String code);

  Map<String, Object> bullBear(String code);

  Map<String, Object> rerunSentiment(String code);

  List<Map<String, Object>> backtestTasks(int limit);

  Map<String, Object> backtestMetrics(Long id);

  List<Map<String, Object>> backtestTrades(Long id, int limit);

  Map<String, Object> runBacktest(Map<String, Object> request);

  List<Map<String, Object>> agentTasks(int limit);

  Map<String, Object> runAgentTask(String taskCode);

  List<Map<String, Object>> agentReports(String code, int limit);

  Map<String, Object> generateStockReport(String code);

  Map<String, Object> generateWatchlistReport();

  Map<String, Object> pushWechat(String reportCode);

  Map<String, Object> pushDingtalk(String reportCode);

  Map<String, Object> pushTest(String channel);

  List<Map<String, Object>> agentPushLogs(int limit);

  List<Map<String, Object>> users(int limit);

  List<Map<String, Object>> operationLogs(int limit);

  Map<String, Object> extractEvents(Map<String, Object> body);

  Map<String, Object> eventDigest(String code);
}
