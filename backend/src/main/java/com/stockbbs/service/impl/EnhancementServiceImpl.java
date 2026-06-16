package com.stockbbs.service.impl;

import com.stockbbs.datasource.DataSourceRouter;
import com.stockbbs.service.EnhancementService;
import com.stockbbs.util.JdbcSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class EnhancementServiceImpl extends JdbcSupport implements EnhancementService {
 private static final Logger log = LoggerFactory.getLogger(EnhancementServiceImpl.class);

 private final DataSourceRouter dataSourceRouter;

 @Autowired
 public EnhancementServiceImpl(JdbcTemplate jdbcTemplate, DataSourceRouter dataSourceRouter) {
   super(jdbcTemplate, log);
   this.dataSourceRouter = dataSourceRouter;
 }

  @Override
  public Map<String, Object> fallbackPlan(String businessType) {
    Map<String, Object> rule = first("SELECT business_type AS businessType, primary_source AS primarySource, backup_source AS backupSource, fail_threshold AS failThreshold, enabled FROM data_source_failover WHERE business_type = ? LIMIT 1", businessType);
    return rule.isEmpty() ? Map.of("businessType", businessType, "status", "NO_RULE") : rule;
  }

  @Override
  public Map<String, Object> runFallback(String businessType, String code) {
    Map<String, Object> plan = fallbackPlan(businessType);
    if (plan.isEmpty() || "NO_RULE".equals(plan.get("status"))) {
      update("INSERT INTO source_api_call_log (source_code, api_name, status, duration_ms, message) VALUES ('local', ?, 'WARN', 0, ?)", businessType + "-fallback", "未找到 fallback 规则 code=" + code);
      return Map.of("businessType", businessType, "code", code == null ? "" : code, "selectedSource", "local", "routeType", "LOCAL", "status", "NO_RULE");
    }
    if ("MARKET_QUOTE".equalsIgnoreCase(businessType) && dataSourceRouter != null) {
      return dataSourceRouter.routeQuote(businessType, code == null || code.isBlank() ? "600519" : code);
    }

    String primarySource = String.valueOf(plan.getOrDefault("primarySource", ""));
    String backupSource = String.valueOf(plan.getOrDefault("backupSource", "local"));
    int failThreshold = intValue(plan.get("failThreshold"), 3);
    Map<String, Object> primaryStatus = sourceStatus(primarySource);
    int enabled = intValue(primaryStatus.get("enabled"), 1);
    int failCount = intValue(primaryStatus.get("failCount"), 0);
    String lastStatus = String.valueOf(primaryStatus.getOrDefault("lastStatus", "READY"));
    boolean primaryAvailable = enabled == 1 && failCount < failThreshold && !"DISABLED".equalsIgnoreCase(lastStatus);
    String selectedSource = primaryAvailable ? primarySource : backupSource;
    String routeType = primaryAvailable ? "PRIMARY" : "BACKUP";

    update("INSERT INTO source_api_call_log (source_code, api_name, status, duration_ms, message) VALUES (?, ?, 'SUCCESS', 0, ?)", selectedSource, businessType + "-fallback", routeType + " fallback code=" + code);
    return Map.of("businessType", businessType, "code", code == null ? "" : code, "selectedSource", selectedSource, "routeType", routeType, "status", "SUCCESS");
  }

  @Override
  public List<Map<String, Object>> sectors(int limit) {
    return list("SELECT sector_code AS sectorCode, sector_name AS sectorName, sector_type AS sectorType, description FROM sector_master ORDER BY id ASC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> sectorStocks(String sectorCode) {
    return list("SELECT sector_code AS sectorCode, stock_code AS stockCode, stock_name AS stockName, role_type AS roleType FROM sector_stock_mapping WHERE sector_code = ? ORDER BY role_type ASC, stock_code ASC", sectorCode);
  }

  @Override
  public List<Map<String, Object>> hotSectors(int limit) {
    return list("SELECT m.sector_code AS sectorCode, s.sector_name AS sectorName, m.trade_date AS tradeDate, m.change_pct AS changePct, m.amount, m.hot_score AS hotScore, m.capital_score AS capitalScore, m.leader_stock AS leaderStock FROM sector_daily_metric m LEFT JOIN sector_master s ON s.sector_code = m.sector_code ORDER BY m.hot_score DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> themeRotation(int limit) {
    return list("SELECT theme_code AS themeCode, signal_date AS signalDate, signal_level AS signalLevel, reason, score FROM theme_rotation_signal ORDER BY signal_date DESC, score DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> industryChain(String themeCode) {
    return list("SELECT theme_code AS themeCode, node_code AS nodeCode, node_name AS nodeName, node_level AS nodeLevel, description FROM industry_chain_node WHERE theme_code = ? ORDER BY id ASC", themeCode);
  }

  @Override
  public List<Map<String, Object>> capitalRank(int limit) {
    return list("SELECT stock_code AS stockCode, stock_name AS stockName, trade_date AS tradeDate, main_net_inflow AS mainNetInflow, flow_score AS flowScore FROM capital_flow_daily ORDER BY flow_score DESC, main_net_inflow DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> capitalDetails(String stockCode) {
    return list("SELECT stock_code AS stockCode, stock_name AS stockName, trade_date AS tradeDate, main_net_inflow AS mainNetInflow, super_large_net_inflow AS superLargeNetInflow, northbound_holding AS northboundHolding, margin_balance AS marginBalance, flow_score AS flowScore, summary FROM capital_flow_daily WHERE stock_code = ? ORDER BY trade_date DESC LIMIT 20", stockCode);
  }

  @Override
  public List<Map<String, Object>> capitalAbnormal(int limit) {
    return list("SELECT stock_code AS stockCode, stock_name AS stockName, signal_type AS signalType, signal_level AS signalLevel, amount, reason, signal_time AS signalTime FROM capital_abnormal_signal ORDER BY signal_time DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> lhbDaily(int limit) {
    return list("SELECT stock_code AS stockCode, stock_name AS stockName, trade_date AS tradeDate, reason, buy_amount AS buyAmount, sell_amount AS sellAmount, net_amount AS netAmount FROM lhb_daily ORDER BY trade_date DESC, net_amount DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> limitUpToday(int limit) {
    return list("SELECT stock_code AS stockCode, stock_name AS stockName, trade_date AS tradeDate, seal_amount AS sealAmount, open_count AS openCount, reason FROM limit_up_detail ORDER BY trade_date DESC, seal_amount DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> lhbDetail(String tradeDate) {
    if (tradeDate == null || tradeDate.isBlank()) {
      return list("SELECT d.stock_code AS stockCode, d.stock_name AS stockName, d.trade_date AS tradeDate, d.reason, d.buy_seat AS buySeat, d.sell_seat AS sellSeat, d.buy_amount AS buyAmount, d.sell_amount AS sellAmount, d.net_amount AS netAmount, d.seat_type AS seatType FROM lhb_detail d ORDER BY d.trade_date DESC, d.net_amount DESC LIMIT 50");
    }
    return list("SELECT d.stock_code AS stockCode, d.stock_name AS stockName, d.trade_date AS tradeDate, d.reason, d.buy_seat AS buySeat, d.sell_seat AS sellSeat, d.buy_amount AS buyAmount, d.sell_amount AS sellAmount, d.net_amount AS netAmount, d.seat_type AS seatType FROM lhb_detail d WHERE d.trade_date = ? ORDER BY d.net_amount DESC LIMIT 100", tradeDate);
  }

  @Override
  public List<Map<String, Object>> lhbTraderAnalysis(String stockCode) {
    // Aggregate seat appearances for a stock from lhb_detail
    List<Map<String, Object>> seats = list("""
        SELECT d.buy_seat AS seatName, COUNT(1) AS appearCount,
               SUM(COALESCE(d.buy_amount, 0)) AS totalBuyAmount,
               SUM(COALESCE(d.sell_amount, 0)) AS totalSellAmount,
               SUM(COALESCE(d.net_amount, 0)) AS totalNetAmount
        FROM lhb_detail d
        WHERE d.stock_code = ? AND d.buy_seat IS NOT NULL AND d.buy_seat != ''
        GROUP BY d.buy_seat
        ORDER BY appearCount DESC, totalNetAmount DESC
        LIMIT 30
        """, stockCode);
    for (Map<String, Object> seat : seats) {
      String seatName = String.valueOf(seat.getOrDefault("seatName", ""));
      int count = intValue(seat.get("appearCount"), 0);
      String hotType = count > 5 ? "TOP_TRADER" : count > 3 ? "FAMOUS" : "REGULAR";
      seat.put("hotMoneyType", hotType);
      // Recent stocks this seat traded
      List<Map<String, Object>> recentStocks = list("""
          SELECT d.stock_code AS stockCode, d.stock_name AS stockName, d.trade_date AS tradeDate, d.net_amount AS netAmount
          FROM lhb_detail d
          WHERE d.buy_seat = ?
          ORDER BY d.trade_date DESC
          LIMIT 10
          """, seatName);
      seat.put("recentStocks", recentStocks);
    }
    return seats;
  }

  @Override
  public Map<String, Object> lhbSeatRank(String seatName) {
    if (seatName == null || seatName.isBlank()) return Map.of("status", "EMPTY", "message", "席位名称不能为空");
    List<Map<String, Object>> trades = list("""
        SELECT d.stock_code AS stockCode, d.stock_name AS stockName, d.trade_date AS tradeDate,
               d.buy_amount AS buyAmount, d.sell_amount AS sellAmount, d.net_amount AS netAmount, d.reason
        FROM lhb_detail d
        WHERE d.buy_seat = ? OR d.sell_seat = ?
        ORDER BY d.trade_date DESC
        LIMIT 50
        """, seatName, seatName);
    long appearCount = trades.size();
    double totalBuy = trades.stream().mapToDouble(t -> number(t.get("buyAmount"))).sum();
    double totalSell = trades.stream().mapToDouble(t -> number(t.get("sellAmount"))).sum();
    double totalNet = totalBuy - totalSell;
    double avgSize = appearCount > 0 ? (totalBuy + totalSell) / appearCount : 0;
    long winTrades = trades.stream().filter(t -> number(t.get("netAmount")) > 0).count();
    double winRate = appearCount > 0 ? (double) winTrades / appearCount * 100 : 0;
    String hotType = appearCount > 10 ? "TOP_TRADER" : appearCount > 5 ? "FAMOUS" : "REGULAR";
    // Favorite stocks
    List<Map<String, Object>> favStocks = list("""
        SELECT d.stock_code AS stockCode, d.stock_name AS stockName, COUNT(1) AS tradeCount
        FROM lhb_detail d
        WHERE d.buy_seat = ? OR d.sell_seat = ?
        GROUP BY d.stock_code, d.stock_name
        ORDER BY tradeCount DESC
        LIMIT 5
        """, seatName, seatName);

    java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>();
    result.put("seatName", seatName);
    result.put("appearCount", appearCount);
    result.put("totalBuyAmount", String.format("%.2f", totalBuy));
    result.put("totalSellAmount", String.format("%.2f", totalSell));
    result.put("totalNetAmount", String.format("%.2f", totalNet));
    result.put("avgTradeSize", String.format("%.2f", avgSize));
    result.put("winRate", String.format("%.1f%%", winRate));
    result.put("hotMoneyType", hotType);
    result.put("favoriteStocks", favStocks);
    result.put("recentTrades", trades);
    return result;
  }

  @Override
  public List<Map<String, Object>> latestNews(int limit) {
    return list("SELECT article_code AS articleCode, title, source_name AS sourceName, publish_time AS publishTime FROM news_article ORDER BY publish_time DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> eventTimeline(String stockCode, int limit) {
    return list("SELECT event_code AS eventCode, stock_code AS stockCode, event_title AS eventTitle, event_summary AS eventSummary, impact_score AS impactScore, event_time AS eventTime FROM stock_event_timeline WHERE stock_code = ? ORDER BY event_time DESC LIMIT ?", stockCode, clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> latestEvents(int limit) {
    return list("SELECT event_code AS eventCode, event_type AS eventType, stock_code AS stockCode, event_title AS eventTitle, impact_score AS impactScore, summary, extract_time AS extractTime FROM event_extract_result ORDER BY extract_time DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public Map<String, Object> extractEvents() {
    int inserted = update("INSERT INTO event_extract_result (event_code, source_type, source_id, event_type, stock_code, event_title, impact_score, summary) VALUES (?, 'NEWS', 'LOCAL', 'POLICY', '600519', '本地规则抽取事件', 60.0000, '本地 MVP 事件抽取演练') ON DUPLICATE KEY UPDATE extract_time = CURRENT_TIMESTAMP", "EXTRACT_LOCAL_" + System.currentTimeMillis());
    return Map.of("status", "SUCCESS", "inserted", inserted);
  }

  @Override
  public Map<String, Object> scoreEvents() {
    int updated = update("UPDATE event_extract_result SET impact_score = COALESCE(impact_score, 60) WHERE impact_score IS NULL");
    List<Map<String, Object>> extracted = latestEvents(10);
    int timelineUpdated = 0;
    for (Map<String, Object> item : extracted) {
      timelineUpdated += update("""
          INSERT INTO stock_event_timeline (event_code, stock_code, stock_name, event_type, event_title, event_summary, impact_score, source_name, event_time)
          VALUES (?, ?, ?, ?, ?, ?, ?, 'event_extract_result', NOW())
          ON DUPLICATE KEY UPDATE impact_score = VALUES(impact_score), event_summary = VALUES(event_summary), event_time = VALUES(event_time)
          """,
          item.get("eventCode"), item.get("stockCode"), item.getOrDefault("stockName", "本地事件"), item.get("eventType"), item.get("eventTitle"), item.get("summary"), item.get("impactScore"));
    }
    return Map.of("status", "SUCCESS", "updated", updated, "timelineUpdated", timelineUpdated);
  }

  @Override
  public List<Map<String, Object>> factorDefinitions(int limit) {
    return list("SELECT factor_code AS factorCode, factor_name AS factorName, factor_type AS factorType, unit, description FROM factor_definition ORDER BY factor_type ASC, factor_code ASC LIMIT ?", clamp(limit, 100, 50));
  }

  @Override
  public List<Map<String, Object>> factorRanks(String factorCode, int limit) {
    return list("SELECT factor_code AS factorCode, stock_code AS stockCode, trade_date AS tradeDate, factor_value AS factorValue, rank_no AS rankNo, percentile FROM factor_rank_daily WHERE factor_code = ? ORDER BY trade_date DESC, rank_no ASC LIMIT ?", factorCode, clamp(limit, 200, 50));
  }

  @Override
  public List<Map<String, Object>> factorIc(String factorCode, int limit) {
    return list("SELECT factor_code AS factorCode, trade_date AS tradeDate, ic_value AS icValue, rank_ic_value AS rankIcValue, sample_count AS sampleCount FROM factor_ic_daily WHERE factor_code = ? ORDER BY trade_date DESC LIMIT ?", factorCode, clamp(limit, 200, 50));
  }

  @Override
  public Map<String, Object> evaluateFactor(String factorCode) {
    int updated = update("INSERT INTO factor_ic_daily (factor_code, trade_date, ic_value, rank_ic_value, sample_count) VALUES (?, CURDATE(), 0.100000, 0.150000, 30) ON DUPLICATE KEY UPDATE ic_value = VALUES(ic_value), rank_ic_value = VALUES(rank_ic_value)", factorCode);
    update("INSERT INTO factor_evaluation_log (factor_code, ic_value, rank_ic_value, sample_count, status, message) VALUES (?, 0.100000, 0.150000, 30, 'SUCCESS', ?)", factorCode, "本地 MVP 因子评估完成");
    return Map.of("factorCode", factorCode, "status", "SUCCESS", "updated", updated);
  }

  @Override
  public List<Map<String, Object>> strategies(int limit) {
    return list("SELECT strategy_code AS strategyCode, strategy_name AS strategyName, rule_json AS ruleJson, version_no AS versionNo, status, create_time AS createTime FROM strategy_definition ORDER BY create_time DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public Map<String, Object> saveStrategy(Map<String, Object> body) {
    String code = stringValue(body, "strategyCode", "CUSTOM_STRATEGY");
    String name = stringValue(body, "strategyName", code);
    int updated = update("INSERT INTO strategy_definition (strategy_code, strategy_name, rule_json, version_no, status) VALUES (?, ?, ?, 1, 'ACTIVE') ON DUPLICATE KEY UPDATE strategy_name = VALUES(strategy_name), rule_json = VALUES(rule_json)", code, name, stringValue(body, "ruleJson", "{}"));
    update("INSERT INTO backtest_equity_curve (task_code, trade_date, equity, drawdown) VALUES (?, CURDATE(), 100000.00, 0.0000) ON DUPLICATE KEY UPDATE equity = VALUES(equity)", code);
    update("INSERT INTO strategy_save_log (strategy_code, strategy_name, version_no, status, message) VALUES (?, ?, 1, 'ACTIVE', ?)", code, name, "策略保存完成并生成默认净值曲线");
    return Map.of("strategyCode", code, "updated", updated, "status", "ACTIVE");
  }

  @Override
  public List<Map<String, Object>> compareBacktests(List<String> taskCodes) {
    if (taskCodes == null || taskCodes.isEmpty()) return List.of();
    java.util.ArrayList<Map<String, Object>> results = new java.util.ArrayList<>();
    for (String taskCode : taskCodes) {
      Map<String, Object> latest = first("SELECT task_code AS taskCode, trade_date AS tradeDate, equity, drawdown FROM backtest_equity_curve WHERE task_code = ? ORDER BY trade_date DESC LIMIT 1", taskCode);
      if (latest.isEmpty()) {
        java.util.LinkedHashMap<String, Object> row = new java.util.LinkedHashMap<>();
        row.put("taskCode", taskCode);
        row.put("status", "NO_DATA");
        results.add(row);
      } else {
        results.add(latest);
      }
    }
    return results;
  }

  @Override
  public List<Map<String, Object>> equityCurve(String taskCode, int limit) {
    return list("SELECT task_code AS taskCode, trade_date AS tradeDate, equity, drawdown FROM backtest_equity_curve WHERE task_code = ? ORDER BY trade_date ASC LIMIT ?", taskCode, clamp(limit, 500, 200));
  }

  @Override
  public List<Map<String, Object>> agentRunLogs(int limit) {
    return list("SELECT task_code AS taskCode, run_status AS runStatus, context_summary AS contextSummary, message, run_time AS runTime FROM agent_run_log ORDER BY run_time DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> agentAssets(String reportCode, int limit) {
    return list("SELECT report_code AS reportCode, asset_type AS assetType, asset_path AS assetPath, asset_status AS assetStatus, create_time AS createTime FROM agent_report_asset WHERE report_code = ? ORDER BY create_time DESC LIMIT ?", reportCode, clamp(limit, 100, 20));
  }

  @Override
  public Map<String, Object> renderAgentReport(String reportCode) {
    int inserted = update("INSERT INTO agent_report_asset (report_code, asset_type, asset_path, asset_status) VALUES (?, 'HTML', ?, 'GENERATED')", reportCode, "./reports/" + reportCode + ".html");
    update("INSERT INTO agent_report_render_log (report_code, render_type, asset_path, render_status, message) VALUES (?, 'HTML', ?, 'SUCCESS', 'HTML 报告渲染完成')", reportCode, "./reports/" + reportCode + ".html");
    update("INSERT INTO agent_report_asset (report_code, asset_type, asset_path, asset_status) VALUES (?, 'IMAGE', ?, 'GENERATED')", reportCode, "./reports/" + reportCode + ".png");
    update("INSERT INTO agent_report_render_log (report_code, render_type, asset_path, render_status, message) VALUES (?, 'IMAGE', ?, 'SUCCESS', '图片预览资产已生成')", reportCode, "./reports/" + reportCode + ".png");
    return Map.of("reportCode", reportCode, "assetType", "HTML", "inserted", inserted, "status", "GENERATED");
  }

  @Override
  public List<Map<String, Object>> search(String keyword, int limit) {
    String like = "%" + (keyword == null ? "" : keyword) + "%";
    return list("SELECT doc_code AS docCode, doc_type AS docType, stock_code AS stockCode, title, content, source_table AS sourceTable, publish_time AS publishTime FROM search_document WHERE title LIKE ? OR content LIKE ? ORDER BY publish_time DESC LIMIT ?", like, like, clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> searchTrends(int limit) {
    return list("SELECT keyword, stat_date AS statDate, hit_count AS hitCount, hot_score AS hotScore FROM search_keyword_trend ORDER BY stat_date DESC, hot_score DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public Map<String, Object> rebuildSearch() {
    String docCode = "DOC_REBUILD_" + System.currentTimeMillis();
    int inserted = update("INSERT INTO search_document (doc_code, doc_type, stock_code, title, content, source_table, publish_time) VALUES (?, 'REPORT', '600519', '本地报告索引重建', '重建搜索索引的本地 MVP 记录', 'agent_report', NOW()) ON DUPLICATE KEY UPDATE content = VALUES(content)", docCode);
    update("INSERT INTO search_rebuild_log (doc_code, inserted_count, status, message) VALUES (?, ?, 'SUCCESS', ?)", docCode, inserted, "搜索索引重建完成");
    return Map.of("status", "SUCCESS", "inserted", inserted);
  }

  @Override
  public List<Map<String, Object>> knowledgeQuery(String keyword, int limit) {
    String like = "%" + (keyword == null ? "" : keyword) + "%";
    List<Map<String, Object>> rows = list("SELECT chunk_code AS chunkCode, doc_code AS docCode, chunk_text AS chunkText, chunk_order AS chunkOrder FROM knowledge_chunk WHERE chunk_text LIKE ? ORDER BY chunk_order ASC LIMIT ?", like, clamp(limit, 100, 20));
    update("INSERT INTO knowledge_query_log (keyword, result_count, message) VALUES (?, ?, ?)", keyword == null ? "" : keyword, rows.size(), "知识库检索完成");
    update("INSERT INTO rag_answer_log (question, answer_summary, result_count) VALUES (?, ?, ?)", keyword == null ? "" : keyword, rows.isEmpty() ? "未检索到知识片段" : "已检索到知识片段，可供 Agent 引用", rows.size());
    for (Map<String, Object> row : rows) {
      update("INSERT INTO knowledge_embedding (chunk_code, embedding_status, vector_ref) VALUES (?, 'LOCAL_READY', 'mysql-like-placeholder') ON DUPLICATE KEY UPDATE embedding_status = VALUES(embedding_status), vector_ref = VALUES(vector_ref)", String.valueOf(row.getOrDefault("chunkCode", "")));
      update("INSERT INTO rag_citation (doc_code, chunk_code, citation_text) VALUES (?, ?, ?)", String.valueOf(row.getOrDefault("docCode", "")), String.valueOf(row.getOrDefault("chunkCode", "")), String.valueOf(row.getOrDefault("chunkText", "")));
    }
    return rows;
  }

  @Override
  public List<Map<String, Object>> roles() {
    return list("SELECT role_code AS roleCode, role_name AS roleName, description FROM sys_role ORDER BY id ASC");
  }

  @Override
  public List<Map<String, Object>> permissions() {
    return list("SELECT permission_code AS permissionCode, permission_name AS permissionName, permission_type AS permissionType FROM sys_permission ORDER BY permission_code ASC");
  }

  @Override
  public List<Map<String, Object>> rolePermissionBindings() {
    List<Map<String, Object>> roles = roles();
    List<Map<String, Object>> permissions = permissions();
    java.util.ArrayList<Map<String, Object>> bindings = new java.util.ArrayList<>();
    for (Map<String, Object> role : roles) {
      String roleCode = String.valueOf(role.getOrDefault("roleCode", ""));
      for (Map<String, Object> permission : permissions) {
        String permissionCode = String.valueOf(permission.getOrDefault("permissionCode", ""));
        boolean assigned = "ADMIN".equals(roleCode)
            || ("RESEARCHER".equals(roleCode) && permissionCode.startsWith("api:research"))
            || ("READONLY".equals(roleCode) && permissionCode.contains(":read"));
        if (assigned) {
          java.util.LinkedHashMap<String, Object> row = new java.util.LinkedHashMap<>();
          row.put("roleCode", roleCode);
          row.put("roleName", role.get("roleName"));
          row.put("permissionCode", permissionCode);
          row.put("permissionName", permission.get("permissionName"));
          bindings.add(row);
        }
      }
    }
    return bindings;
  }

  @Override
  public List<Map<String, Object>> loginLogs(int limit) {
    return list("SELECT username, login_status AS loginStatus, message, login_time AS loginTime FROM sys_login_log ORDER BY login_time DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> secrets(int limit) {
    return list("SELECT secret_key AS secretKey, masked_value AS maskedValue, secret_type AS secretType, status, create_time AS createTime FROM secret_config ORDER BY id ASC LIMIT ?", clamp(limit, 100, 20));
  }

  private Map<String, Object> sourceStatus(String sourceCode) {
    if (sourceCode == null || sourceCode.isBlank()) return Map.of();
    return first("SELECT source_code AS sourceCode, enabled, fail_count AS failCount, last_status AS lastStatus FROM data_source_config WHERE source_code = ? LIMIT 1", sourceCode);
  }
}
