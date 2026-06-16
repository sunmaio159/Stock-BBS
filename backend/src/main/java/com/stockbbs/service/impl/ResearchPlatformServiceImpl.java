package com.stockbbs.service.impl;

import com.stockbbs.service.ResearchPlatformService;
import com.stockbbs.util.JdbcSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ResearchPlatformServiceImpl extends JdbcSupport implements ResearchPlatformService {
  private static final Logger log = LoggerFactory.getLogger(ResearchPlatformServiceImpl.class);
  private final RestTemplate restTemplate;

  /** 企业微信 Webhook URL（空则不推送） */
  @Value("${alert.webhook.wechat:}")
  private String wechatWebhook;

  /** 钉钉 Webhook URL（空则不推送） */
  @Value("${alert.webhook.dingtalk:}")
  private String dingtalkWebhook;

  /** 钉钉签名密钥（可选） */
  @Value("${alert.webhook.dingtalk.secret:}")
  private String dingtalkSecret;

  /** Agent 推送重试次数 */
  @Value("${agent.push.retry:3}")
  private int pushRetry;

  /** Agent 推送超时毫秒 */
  @Value("${agent.push.timeout-ms:10000}")
  private int pushTimeoutMs;

  public ResearchPlatformServiceImpl(JdbcTemplate jdbcTemplate, RestTemplate restTemplate) {
    super(jdbcTemplate, log);
    this.restTemplate = restTemplate;
  }

  @Override
  public Map<String, Object> overview(String code) {
    Map<String, Object> overview = new LinkedHashMap<>();
    overview.put("finance", financeSummary(code));
    overview.put("capital", capitalFlow(code));
    overview.put("events", eventsTimeline(code, 5));
    overview.put("topics", opinionTopics(code));
    overview.put("backtests", backtestTasks(5));
    overview.put("reports", agentReports(code, 5));
    overview.put("users", users(5));
    return overview;
  }

  @Override
  public Map<String, Object> financeSummary(String code) {
    Map<String, Object> warehouse = first("""
        SELECT i.stock_code AS stockCode, COALESCE(s.stock_name, i.stock_code) AS stockName, i.report_date AS reportDate,
               inc.revenue, inc.net_profit AS netProfit, c.roe, c.gross_margin AS grossMargin,
               v.pe, v.pb, v.dividend_yield AS dividendYield,
               CONCAT('仓库增强：ROE ', COALESCE(c.roe, 0), '，经营现金流 ', COALESCE(cf.operating_cash_flow, 0)) AS summary
        FROM finance_core_indicator c
        LEFT JOIN finance_income_statement inc ON inc.stock_code = c.stock_code AND inc.report_date = c.report_date
        LEFT JOIN finance_cash_flow cf ON cf.stock_code = c.stock_code AND cf.report_date = c.report_date
        LEFT JOIN finance_valuation_daily v ON v.stock_code = c.stock_code
        LEFT JOIN stock_master s ON s.stock_code = c.stock_code
        LEFT JOIN finance_core_indicator i ON i.stock_code = c.stock_code AND i.report_date = c.report_date
        WHERE c.stock_code = ?
        ORDER BY c.report_date DESC, v.trade_date DESC
        LIMIT 1
        """, code);
    if (!warehouse.isEmpty()) return warehouse;
    return first("""
        SELECT stock_code AS stockCode, stock_name AS stockName, report_date AS reportDate,
               revenue, net_profit AS netProfit, roe, gross_margin AS grossMargin,
               pe, pb, dividend_yield AS dividendYield, summary
        FROM finance_indicator_daily
        WHERE stock_code = ?
        ORDER BY report_date DESC
        LIMIT 1
        """, code);
  }

  @Override
  public List<Map<String, Object>> financeReports(String code, int limit) {
    return list("""
        SELECT stock_code AS stockCode, stock_name AS stockName, report_date AS reportDate,
               revenue, net_profit AS netProfit, roe, gross_margin AS grossMargin, pe, pb, dividend_yield AS dividendYield, summary
        FROM finance_indicator_daily
        WHERE stock_code = ?
        ORDER BY report_date DESC
        LIMIT ?
        """, code, clamp(limit, 50, 10));
  }

  @Override
  public Map<String, Object> financeValuation(String code) {
    Map<String, Object> row = financeSummary(code);
    if (row.isEmpty()) return row;
    return Map.of(
        "stockCode", row.get("stockCode"),
        "stockName", row.get("stockName"),
        "pe", row.get("pe"),
        "pb", row.get("pb"),
        "dividendYield", row.get("dividendYield"),
        "roe", row.get("roe"),
        "valuationView", valuationView(row)
    );
  }

  @Override
  public Map<String, Object> capitalFlow(String code) {
    Map<String, Object> warehouse = first("""
        SELECT c.stock_code AS stockCode, c.stock_name AS stockName, c.trade_date AS tradeDate,
               c.main_net_inflow AS mainNetInflow, c.super_large_net_inflow AS superLargeNetInflow,
               n.hold_amount AS northboundHolding, m.margin_balance AS marginBalance,
               c.flow_score AS flowScore,
               CONCAT('资金仓库增强：主力净流入 ', COALESCE(c.main_net_inflow, 0), '，北向变化 ', COALESCE(n.change_amount, 0), '，融资余额 ', COALESCE(m.margin_balance, 0)) AS summary
        FROM capital_flow_daily c
        LEFT JOIN northbound_hold_daily n ON n.stock_code = c.stock_code AND n.trade_date = c.trade_date
        LEFT JOIN margin_trading_daily m ON m.stock_code = c.stock_code AND m.trade_date = c.trade_date
        WHERE c.stock_code = ?
        ORDER BY c.trade_date DESC
        LIMIT 1
        """, code);
    if (!warehouse.isEmpty()) return warehouse;
    return first("""
        SELECT stock_code AS stockCode, stock_name AS stockName, trade_date AS tradeDate,
               main_net_inflow AS mainNetInflow, super_large_net_inflow AS superLargeNetInflow,
               northbound_holding AS northboundHolding, margin_balance AS marginBalance,
               flow_score AS flowScore, summary
        FROM capital_flow_daily
        WHERE stock_code = ?
        ORDER BY trade_date DESC
        LIMIT 1
        """, code);
  }

  @Override
  public List<Map<String, Object>> northboundRank(int limit) {
    return list("""
        SELECT stock_code AS stockCode, stock_name AS stockName, trade_date AS tradeDate,
               northbound_holding AS northboundHolding, main_net_inflow AS mainNetInflow, flow_score AS flowScore
        FROM capital_flow_daily
        ORDER BY northbound_holding DESC, flow_score DESC
        LIMIT ?
        """, clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> eventsTimeline(String code, int limit) {
    return list("""
        SELECT event_code AS eventCode, stock_code AS stockCode, stock_name AS stockName,
               event_type AS eventType, event_title AS eventTitle, event_summary AS eventSummary,
               impact_score AS impactScore, source_name AS sourceName, event_time AS eventTime
        FROM stock_event_timeline
        WHERE (? IS NULL OR ? = '' OR stock_code = ?)
        ORDER BY event_time DESC
        LIMIT ?
        """, code, code, code, clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> newsSearch(String keyword, int limit) {
    String normalizedKeyword = keyword == null ? "" : keyword;
    String like = "%" + normalizedKeyword + "%";
    List<Map<String, Object>> results = list("""
        SELECT event_code AS eventCode, stock_code AS stockCode, stock_name AS stockName,
               event_type AS eventType, event_title AS eventTitle, event_summary AS eventSummary,
               impact_score AS impactScore, source_name AS sourceName, event_time AS eventTime
        FROM stock_event_timeline
        WHERE event_title LIKE ? OR event_summary LIKE ? OR stock_name LIKE ?
        ORDER BY event_time DESC
        LIMIT ?
        """, like, like, like, clamp(limit, 100, 20));
    update("INSERT INTO event_search_log (keyword, result_count, message) VALUES (?, ?, ?)", normalizedKeyword, results.size(), "本地事件搜索已记录");
    return results;
  }

  @Override
  public List<Map<String, Object>> opinionTopics(String code) {
    return list("""
        SELECT stock_code AS stockCode, topic_name AS topicName, sentiment_label AS sentimentLabel,
               confidence, hot_score AS hotScore, bull_reason AS bullReason, bear_reason AS bearReason,
               sample_count AS sampleCount, analysis_time AS analysisTime
        FROM opinion_topic
        WHERE stock_code = ?
        ORDER BY hot_score DESC, analysis_time DESC
        LIMIT 20
        """, code);
  }

  @Override
  public Map<String, Object> bullBear(String code) {
    List<Map<String, Object>> topics = opinionTopics(code);
    long positive = topics.stream().filter(item -> "POSITIVE".equals(item.get("sentimentLabel"))).count();
    long negative = topics.stream().filter(item -> "NEGATIVE".equals(item.get("sentimentLabel"))).count();
    return Map.of(
        "stockCode", code,
        "positiveTopics", positive,
        "negativeTopics", negative,
        "topics", topics,
        "summary", positive >= negative ? "舆情主题整体偏正向或中性" : "舆情主题存在偏负面分歧"
    );
  }

  @Override
  public Map<String, Object> rerunSentiment(String code) {
    // Delete old sentiment records for this stock
    update("DELETE FROM sentiment WHERE stock_code = ?", code);
    // Re-analyze all posts
    List<Map<String, Object>> posts = list("""
        SELECT id, title, content FROM guba_post WHERE stock_code = ? AND (title IS NOT NULL OR content IS NOT NULL)
        """, code);
    int analyzed = 0;
    for (Map<String, Object> post : posts) {
      Number postId = (Number) post.get("id");
      String text = String.valueOf(post.getOrDefault("title", "")) + " " + String.valueOf(post.getOrDefault("content", ""));
      if (text.isBlank() || text.equals("null null")) continue;
      // Use LocalSentimentService for re-analysis
      int score = analyzeSentiment(text);
      int affected = update("""
          INSERT INTO sentiment (stock_code, post_id, source, label, score)
          VALUES (?, ?, 'CONTENT', ?, ?)
          """, code, postId.longValue(), score > 0 ? "POSITIVE" : score < 0 ? "NEGATIVE" : "NEUTRAL", score);
      if (affected > 0) analyzed++;
    }
    // Also write opinion_topic placeholder
    update("""
        INSERT INTO opinion_topic (stock_code, topic_name, sentiment_label, confidence, hot_score, bull_reason, bear_reason, sample_count)
        VALUES (?, '本地规则复盘', 'NEUTRAL', 0.6000, 50.0000, '保留规则引擎兜底分析', '复杂语义需后续模型增强', ?)
        ON DUPLICATE KEY UPDATE analysis_time = CURRENT_TIMESTAMP, sample_count = VALUES(sample_count)
        """, code, analyzed);
    return Map.of("stockCode", code, "updated", analyzed, "status", "SUCCESS");
  }

  /**
   * 简单关键字情感评分（与 LocalSentimentService 逻辑一致）
   * 注意：Chinese characters are not affected by toLowerCase(), so we search directly
   * on the original text for Chinese keywords while also handling English text.
   */
  private int analyzeSentiment(String text) {
    if (text == null || text.isBlank()) return 0;
    // 通用正面词
    String[] positiveWords = {"涨", "涨停", "大涨", "利好", "突破", "拉升", "放量", "主升", "吃肉", "起飞", "牛", "赚", "红", "加仓"};
    // 通用负面词
    String[] negativeWords = {"跌", "跌停", "大跌", "利空", "破位", "砸盘", "出货", "崩", "跳水", "套", "亏", "绿", "割肉", "止损"};
    int score = 0;
    // Only use toLowerCase for ASCII letters; Chinese chars are searched directly
    String lower = text.toLowerCase(java.util.Locale.ENGLISH);
    for (String w : positiveWords) {
      if (text.contains(w) || lower.contains(w)) score++;
    }
    for (String w : negativeWords) {
      if (text.contains(w) || lower.contains(w)) score--;
    }
    return score;
  }

  @Override
  public List<Map<String, Object>> backtestTasks(int limit) {
    return list("""
        SELECT id, task_code AS taskCode, strategy_code AS strategyCode, strategy_name AS strategyName,
               start_date AS startDate, end_date AS endDate, initial_cash AS initialCash, status,
               total_return AS totalReturn, max_drawdown AS maxDrawdown, win_rate AS winRate, summary, create_time AS createTime
        FROM backtest_task
        ORDER BY create_time DESC
        LIMIT ?
        """, clamp(limit, 100, 20));
  }

  @Override
  public Map<String, Object> backtestMetrics(Long id) {
    return first("""
        SELECT id, task_code AS taskCode, strategy_code AS strategyCode, strategy_name AS strategyName,
               total_return AS totalReturn, max_drawdown AS maxDrawdown, win_rate AS winRate,
               initial_cash AS initialCash, status, summary
        FROM backtest_task
        WHERE id = ?
        LIMIT 1
        """, id);
  }

  @Override
  public List<Map<String, Object>> backtestTrades(Long id, int limit) {
    return list("""
        SELECT task_id AS taskId, stock_code AS stockCode, stock_name AS stockName, trade_date AS tradeDate,
               side, price, quantity, amount, profit
        FROM backtest_trade
        WHERE task_id = ?
        ORDER BY trade_date DESC, id DESC
        LIMIT ?
        """, id, clamp(limit, 200, 50));
  }

  @Override
  public Map<String, Object> runBacktest(Map<String, Object> request) {
    String strategyCode = stringValue(request, "strategyCode", "MA_CROSSOVER");
    String strategyName = stringValue(request, "strategyName", mapStrategyName(strategyCode));
    BigDecimal initialCash = decimalValue(request, "initialCash", BigDecimal.valueOf(100000));
    BigDecimal positionPct = decimalValue(request, "positionPct", BigDecimal.valueOf(0.95));
    if (positionPct.compareTo(BigDecimal.valueOf(0.1)) < 0) positionPct = BigDecimal.valueOf(0.1);
    if (positionPct.compareTo(BigDecimal.ONE) > 0) positionPct = BigDecimal.ONE;
    BigDecimal stopLossPct = decimalValue(request, "stopLoss", BigDecimal.valueOf(8));
    BigDecimal takeProfitPct = decimalValue(request, "takeProfit", BigDecimal.valueOf(20));
    int maxPositions = intValue(request, "maxPositions", 5);

    // Multi-stock support: accept stockCodes list or single stockCode
    List<String> stockCodes = extractStockCodes(request);

    String taskCode = "BT_" + strategyCode + "_" + System.currentTimeMillis();

    if (stockCodes.isEmpty()) {
      return Map.of("taskCode", taskCode, "inserted", 0, "status", "SKIPPED",
          "message", "未提供股票代码");
    }

    // Fetch all kline data for all stocks
    Map<String, List<Map<String, Object>>> allKlines = new LinkedHashMap<>();
    for (String code : stockCodes) {
      List<Map<String, Object>> klines = list("""
          SELECT fd.trade_date AS tradeDate, fd.close_price AS close,
                 fd.ma5, fd.ma10, fd.ma20, fd.change_pct AS changePct,
                 fd.volatility20 AS volatility20
          FROM factor_daily fd
          WHERE fd.stock_code = ?
          ORDER BY fd.trade_date ASC
          LIMIT 250
          """, code);
      if (klines.size() >= 25) {
        allKlines.put(code, klines);
      }
    }

    if (allKlines.isEmpty()) {
      return Map.of("taskCode", taskCode, "inserted", 0, "status", "SKIPPED",
          "message", "所有股票的K线数据均不足25条");
    }

    // Per-stock backtest
    List<Map<String, Object>> stockResults = new ArrayList<>();
    List<Map<String, Object>> allTradeRecords = new ArrayList<>();
    BigDecimal totalInitialCash = initialCash.multiply(BigDecimal.valueOf(allKlines.size()));
    BigDecimal totalFinalEquity = BigDecimal.ZERO;
    int totalTrades = 0;
    int totalWins = 0;
    BigDecimal totalFees = BigDecimal.ZERO;
    BigDecimal totalSlippage = BigDecimal.ZERO;
    List<BigDecimal> dailyReturns = new ArrayList<>();
    int maxConsecutiveWins = 0;
    int maxConsecutiveLosses = 0;
    long totalHoldingDays = 0;
    int completedRoundTrips = 0;

    for (Map.Entry<String, List<Map<String, Object>>> entry : allKlines.entrySet()) {
      String stockCode = entry.getKey();
      List<Map<String, Object>> klines = entry.getValue();
      BacktestResult result = runSingleStockBacktest(strategyCode, stockCode, klines,
          initialCash, positionPct, stopLossPct, takeProfitPct, maxPositions);
      stockResults.add(result.toMap());
      allTradeRecords.addAll(result.tradeRecords);
      totalFinalEquity = totalFinalEquity.add(result.finalEquity);
      totalTrades += result.trades;
      totalWins += result.wins;
      totalFees = totalFees.add(result.totalCommission);
      totalSlippage = totalSlippage.add(result.totalSlippage);
      dailyReturns.addAll(result.dailyReturns);
      if (result.maxConsecutiveWins > maxConsecutiveWins) maxConsecutiveWins = result.maxConsecutiveWins;
      if (result.maxConsecutiveLosses > maxConsecutiveLosses) maxConsecutiveLosses = result.maxConsecutiveLosses;
      totalHoldingDays += result.totalHoldingDays;
      completedRoundTrips += result.completedRoundTrips;
    }

    // Aggregate metrics
    BigDecimal totalReturn = totalInitialCash.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
        : totalFinalEquity.subtract(totalInitialCash).multiply(BigDecimal.valueOf(100))
            .divide(totalInitialCash, 2, RoundingMode.HALF_UP);
    BigDecimal winRate = totalTrades > 0
        ? BigDecimal.valueOf(totalWins).multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(totalTrades), 1, RoundingMode.HALF_UP)
        : BigDecimal.ZERO;
    // Use daily returns for max drawdown calculation
    BigDecimal maxDrawdown = calcMaxDrawdown(dailyReturns, totalInitialCash);
    BigDecimal sharpeRatio = calcSharpeRatio(dailyReturns);
    BigDecimal annualReturn = calcAnnualReturn(klinesMinDate(allKlines), klinesMaxDate(allKlines),
        totalInitialCash, totalFinalEquity);
    BigDecimal avgHoldingDays = completedRoundTrips > 0
        ? BigDecimal.valueOf(totalHoldingDays).divide(BigDecimal.valueOf(completedRoundTrips), 1, RoundingMode.HALF_UP)
        : BigDecimal.ZERO;

    // Persist
    LocalDate startDate = klinesMinDate(allKlines);
    LocalDate endDate = klinesMaxDate(allKlines);
    int inserted = update("""
        INSERT INTO backtest_task (task_code, strategy_code, strategy_name, start_date, end_date, initial_cash, status, total_return, max_drawdown, win_rate, summary)
        VALUES (?, ?, ?, ?, ?, ?, 'FINISHED', ?, ?, ?, ?)
        """, taskCode, strategyCode, strategyName, startDate, endDate,
        totalInitialCash, totalReturn, maxDrawdown, winRate,
        "多股票回测：" + stockCodes.size() + "只股票，" + strategyName + "，共" + totalTrades + "笔交易");

    for (Map<String, Object> trade : allTradeRecords) {
      update("INSERT INTO backtest_trade (task_id, stock_code, stock_name, trade_date, side, price, quantity, amount, profit) SELECT id, ?, ?, ?, ?, ?, ?, ?, ? FROM backtest_task WHERE task_code = ?",
          trade.get("stockCode"), trade.get("stockCode"), trade.get("date"), trade.get("side"),
          trade.get("price"), trade.get("qty"), trade.get("amount"),
          trade.getOrDefault("profit", null), taskCode);
    }

    update("INSERT INTO backtest_run_log (task_code, strategy_code, status, total_return, max_drawdown, win_rate, message) VALUES (?, ?, 'FINISHED', ?, ?, ?, ?)",
        taskCode, strategyCode, totalReturn, maxDrawdown, winRate,
        stockCodes.size() + "只股票回测完成，共" + totalTrades + "笔交易");

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("taskCode", taskCode);
    result.put("inserted", inserted);
    result.put("status", "FINISHED");
    result.put("strategyCode", strategyCode);
    result.put("strategyName", strategyName);
    result.put("stockCount", stockCodes.size());
    result.put("totalReturn", totalReturn + "%");
    result.put("annualReturn", annualReturn.setScale(2, RoundingMode.HALF_UP) + "%");
    result.put("maxDrawdown", maxDrawdown.setScale(2, RoundingMode.HALF_UP) + "%");
    result.put("winRate", winRate + "%");
    result.put("sharpeRatio", sharpeRatio.setScale(4, RoundingMode.HALF_UP));
    result.put("totalTrades", totalTrades);
    result.put("totalCommission", totalFees.setScale(2, RoundingMode.HALF_UP));
    result.put("totalSlippage", totalSlippage.setScale(2, RoundingMode.HALF_UP));
    result.put("maxConsecutiveWins", maxConsecutiveWins);
    result.put("maxConsecutiveLosses", maxConsecutiveLosses);
    result.put("avgHoldingDays", avgHoldingDays);
    result.put("stockBreakdown", stockResults);
    return result;
  }

  // ---- Backtest helper types and methods ----

  private static class BacktestResult {
    BigDecimal finalEquity = BigDecimal.ZERO;
    int trades = 0;
    int wins = 0;
    BigDecimal totalCommission = BigDecimal.ZERO;
    BigDecimal totalSlippage = BigDecimal.ZERO;
    List<BigDecimal> dailyReturns = new ArrayList<>();
    int maxConsecutiveWins = 0;
    int maxConsecutiveLosses = 0;
    long totalHoldingDays = 0;
    int completedRoundTrips = 0;
    List<Map<String, Object>> tradeRecords = new ArrayList<>();
    String stockCode;
    BigDecimal stockTotalReturn = BigDecimal.ZERO;

    Map<String, Object> toMap() {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("stockCode", stockCode);
      m.put("totalReturn", stockTotalReturn.setScale(2, RoundingMode.HALF_UP) + "%");
      m.put("trades", trades);
      m.put("wins", wins);
      m.put("winRate", trades > 0
          ? BigDecimal.valueOf(wins).multiply(BigDecimal.valueOf(100))
              .divide(BigDecimal.valueOf(trades), 1, RoundingMode.HALF_UP) + "%"
          : "0%");
      m.put("commission", totalCommission.setScale(2, RoundingMode.HALF_UP));
      m.put("slippage", totalSlippage.setScale(2, RoundingMode.HALF_UP));
      return m;
    }
  }

  private BacktestResult runSingleStockBacktest(String strategyCode, String stockCode,
      List<Map<String, Object>> klines, BigDecimal initialCash, BigDecimal positionPct,
      BigDecimal stopLossPct, BigDecimal takeProfitPct, int maxPositions) {
    BacktestResult result = new BacktestResult();
    result.stockCode = stockCode;

    BigDecimal cash = initialCash;
    int trades = 0;
    int wins = 0;
    BigDecimal totalCommission = BigDecimal.ZERO;
    BigDecimal totalSlippage = BigDecimal.ZERO;
    BigDecimal peak = initialCash;
    BigDecimal maxDrawdown = BigDecimal.ZERO;
    List<BigDecimal> equityCurve = new ArrayList<>();
    int consecutiveWins = 0;
    int consecutiveLosses = 0;
    int maxConsecutiveWins = 0;
    int maxConsecutiveLosses = 0;
    long totalHoldingDays = 0;
    int completedRoundTrips = 0;

    // Position tracking for multi-position support
    List<Position> positions = new ArrayList<>();

    // Pre-calculate MACD if needed
    List<BigDecimal> macdDifs = null;
    List<BigDecimal> macdDeas = null;
    List<BigDecimal> macdBars = null;
    if ("MACD_STRATEGY".equals(strategyCode)) {
      List<BigDecimal> closes = new ArrayList<>();
      for (Map<String, Object> k : klines) closes.add(decimal(k.get("close")));
      macdDifs = new ArrayList<>();
      macdDeas = new ArrayList<>();
      macdBars = new ArrayList<>();
      calcMacd(closes, macdDifs, macdDeas, macdBars);
    }

    // Pre-calculate RSI if needed
    List<BigDecimal> rsi14 = null;
    if ("RSI_OVERSOLD".equals(strategyCode)) {
      rsi14 = calcRsi(klines, 14);
    }

    // Pre-calculate Bollinger Bands if needed
    List<BigDecimal> bollMid = null;
    List<BigDecimal> bollUpper = null;
    List<BigDecimal> bollLower = null;
    if ("BOLL_BAND".equals(strategyCode)) {
      bollMid = new ArrayList<>();
      bollUpper = new ArrayList<>();
      bollLower = new ArrayList<>();
      calcBollinger(klines, 20, 2, bollMid, bollUpper, bollLower);
    }

    int startIdx = 19; // need at least 20 bars for all indicators
    for (int i = startIdx; i < klines.size(); i++) {
      Map<String, Object> k = klines.get(i);
      BigDecimal close = decimal(k.get("close"));
      BigDecimal ma5 = decimal(k.get("ma5"));
      BigDecimal ma20 = decimal(k.get("ma20"));

      // ---- Process existing positions: stop loss / take profit ----
      for (int p = positions.size() - 1; p >= 0; p--) {
        Position pos = positions.get(p);
        boolean shouldSell = false;
        String sellReason = "";

        // Stop loss / take profit
        BigDecimal pnlPct = close.subtract(pos.buyPrice)
            .multiply(BigDecimal.valueOf(100))
            .divide(pos.buyPrice, 4, RoundingMode.HALF_UP);
        if (pnlPct.compareTo(BigDecimal.ZERO.subtract(stopLossPct)) <= 0) {
          shouldSell = true;
          sellReason = "STOP_LOSS";
        } else if (pnlPct.compareTo(takeProfitPct) >= 0) {
          shouldSell = true;
          sellReason = "TAKE_PROFIT";
        }

        // Strategy-specific sell signals
        if ("MA_CROSSOVER".equals(strategyCode) && i > 0) {
          BigDecimal prevMa5 = decimal(klines.get(i - 1).get("ma5"));
          BigDecimal prevMa20 = decimal(klines.get(i - 1).get("ma20"));
          if (prevMa5.compareTo(prevMa20) >= 0 && ma5.compareTo(ma20) < 0) {
            shouldSell = true;
            sellReason = "DEATH_CROSS";
          }
        }
        if ("MACD_STRATEGY".equals(strategyCode) && i > 0 && macdDifs != null && macdDeas != null) {
          if (i < macdDifs.size() && i < macdDeas.size() && i > 0) {
            if (macdDifs.get(i - 1).compareTo(macdDeas.get(i - 1)) >= 0
                && macdDifs.get(i).compareTo(macdDeas.get(i)) < 0) {
              shouldSell = true;
              sellReason = "MACD_DEATH_CROSS";
            }
          }
        }
        if ("RSI_OVERSOLD".equals(strategyCode) && rsi14 != null && i < rsi14.size()) {
          if (rsi14.get(i).compareTo(BigDecimal.valueOf(70)) > 0) {
            shouldSell = true;
            sellReason = "RSI_OVERBOUGHT";
          }
        }
        if ("BOLL_BAND".equals(strategyCode) && bollUpper != null && i < bollUpper.size()) {
          if (close.compareTo(bollUpper.get(i)) >= 0) {
            shouldSell = true;
            sellReason = "BOLL_UPPER";
          }
        }

        if (shouldSell) {
          BigDecimal slippagePrice = close.multiply(new BigDecimal("0.999"));
          BigDecimal amount = slippagePrice.multiply(pos.qty);
          BigDecimal commission = amount.multiply(new BigDecimal("0.0003")).setScale(2, RoundingMode.HALF_UP);
          BigDecimal slippage = close.subtract(slippagePrice).multiply(pos.qty).abs();
          cash = cash.add(amount).subtract(commission);
          totalCommission = totalCommission.add(commission);
          totalSlippage = totalSlippage.add(slippage);

          boolean isWin = slippagePrice.compareTo(pos.buyPrice) > 0;
          if (isWin) {
            wins++;
            consecutiveWins++;
            consecutiveLosses = 0;
          } else {
            consecutiveLosses++;
            consecutiveWins = 0;
          }
          if (consecutiveWins > maxConsecutiveWins) maxConsecutiveWins = consecutiveWins;
          if (consecutiveLosses > maxConsecutiveLosses) maxConsecutiveLosses = consecutiveLosses;

          totalHoldingDays += ChronoUnit.DAYS.between(pos.buyDate, toLocalDate(k.get("tradeDate")));
          completedRoundTrips++;

          Map<String, Object> trade = new LinkedHashMap<>();
          trade.put("stockCode", stockCode);
          trade.put("date", k.get("tradeDate"));
          trade.put("side", "SELL");
          trade.put("price", slippagePrice);
          trade.put("qty", pos.qty);
          trade.put("amount", amount);
          trade.put("profit", amount.subtract(pos.buyPrice.multiply(pos.qty)).subtract(commission).subtract(slippage));
          trade.put("reason", sellReason);
          result.tradeRecords.add(trade);
          trades++;
          positions.remove(p);
        }
      }

      // ---- Check buy signals ----
      boolean buySignal = false;
      if ("MA_CROSSOVER".equals(strategyCode) && i > 0
          && ma5.compareTo(BigDecimal.ZERO) > 0 && ma20.compareTo(BigDecimal.ZERO) > 0) {
        BigDecimal prevMa5 = decimal(klines.get(i - 1).get("ma5"));
        BigDecimal prevMa20 = decimal(klines.get(i - 1).get("ma20"));
        if (prevMa5.compareTo(prevMa20) <= 0 && ma5.compareTo(ma20) > 0) {
          buySignal = true;
        }
      }
      if ("MACD_STRATEGY".equals(strategyCode) && i > 0 && macdDifs != null && macdDeas != null) {
        if (i < macdDifs.size() && i < macdDeas.size()) {
          if (macdDifs.get(i - 1).compareTo(macdDeas.get(i - 1)) <= 0
              && macdDifs.get(i).compareTo(macdDeas.get(i)) > 0) {
            buySignal = true;
          }
        }
      }
      if ("RSI_OVERSOLD".equals(strategyCode) && rsi14 != null && i < rsi14.size()) {
        if (rsi14.get(i).compareTo(BigDecimal.valueOf(30)) < 0) {
          buySignal = true;
        }
      }
      if ("BOLL_BAND".equals(strategyCode) && bollLower != null && i < bollLower.size()) {
        if (close.compareTo(bollLower.get(i)) <= 0) {
          buySignal = true;
        }
      }

      if (buySignal && positions.size() < maxPositions) {
        BigDecimal availableCash = cash.multiply(positionPct);
        BigDecimal slippagePrice = close.multiply(new BigDecimal("1.001"));
        BigDecimal qty = availableCash.divide(slippagePrice, 0, RoundingMode.DOWN);
        if (qty.compareTo(BigDecimal.valueOf(100)) < 0) qty = BigDecimal.valueOf(100);
        BigDecimal amount = slippagePrice.multiply(qty);
        BigDecimal commission = amount.multiply(new BigDecimal("0.0003")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal slippage = slippagePrice.subtract(close).multiply(qty);
        if (amount.add(commission).compareTo(cash) > 0) continue;

        cash = cash.subtract(amount).subtract(commission);
        totalCommission = totalCommission.add(commission);
        totalSlippage = totalSlippage.add(slippage);

        Position pos = new Position();
        pos.qty = qty;
        pos.buyPrice = slippagePrice;
        pos.buyDate = toLocalDate(k.get("tradeDate"));
        positions.add(pos);

        Map<String, Object> trade = new LinkedHashMap<>();
        trade.put("stockCode", stockCode);
        trade.put("date", k.get("tradeDate"));
        trade.put("side", "BUY");
        trade.put("price", slippagePrice);
        trade.put("qty", qty);
        trade.put("amount", amount);
        result.tradeRecords.add(trade);
        trades++;
      }

      // Calculate daily equity
      BigDecimal equity = cash;
      for (Position pos : positions) {
        equity = equity.add(close.multiply(pos.qty));
      }
      equityCurve.add(equity);
      if (equity.compareTo(peak) > 0) peak = equity;
      BigDecimal dd = peak.subtract(equity).multiply(BigDecimal.valueOf(100))
          .divide(peak, 2, RoundingMode.HALF_UP);
      if (dd.compareTo(maxDrawdown) > 0) maxDrawdown = dd;
    }

    // Close remaining positions at last close
    if (!positions.isEmpty() && !klines.isEmpty()) {
      Map<String, Object> lastK = klines.get(klines.size() - 1);
      BigDecimal close = decimal(lastK.get("close"));
      for (Position pos : positions) {
        BigDecimal slippagePrice = close.multiply(new BigDecimal("0.999"));
        BigDecimal amount = slippagePrice.multiply(pos.qty);
        BigDecimal commission = amount.multiply(new BigDecimal("0.0003")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal slippage = close.subtract(slippagePrice).multiply(pos.qty).abs();
        cash = cash.add(amount).subtract(commission);
        totalCommission = totalCommission.add(commission);
        totalSlippage = totalSlippage.add(slippage);
        if (slippagePrice.compareTo(pos.buyPrice) > 0) wins++;
        totalHoldingDays += ChronoUnit.DAYS.between(pos.buyDate, toLocalDate(lastK.get("tradeDate")));
        completedRoundTrips++;
        trades++;
      }
    }

    // Calculate daily returns for this stock
    List<BigDecimal> dailyReturns = new ArrayList<>();
    for (int i = 1; i < equityCurve.size(); i++) {
      BigDecimal prev = equityCurve.get(i - 1);
      if (prev.compareTo(BigDecimal.ZERO) > 0) {
        dailyReturns.add(equityCurve.get(i).subtract(prev).divide(prev, 8, RoundingMode.HALF_UP));
      }
    }

    result.finalEquity = cash;
    result.trades = trades;
    result.wins = wins;
    result.totalCommission = totalCommission;
    result.totalSlippage = totalSlippage;
    result.dailyReturns = dailyReturns;
    result.maxConsecutiveWins = maxConsecutiveWins;
    result.maxConsecutiveLosses = maxConsecutiveLosses;
    result.totalHoldingDays = totalHoldingDays;
    result.completedRoundTrips = completedRoundTrips;
    result.stockTotalReturn = initialCash.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
        : cash.subtract(initialCash).multiply(BigDecimal.valueOf(100))
            .divide(initialCash, 2, RoundingMode.HALF_UP);
    return result;
  }

  private static class Position {
    BigDecimal qty;
    BigDecimal buyPrice;
    LocalDate buyDate;
  }

  private String mapStrategyName(String code) {
    return switch (code) {
      case "MACD_STRATEGY" -> "MACD DIF/DEA 交叉策略";
      case "RSI_OVERSOLD" -> "RSI14 超买超卖策略";
      case "BOLL_BAND" -> "布林带突破策略";
      default -> "MA5×MA20 金叉死叉策略";
    };
  }

  @SuppressWarnings("unchecked")
  private List<String> extractStockCodes(Map<String, Object> request) {
    List<String> codes = new ArrayList<>();
    Object stockCodesObj = request.get("stockCodes");
    if (stockCodesObj instanceof List<?> list) {
      for (Object item : list) {
        String s = String.valueOf(item).trim();
        if (!s.isBlank()) codes.add(s);
      }
    }
    if (codes.isEmpty()) {
      String singleCode = stringValue(request, "stockCode", "");
      if (!singleCode.isBlank()) codes.add(singleCode);
    }
    if (codes.isEmpty()) {
      // Default fallback
      codes.add("600519");
    }
    return codes;
  }

  // ---- Technical Indicator Calculations ----

  private void calcMacd(List<BigDecimal> closes, List<BigDecimal> difs,
      List<BigDecimal> deas, List<BigDecimal> bars) {
    if (closes.size() < 26) return;
    BigDecimal ema12 = closes.get(0);
    BigDecimal ema26 = closes.get(0);
    BigDecimal a12 = BigDecimal.valueOf(2).divide(BigDecimal.valueOf(13), 8, RoundingMode.HALF_UP);
    BigDecimal a26 = BigDecimal.valueOf(2).divide(BigDecimal.valueOf(27), 8, RoundingMode.HALF_UP);
    BigDecimal aDea = BigDecimal.valueOf(2).divide(BigDecimal.valueOf(10), 8, RoundingMode.HALF_UP);
    BigDecimal dea = BigDecimal.ZERO;

    for (int i = 0; i < closes.size(); i++) {
      if (i == 0) {
        ema12 = closes.get(0);
        ema26 = closes.get(0);
      } else {
        ema12 = closes.get(i).multiply(a12).add(ema12.multiply(BigDecimal.ONE.subtract(a12)));
        ema26 = closes.get(i).multiply(a26).add(ema26.multiply(BigDecimal.ONE.subtract(a26)));
      }
      BigDecimal dif = ema12.subtract(ema26);
      difs.add(dif);
      if (i == 0) {
        dea = dif;
      } else {
        dea = dif.multiply(aDea).add(dea.multiply(BigDecimal.ONE.subtract(aDea)));
      }
      deas.add(dea);
      bars.add(dif.subtract(dea).multiply(BigDecimal.valueOf(2)));
    }
  }

  private List<BigDecimal> calcRsi(List<Map<String, Object>> klines, int period) {
    List<BigDecimal> rsi = new ArrayList<>();
    if (klines.size() < period + 1) return rsi;
    BigDecimal avgGain = BigDecimal.ZERO;
    BigDecimal avgLoss = BigDecimal.ZERO;

    for (int i = 0; i < klines.size(); i++) {
      if (i < period) {
        rsi.add(BigDecimal.ZERO);
        continue;
      }
      if (i == period) {
        BigDecimal sumGain = BigDecimal.ZERO;
        BigDecimal sumLoss = BigDecimal.ZERO;
        for (int j = i - period + 1; j <= i; j++) {
          BigDecimal chg = decimal(klines.get(j).get("close"))
              .subtract(decimal(klines.get(j - 1).get("close")));
          if (chg.compareTo(BigDecimal.ZERO) > 0) sumGain = sumGain.add(chg);
          else sumLoss = sumLoss.add(chg.abs());
        }
        avgGain = sumGain.divide(BigDecimal.valueOf(period), 8, RoundingMode.HALF_UP);
        avgLoss = sumLoss.divide(BigDecimal.valueOf(period), 8, RoundingMode.HALF_UP);
      } else {
        BigDecimal chg = decimal(klines.get(i).get("close"))
            .subtract(decimal(klines.get(i - 1).get("close")));
        BigDecimal gain = chg.compareTo(BigDecimal.ZERO) > 0 ? chg : BigDecimal.ZERO;
        BigDecimal loss = chg.compareTo(BigDecimal.ZERO) < 0 ? chg.abs() : BigDecimal.ZERO;
        avgGain = avgGain.multiply(BigDecimal.valueOf(period - 1)).add(gain)
            .divide(BigDecimal.valueOf(period), 8, RoundingMode.HALF_UP);
        avgLoss = avgLoss.multiply(BigDecimal.valueOf(period - 1)).add(loss)
            .divide(BigDecimal.valueOf(period), 8, RoundingMode.HALF_UP);
      }
      if (avgLoss.compareTo(BigDecimal.ZERO) == 0) {
        rsi.add(BigDecimal.valueOf(100));
      } else {
        BigDecimal rs = avgGain.divide(avgLoss, 8, RoundingMode.HALF_UP);
        rsi.add(BigDecimal.valueOf(100).subtract(
            BigDecimal.valueOf(100).divide(BigDecimal.ONE.add(rs), 4, RoundingMode.HALF_UP)));
      }
    }
    return rsi;
  }

  private void calcBollinger(List<Map<String, Object>> klines, int period, double multiplier,
      List<BigDecimal> mid, List<BigDecimal> upper, List<BigDecimal> lower) {
    for (int i = 0; i < klines.size(); i++) {
      if (i < period - 1) {
        mid.add(BigDecimal.ZERO);
        upper.add(BigDecimal.ZERO);
        lower.add(BigDecimal.ZERO);
        continue;
      }
      BigDecimal sum = BigDecimal.ZERO;
      for (int j = i - period + 1; j <= i; j++) {
        sum = sum.add(decimal(klines.get(j).get("close")));
      }
      BigDecimal ma = sum.divide(BigDecimal.valueOf(period), 8, RoundingMode.HALF_UP);
      BigDecimal varSum = BigDecimal.ZERO;
      for (int j = i - period + 1; j <= i; j++) {
        BigDecimal diff = decimal(klines.get(j).get("close")).subtract(ma);
        varSum = varSum.add(diff.multiply(diff));
      }
      BigDecimal std = BigDecimal.valueOf(Math.sqrt(
          varSum.divide(BigDecimal.valueOf(period), 8, RoundingMode.HALF_UP).doubleValue()));
      mid.add(ma);
      upper.add(ma.add(std.multiply(BigDecimal.valueOf(multiplier))));
      lower.add(ma.subtract(std.multiply(BigDecimal.valueOf(multiplier))));
    }
  }

  // ---- Performance Metric Calculations ----

  private BigDecimal calcMaxDrawdown(List<BigDecimal> dailyReturns, BigDecimal initialCash) {
    if (dailyReturns.isEmpty()) return BigDecimal.ZERO;
    BigDecimal peak = initialCash;
    BigDecimal equity = initialCash;
    BigDecimal maxDD = BigDecimal.ZERO;
    for (BigDecimal r : dailyReturns) {
      equity = equity.add(equity.multiply(r));
      if (equity.compareTo(peak) > 0) peak = equity;
      BigDecimal dd = peak.subtract(equity).multiply(BigDecimal.valueOf(100))
          .divide(peak, 2, RoundingMode.HALF_UP);
      if (dd.compareTo(maxDD) > 0) maxDD = dd;
    }
    return maxDD;
  }

  private BigDecimal calcSharpeRatio(List<BigDecimal> dailyReturns) {
    if (dailyReturns.size() < 2) return BigDecimal.ZERO;
    BigDecimal sum = BigDecimal.ZERO;
    for (BigDecimal r : dailyReturns) sum = sum.add(r);
    BigDecimal avgReturn = sum.divide(BigDecimal.valueOf(dailyReturns.size()), 8, RoundingMode.HALF_UP);
    BigDecimal riskFreeDaily = BigDecimal.valueOf(0.03).divide(BigDecimal.valueOf(252), 8, RoundingMode.HALF_UP);
    BigDecimal excess = avgReturn.subtract(riskFreeDaily);

    BigDecimal varSum = BigDecimal.ZERO;
    for (BigDecimal r : dailyReturns) {
      BigDecimal diff = r.subtract(avgReturn);
      varSum = varSum.add(diff.multiply(diff));
    }
    BigDecimal stdDev = BigDecimal.valueOf(Math.sqrt(
        varSum.divide(BigDecimal.valueOf(dailyReturns.size() - 1), 8, RoundingMode.HALF_UP).doubleValue()));
    if (stdDev.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO;
    return excess.divide(stdDev, 8, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(Math.sqrt(252)));
  }

  private BigDecimal calcAnnualReturn(LocalDate startDate, LocalDate endDate,
      BigDecimal initialCash, BigDecimal finalEquity) {
    if (startDate == null || endDate == null || startDate.equals(endDate)) return BigDecimal.ZERO;
    long days = ChronoUnit.DAYS.between(startDate, endDate);
    if (days <= 0) return BigDecimal.ZERO;
    if (initialCash.compareTo(BigDecimal.ZERO) <= 0) return BigDecimal.ZERO;
    double years = days / 365.25;
    double totalRet = finalEquity.divide(initialCash, 8, RoundingMode.HALF_UP).doubleValue();
    double cagr = Math.pow(totalRet, 1.0 / years) - 1;
    return BigDecimal.valueOf(cagr * 100);
  }

  private LocalDate klinesMinDate(Map<String, List<Map<String, Object>>> allKlines) {
    LocalDate min = null;
    for (List<Map<String, Object>> klines : allKlines.values()) {
      if (!klines.isEmpty()) {
        LocalDate d = toLocalDate(klines.get(0).get("tradeDate"));
        if (min == null || d.isBefore(min)) min = d;
      }
    }
    return min != null ? min : LocalDate.now().minusDays(250);
  }

  private LocalDate klinesMaxDate(Map<String, List<Map<String, Object>>> allKlines) {
    LocalDate max = null;
    for (List<Map<String, Object>> klines : allKlines.values()) {
      if (!klines.isEmpty()) {
        LocalDate d = toLocalDate(klines.get(klines.size() - 1).get("tradeDate"));
        if (max == null || d.isAfter(max)) max = d;
      }
    }
    return max != null ? max : LocalDate.now();
  }

  private LocalDate toLocalDate(Object value) {
    if (value instanceof LocalDate ld) return ld;
    if (value instanceof java.sql.Date sd) return sd.toLocalDate();
    if (value instanceof String s) {
      try { return LocalDate.parse(s); } catch (Exception e) { return LocalDate.now(); }
    }
    return LocalDate.now();
  }

  @Override
  public List<Map<String, Object>> agentTasks(int limit) {
    return list("""
        SELECT id, task_code AS taskCode, task_name AS taskName, task_type AS taskType,
               target_code AS targetCode, schedule_cron AS scheduleCron, enabled,
               last_run_time AS lastRunTime, status, create_time AS createTime
        FROM agent_task
        ORDER BY enabled DESC, id ASC
        LIMIT ?
        """, clamp(limit, 100, 20));
  }

  @Override
  public Map<String, Object> runAgentTask(String taskCode) {
    Map<String, Object> task = first("""
        SELECT task_code AS taskCode, task_type AS taskType, target_code AS targetCode, task_name AS taskName
        FROM agent_task
        WHERE task_code = ?
        LIMIT 1
        """, taskCode);
    if (task.isEmpty()) return Map.of("taskCode", taskCode, "status", "NOT_FOUND");
    String type = value(task.get("taskType"));
    String targetCode = value(task.get("targetCode"));
    Map<String, Object> result = "STOCK_DAILY".equals(type) ? generateStockReport(targetCode) : generateWatchlistReport();
    update("UPDATE agent_task SET last_run_time = CURRENT_TIMESTAMP, status = 'FINISHED' WHERE task_code = ?", taskCode);
    String reportCode = value(result.get("reportCode"));
    update("INSERT INTO agent_task_run_log (task_code, status, report_code, message) VALUES (?, ?, ?, ?)", taskCode, "FINISHED", reportCode, "Agent任务已完成");
    update("INSERT INTO agent_schedule (task_code, schedule_cron, enabled) SELECT task_code, schedule_cron, enabled FROM agent_task WHERE task_code = ? ON DUPLICATE KEY UPDATE schedule_cron = VALUES(schedule_cron), enabled = VALUES(enabled)", taskCode);
    return Map.of("taskCode", taskCode, "status", "FINISHED", "result", result);
  }

  @Override
  public List<Map<String, Object>> agentReports(String code, int limit) {
    return list("""
        SELECT report_code AS reportCode, report_type AS reportType, target_code AS targetCode,
               title, summary, content_md AS contentMd, source_refs AS sourceRefs, status, generate_time AS generateTime
        FROM agent_report
        WHERE (? IS NULL OR ? = '' OR target_code = ?)
        ORDER BY generate_time DESC
        LIMIT ?
        """, code, code, code, clamp(limit, 100, 20));
  }

  @Override
  public Map<String, Object> generateStockReport(String code) {
    String reportCode = "RPT_" + code + "_" + System.currentTimeMillis();
    Map<String, Object> finance = financeSummary(code);
    Map<String, Object> capital = capitalFlow(code);
    List<Map<String, Object>> events = eventsTimeline(code, 3);
    List<Map<String, Object>> topics = opinionTopics(code);
    int inserted = update("""
        INSERT INTO agent_report (report_code, report_type, target_code, title, summary, content_md, source_refs, status)
        VALUES (?, 'STOCK_DAILY', ?, ?, ?, ?, ?, 'GENERATED')
        """, reportCode, code, code + " 自动日报", reportSummary(finance, capital), reportContent(code, finance, capital, events, topics), "finance_indicator_daily,capital_flow_daily,stock_event_timeline,opinion_topic");
    update("INSERT INTO agent_context_snapshot (snapshot_code, task_code, target_code, context_json) VALUES (?, 'STOCK_DAILY', ?, JSON_OBJECT('finance', ?, 'capital', ?, 'eventCount', ?, 'topicCount', ?))", "CTX_" + reportCode, code, reportSummary(finance, capital), value(capital.get("summary")), events.size(), topics.size());
    update("INSERT INTO agent_llm_call_log (report_code, model_name, prompt_tokens, output_tokens, call_status, message) VALUES (?, 'local-template', 0, 0, 'SUCCESS', '本地模板生成日报，预留真实 LLM 调用日志')", reportCode);
    update("INSERT INTO agent_report_feedback (report_code, quality_score, feedback_text) VALUES (?, 80.0000, '本地模板报告已覆盖财务、资金、事件和舆情')", reportCode);
    return Map.of("reportCode", reportCode, "inserted", inserted, "status", "GENERATED");
  }

  @Override
  public Map<String, Object> generateWatchlistReport() {
    String reportCode = "RPT_WATCHLIST_" + System.currentTimeMillis();
    List<Map<String, Object>> reports = agentReports(null, 5);
    int inserted = update("""
        INSERT INTO agent_report (report_code, report_type, target_code, title, summary, content_md, source_refs, status)
        VALUES (?, 'WATCHLIST_REVIEW', NULL, '自选股本地复盘', ?, ?, ?, 'GENERATED')
        """, reportCode, "汇总自选股/近期报告/机会信号生成的本地复盘", watchlistContent(reports), "agent_report,opportunity_signal,watchlist_item");
    update("INSERT INTO agent_context_snapshot (snapshot_code, task_code, target_code, context_json) VALUES (?, 'WATCHLIST_REVIEW', NULL, JSON_OBJECT('reportCount', ?))", "CTX_" + reportCode, reports.size());
    update("INSERT INTO agent_llm_call_log (report_code, model_name, prompt_tokens, output_tokens, call_status, message) VALUES (?, 'local-template', 0, 0, 'SUCCESS', '本地模板生成自选复盘')", reportCode);
    return Map.of("reportCode", reportCode, "inserted", inserted, "status", "GENERATED");
  }

  @Override
  public Map<String, Object> pushWechat(String reportCode) {
    String targetReport = reportCode == null || reportCode.isBlank() ? latestReportCode() : reportCode;

    if (wechatWebhook != null && !wechatWebhook.isBlank()) {
      // Real HTTP push to WeChat Work
      Map<String, Object> report = getReportContent(targetReport);
      boolean success = sendWechatMarkdown(report);
      String status = success ? "SUCCESS" : "FAILED";
      update("""
          INSERT INTO agent_push_log (report_code, channel, target, push_status, message)
          VALUES (?, 'WECHAT', ?, ?, ?)
          """, targetReport, maskUrl(wechatWebhook), status,
          success ? "企业微信推送成功" : "企业微信推送失败");
      update("INSERT INTO agent_delivery_log (report_code, channel_code, delivery_status, retry_count, message) VALUES (?, 'WECHAT_WEBHOOK', ?, ?, ?)",
          targetReport, status, success ? 0 : pushRetry,
          success ? "企业微信 webhook 推送成功" : "企业微信推送失败，已重试" + pushRetry + "次");
      return Map.of("reportCode", targetReport, "channel", "WECHAT", "status", status);
    }

    // Fallback: DB log placeholder (existing behavior)
    int inserted = update("""
        INSERT INTO agent_push_log (report_code, channel, target, push_status, message)
        VALUES (?, 'WECHAT', 'local-preview', 'PENDING', '本地 MVP 已记录微信推送请求，待配置真实 webhook')
        """, targetReport);
    update("INSERT INTO agent_delivery_log (report_code, channel_code, delivery_status, retry_count, message) VALUES (?, 'WECHAT_LOCAL', 'PENDING', 0, '已进入本地推送队列，等待 webhook 配置')", targetReport);
    return Map.of("reportCode", targetReport, "channel", "WECHAT", "inserted", inserted, "status", "PENDING");
  }

  @Override
  public Map<String, Object> pushDingtalk(String reportCode) {
    String targetReport = reportCode == null || reportCode.isBlank() ? latestReportCode() : reportCode;

    if (dingtalkWebhook != null && !dingtalkWebhook.isBlank()) {
      Map<String, Object> report = getReportContent(targetReport);
      boolean success = sendDingtalkMarkdown(report);
      String status = success ? "SUCCESS" : "FAILED";
      update("""
          INSERT INTO agent_push_log (report_code, channel, target, push_status, message)
          VALUES (?, 'DINGTALK', ?, ?, ?)
          """, targetReport, maskUrl(dingtalkWebhook), status,
          success ? "钉钉推送成功" : "钉钉推送失败");
      update("INSERT INTO agent_delivery_log (report_code, channel_code, delivery_status, retry_count, message) VALUES (?, 'DINGTALK_WEBHOOK', ?, ?, ?)",
          targetReport, status, success ? 0 : pushRetry,
          success ? "钉钉 webhook 推送成功" : "钉钉推送失败，已重试" + pushRetry + "次");
      return Map.of("reportCode", targetReport, "channel", "DINGTALK", "status", status);
    }

    // Fallback to DB log
    int inserted = update("""
        INSERT INTO agent_push_log (report_code, channel, target, push_status, message)
        VALUES (?, 'DINGTALK', 'local-preview', 'PENDING', '本地 MVP 已记录钉钉推送请求，待配置真实 webhook')
        """, targetReport);
    update("INSERT INTO agent_delivery_log (report_code, channel_code, delivery_status, retry_count, message) VALUES (?, 'DINGTALK_LOCAL', 'PENDING', 0, '已进入本地推送队列，等待 webhook 配置')", targetReport);
    return Map.of("reportCode", targetReport, "channel", "DINGTALK", "inserted", inserted, "status", "PENDING");
  }

  @Override
  public Map<String, Object> pushTest(String channel) {
    if ("WECHAT".equalsIgnoreCase(channel)) {
      if (wechatWebhook == null || wechatWebhook.isBlank()) {
        return Map.of("channel", "WECHAT", "reachable", false, "message", "企业微信 webhook URL 未配置");
      }
      try {
        Map<String, Object> testMsg = Map.of("msgtype", "markdown",
            "markdown", Map.of("content", "## Stock-BBS 连通性测试\n> 企业微信 webhook 配置正常\n- 测试时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String response = restTemplate.postForObject(wechatWebhook,
            new HttpEntity<>(testMsg, headers), String.class);
        return Map.of("channel", "WECHAT", "reachable", true,
            "message", "企业微信 webhook 连接成功", "response", response != null ? response : "");
      } catch (Exception ex) {
        return Map.of("channel", "WECHAT", "reachable", false,
            "message", "企业微信 webhook 连接失败：" + ex.getMessage());
      }
    } else if ("DINGTALK".equalsIgnoreCase(channel)) {
      if (dingtalkWebhook == null || dingtalkWebhook.isBlank()) {
        return Map.of("channel", "DINGTALK", "reachable", false, "message", "钉钉 webhook URL 未配置");
      }
      try {
        String webhookUrl = dingtalkWebhook;
        if (dingtalkSecret != null && !dingtalkSecret.isBlank()) {
          webhookUrl = signDingtalkUrl(webhookUrl, dingtalkSecret);
        }
        Map<String, Object> testMsg = Map.of("msgtype", "markdown",
            "markdown", Map.of("title", "连通性测试",
                "text", "### Stock-BBS 连通性测试\n> 钉钉 webhook 配置正常\n- 测试时间：" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String response = restTemplate.postForObject(webhookUrl,
            new HttpEntity<>(testMsg, headers), String.class);
        return Map.of("channel", "DINGTALK", "reachable", true,
            "message", "钉钉 webhook 连接成功", "response", response != null ? response : "");
      } catch (Exception ex) {
        return Map.of("channel", "DINGTALK", "reachable", false,
            "message", "钉钉 webhook 连接失败：" + ex.getMessage());
      }
    }
    return Map.of("channel", channel, "reachable", false, "message", "不支持的渠道：" + channel);
  }

  // ---- Push helper methods ----

  private Map<String, Object> getReportContent(String reportCode) {
    Map<String, Object> report = first("""
        SELECT report_code AS reportCode, report_type AS reportType, target_code AS targetCode,
               title, summary, content_md AS contentMd, generate_time AS generateTime
        FROM agent_report
        WHERE report_code = ?
        LIMIT 1
        """, reportCode);
    return report;
  }

  private boolean sendWechatMarkdown(Map<String, Object> report) {
    String title = value(report.get("title"));
    String summary = value(report.get("summary"));
    String time = value(report.get("generateTime"));
    String reportCode = value(report.get("reportCode"));
    String detailUrl = "#/agent/reports/" + reportCode;

    String content = "## \uD83D\uDCCA " + title + "\n"
        + "> " + summary + "\n"
        + "- 生成时间：" + time + "\n"
        + "- 查看详情：" + detailUrl;

    Map<String, Object> body = Map.of("msgtype", "markdown",
        "markdown", Map.of("content", content));

    return retryPost(wechatWebhook, body, "WECHAT");
  }

  private boolean sendDingtalkMarkdown(Map<String, Object> report) {
    String title = value(report.get("title"));
    String summary = value(report.get("summary"));
    String time = value(report.get("generateTime"));
    String reportCode = value(report.get("reportCode"));
    String detailUrl = "#/agent/reports/" + reportCode;

    String text = "### \uD83D\uDCCA " + title + "\n"
        + "> " + summary + "\n\n"
        + "- 生成时间：" + time + "\n"
        + "- 查看详情：" + detailUrl;

    Map<String, Object> body = Map.of("msgtype", "markdown",
        "markdown", Map.of("title", title, "text", text));

    String url = dingtalkWebhook;
    if (dingtalkSecret != null && !dingtalkSecret.isBlank()) {
      url = signDingtalkUrl(url, dingtalkSecret);
    }
    return retryPost(url, body, "DINGTALK");
  }

  private boolean retryPost(String url, Map<String, Object> body, @SuppressWarnings("unused") String channel) {
    for (int attempt = 0; attempt < pushRetry; attempt++) {
      try {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String response = restTemplate.postForObject(url,
            new HttpEntity<>(body, headers), String.class);
        if (response != null && response.contains("\"errcode\":0")) {
          return true;
        }
        // Dingtalk returns "errcode":0 too; other formats may differ
        if (response != null && !response.contains("\"errcode\"")) {
          // Some webhooks return simple success without errcode
          return true;
        }
        // Wait before retry
        if (attempt < pushRetry - 1) {
          Thread.sleep(2000L * (attempt + 1));
        }
      } catch (Exception ex) {
        if (attempt < pushRetry - 1) {
          try { Thread.sleep(2000L * (attempt + 1)); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
        }
      }
    }
    return false;
  }

  /**
   * 钉钉 webhook 签名：timestamp + "\n" + secret 做 HmacSHA256 base64
   */
  private String signDingtalkUrl(String webhookUrl, String secret) {
    try {
      long timestamp = System.currentTimeMillis();
      String stringToSign = timestamp + "\n" + secret;
      javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
      javax.crypto.spec.SecretKeySpec spec = new javax.crypto.spec.SecretKeySpec(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256");
      mac.init(spec);
      byte[] hash = mac.doFinal(stringToSign.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      String sign = java.util.Base64.getEncoder().encodeToString(hash);
      String encodedSign = java.net.URLEncoder.encode(sign, java.nio.charset.StandardCharsets.UTF_8);
      return webhookUrl + (webhookUrl.contains("?") ? "&" : "?")
          + "timestamp=" + timestamp + "&sign=" + encodedSign;
    } catch (Exception e) {
      return webhookUrl;
    }
  }

  private String maskUrl(String url) {
    if (url == null || url.length() < 30) return url != null ? url : "";
    return url.substring(0, 25) + "..." + url.substring(url.length() - 10);
  }

  @Override
  public List<Map<String, Object>> agentPushLogs(int limit) {
    return list("""
        SELECT report_code AS reportCode, channel, target, push_status AS pushStatus, message, push_time AS pushTime
        FROM agent_push_log
        ORDER BY push_time DESC
        LIMIT ?
        """, clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> users(int limit) {
    return list("""
        SELECT id, username, display_name AS displayName, role_name AS roleName, status, last_login_time AS lastLoginTime, create_time AS createTime
        FROM sys_user
        ORDER BY id ASC
        LIMIT ?
        """, clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> operationLogs(int limit) {
    return list("""
        SELECT username, operation_type AS operationType, target_type AS targetType, target_id AS targetId, detail, operation_time AS operationTime
        FROM sys_operation_log
        ORDER BY operation_time DESC
        LIMIT ?
        """, clamp(limit, 200, 50));
  }

  private String valuationView(Map<String, Object> row) {
    double pe = number(row.get("pe"));
    double roe = number(row.get("roe"));
    if (pe > 0 && pe < 20 && roe >= 10) return "估值与盈利质量较均衡";
    if (pe >= 40) return "估值偏高，需关注业绩兑现";
    return "估值处于观察区间";
  }

  private String reportSummary(Map<String, Object> finance, Map<String, Object> capital) {
    return "财务：" + getValue(finance.get("summary")) + "；资金：" + getValue(capital.get("summary"));
  }

  private String reportContent(String code, Map<String, Object> finance, Map<String, Object> capital, List<Map<String, Object>> events, List<Map<String, Object>> topics) {
    String eventLine = events.isEmpty() ? "暂无事件" : getValue(events.get(0).get("eventTitle"));
    String topicLine = topics.isEmpty() ? "暂无舆情主题" : getValue(topics.get(0).get("topicName"));
    return "## " + code + " 自动日报\n\n- 财务摘要：" + getValue(finance.get("summary"))
        + "\n- 资金摘要：" + getValue(capital.get("summary"))
        + "\n- 最新事件：" + eventLine
        + "\n- 舆情主题：" + topicLine
        + "\n\n### Agent 总结\n本地 MVP 已汇总财务、资金、事件和舆情主题，后续可接入 LLM 生成更完整结论。";
  }

  private String watchlistContent(List<Map<String, Object>> reports) {
    StringBuilder builder = new StringBuilder("## 自选股本地复盘\n\n");
    if (reports.isEmpty()) {
      builder.append("- 暂无个股报告，建议先生成个股日报。\n");
    } else {
      for (Map<String, Object> report : reports) {
        builder.append("- ").append(getValue(report.get("title"))).append("：").append(getValue(report.get("summary"))).append("\n");
      }
    }
    builder.append("\n> 微信/企微推送当前为本地日志占位。 ");
    return builder.toString();
  }

  private String latestReportCode() {
    Map<String, Object> latest = first("""
        SELECT report_code AS reportCode
        FROM agent_report
        ORDER BY generate_time DESC
        LIMIT 1
        """);
    return latest.isEmpty() ? "" : getValue(latest.get("reportCode"));
  }

  /** Override: local value() that uses a Chinese default string. */
  private String getValue(Object value) {
    return value == null ? "暂无数据" : String.valueOf(value);
  }

  /** Override: simplified number() without null/parse fallback. */
  @Override
  protected double number(Object value) {
    return value instanceof Number number ? number.doubleValue() : 0;
  }

  /** Override: use Chinese default string for value(). */
  @Override
  protected String value(Object value) {
    return value == null ? "暂无数据" : String.valueOf(value);
  }

  @Override
  public Map<String, Object> extractEvents(Map<String, Object> body) {
    String stockCode = stringValue(body, "stockCode", "");
    String source = stringValue(body, "source", "");
    String text = stringValue(body, "text", "");

    java.util.ArrayList<Map<String, Object>> extractedEvents = new java.util.ArrayList<>();
    int highImpactCount = 0;

    // If text is provided directly, use it
    if (!text.isBlank()) {
      Map<String, Object> evt = extractFromText(stockCode, source, text);
      if (evt != null) {
        extractedEvents.add(evt);
        if (number(evt.get("impactScore")) >= 60) highImpactCount++;
      }
    } else if (!stockCode.isBlank()) {
      // Auto-fetch from guba posts
      List<Map<String, Object>> posts = list(
          "SELECT id, title, content, read_count AS readCount, comment_count AS commentCount " +
          "FROM guba_post WHERE stock_code = ? ORDER BY publish_time DESC LIMIT 50",
          stockCode);

      for (Map<String, Object> post : posts) {
        String title = String.valueOf(post.getOrDefault("title", ""));
        String content = String.valueOf(post.getOrDefault("content", ""));
        String combined = title + " " + content;
        if (combined.isBlank() || combined.equals("null null")) continue;

        Map<String, Object> evt = extractFromText(stockCode, "GUBA_POST", combined);
        if (evt != null) {
          // Adjust score based on post engagement
          double readCount = number(post.get("readCount"));
          double commentCount = number(post.get("commentCount"));
          double engagementBoost = Math.min(20, Math.log10(Math.max(1, readCount + commentCount * 10)) * 5);
          double baseScore = number(evt.get("impactScore"));
          double adjustedScore = Math.min(100, baseScore + engagementBoost);
          evt.put("impactScore", Math.round(adjustedScore * 100.0) / 100.0);
          evt.put("readCount", (long) readCount);
          evt.put("commentCount", (long) commentCount);

          extractedEvents.add(evt);
          if (adjustedScore >= 60) highImpactCount++;
        }
      }
    }

    // Save extracted events to event_extract_result
    for (Map<String, Object> evt : extractedEvents) {
      String eventCode = String.valueOf(evt.get("eventCode"));
      String eventType = String.valueOf(evt.get("eventType"));
      String eventTitle = String.valueOf(evt.get("eventTitle"));
      double impactScore = number(evt.get("impactScore"));
      String summary = String.valueOf(evt.getOrDefault("summary", eventTitle));
      String sourceType = String.valueOf(evt.getOrDefault("sourceType", "GUBA_POST"));
      String sourceId = String.valueOf(evt.getOrDefault("sourceId", ""));

      update("INSERT INTO event_extract_result (event_code, source_type, source_id, event_type, stock_code, event_title, impact_score, summary) " +
          "VALUES (?, ?, ?, ?, ?, ?, ?, ?) " +
          "ON DUPLICATE KEY UPDATE impact_score = VALUES(impact_score), summary = VALUES(summary), extract_time = CURRENT_TIMESTAMP",
          eventCode, sourceType, sourceId, eventType, stockCode, eventTitle, impactScore, summary);

      // Auto-sync high-scoring events to stock_event_timeline
      if (impactScore >= 60) {
        update("INSERT INTO stock_event_timeline (event_code, stock_code, stock_name, event_type, event_title, event_summary, impact_score, source_name, event_time) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, 'event_extract_result', NOW()) " +
            "ON DUPLICATE KEY UPDATE impact_score = VALUES(impact_score), event_summary = VALUES(event_summary), event_time = VALUES(event_time)",
            eventCode, stockCode, stockCode, eventType, eventTitle, summary, impactScore);
      }
    }

    java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>();
    result.put("status", "SUCCESS");
    result.put("stockCode", stockCode);
    result.put("extractedCount", extractedEvents.size());
    result.put("highImpactCount", highImpactCount);
    result.put("events", extractedEvents);
    return result;
  }

  /** 事件提取计数器，防止同一毫秒内多次调用产生碰撞 */
  private final java.util.concurrent.atomic.AtomicLong eventSeq = new java.util.concurrent.atomic.AtomicLong(0);

  private Map<String, Object> extractFromText(String stockCode, String source, String text) {
    if (text == null || text.isBlank()) return null;

    // Detect event type via keyword patterns
    String eventType = detectEventType(text);
    if (eventType == null) return null;

    // Score the event
    double score = scoreEvent(text, source);

    // Generate a summary
    String summary = generateSummary(text, eventType);

    // Use nanoTime + atomic sequence to avoid collision in rapid loops
    long seq = eventSeq.incrementAndGet();
    String eventCode = "EVT_" + stockCode + "_" + eventType + "_"
        + System.nanoTime() + "_" + seq;

    java.util.LinkedHashMap<String, Object> evt = new java.util.LinkedHashMap<>();
    evt.put("eventCode", eventCode);
    evt.put("stockCode", stockCode);
    evt.put("eventType", eventType);
    evt.put("eventTitle", extractTitle(text, eventType));
    evt.put("impactScore", score);
    evt.put("summary", summary);
    evt.put("sourceType", source);
    evt.put("sourceId", source + "_" + System.nanoTime() + "_" + seq);
    return evt;
  }

  private String detectEventType(String text) {
    // Search directly on Chinese text; toLowerCase only affects ASCII letters
    if (containsAny(text, "营收", "利润", "业绩", "预增", "预减", "净利润", "eps", "收入"))
      return "FINANCE";
    if (containsAny(text, "政策", "监管", "法规", "发改委", "央行", "降息", "降准", "发文"))
      return "POLICY";
    if (containsAny(text, "产品", "发布", "上线", "量产", "研发", "专利", "技术突破", "新品"))
      return "PRODUCT";
    if (containsAny(text, "高管", "减持", "增持", "回购", "辞职", "任命", "董事长", "总经理"))
      return "MANAGEMENT";
    if (containsAny(text, "涨停", "跌停", "放量", "突破", "破位", "分红", "送转", "利好", "利空"))
      return "MARKET";
    return null;
  }

  private double scoreEvent(String text, String source) {
    double score = 0;

    // Keyword density scoring (0-40 points)
    String[][] keywordGroups = {
        {"营收", "利润", "业绩", "净利润"},          // finance keywords
        {"政策", "监管", "法规", "发改委"},           // policy keywords
        {"产品", "发布", "上线", "量产", "研发"},     // product keywords
        {"高管", "减持", "增持", "回购"},            // management keywords
        {"涨停", "跌停", "放量", "突破", "利好", "利空"}  // market keywords
    };

    for (String[] group : keywordGroups) {
      for (String kw : group) {
        int count = countOccurrences(text, kw);
        score += Math.min(8, count * 2); // max 8 per keyword group hit
      }
    }
    score = Math.min(40, score);

    // Source reliability (0-30 points)
    score += switch (source.toUpperCase()) {
      case "OFFICIAL", "ANNOUNCEMENT", "NEWS" -> 30;
      case "GUBA_POST" -> 15;
      default -> 10;
    };

    // Title significance bonus (0-20 points)
    if (containsAny(text, "重大", "重磅", "突发", "紧急")) score += 10;
    if (containsAny(text, "公告", "披露", "声明")) score += 5;
    if (containsAny(text, "超预期", "超预", "创新高", "历史新高")) score += 5;

    // Content length bonus (0-10 points)
    score += Math.min(10, text.length() / 100.0);

    return Math.min(100, score);
  }

  private String generateSummary(String text, String eventType) {
    // Take first meaningful sentence, up to 200 chars
    String clean = text.replaceAll("\\s+", " ").trim();
    if (clean.length() <= 200) return clean;

    // Try to break at the first sentence-ending punctuation
    int breakPoint = -1;
    for (char c : new char[]{'。', '！', '？', '\n', '；'}) {
      int idx = clean.indexOf(c, 0);
      if (idx > 0 && idx < 200 && (breakPoint < 0 || idx < breakPoint)) {
        breakPoint = idx;
      }
    }
    if (breakPoint > 0) {
      return clean.substring(0, breakPoint + 1);
    }
    return clean.substring(0, 200) + "...";
  }

  private String extractTitle(String text, String eventType) {
    String clean = text.replaceAll("\\s+", " ").trim();
    String prefix = switch (eventType) {
      case "FINANCE" -> "[业绩] ";
      case "POLICY" -> "[政策] ";
      case "PRODUCT" -> "[产品] ";
      case "MANAGEMENT" -> "[管理] ";
      case "MARKET" -> "[行情] ";
      default -> "";
    };
    if (clean.length() <= 50) return prefix + clean;
    return prefix + clean.substring(0, 50) + "...";
  }

  private boolean containsAny(String text, String... keywords) {
    for (String kw : keywords) {
      if (text.contains(kw)) return true;
    }
    return false;
  }

  private int countOccurrences(String text, String keyword) {
    int count = 0;
    int idx = 0;
    while ((idx = text.indexOf(keyword, idx)) >= 0) {
      count++;
      idx += keyword.length();
    }
    return count;
  }

  @Override
  public Map<String, Object> eventDigest(String code) {
    // Get recent events
    List<Map<String, Object>> recentEvents = list(
        "SELECT event_code AS eventCode, event_type AS eventType, event_title AS eventTitle, " +
        "event_summary AS eventSummary, impact_score AS impactScore, event_time AS eventTime " +
        "FROM stock_event_timeline WHERE stock_code = ? ORDER BY event_time DESC LIMIT 50",
        code);

    long bullCount = 0;
    long bearCount = 0;
    long neutralCount = 0;
    java.util.ArrayList<Map<String, Object>> highImpactEvents = new java.util.ArrayList<>();

    for (Map<String, Object> evt : recentEvents) {
      double score = number(evt.get("impactScore"));
      String title = String.valueOf(evt.getOrDefault("eventTitle", ""));

      // Classify bull/bear based on keyword presence and score
      boolean isBull = containsAny(title, "利好", "预增", "增长", "突破", "涨停", "回购", "增持");
      boolean isBear = containsAny(title, "利空", "预减", "下降", "跌停", "减持", "亏损", "违规");

      if (score >= 60) {
        highImpactEvents.add(evt);
      }

      if (isBull && !isBear) bullCount++;
      else if (isBear && !isBull) bearCount++;
      else if (score > 50) bullCount++; // high score leans bullish
      else if (score < 30) bearCount++;
      else neutralCount++;
    }

    String overallSignal;
    if (bullCount > bearCount * 2) overallSignal = "STRONG_BULL";
    else if (bullCount > bearCount) overallSignal = "BULLISH";
    else if (bearCount > bullCount * 2) overallSignal = "STRONG_BEAR";
    else if (bearCount > bullCount) overallSignal = "BEARISH";
    else overallSignal = "NEUTRAL";

    java.util.LinkedHashMap<String, Object> result = new java.util.LinkedHashMap<>();
    result.put("stockCode", code);
    result.put("totalEvents", recentEvents.size());
    result.put("bullSignals", bullCount);
    result.put("bearSignals", bearCount);
    result.put("neutralSignals", neutralCount);
    result.put("overallSignal", overallSignal);
    result.put("highImpactEvents", highImpactEvents);
    result.put("recentEvents", recentEvents.subList(0, Math.min(10, recentEvents.size())));
    result.put("generatedAt", LocalDateTime.now().toString());

    return result;
  }

  private BigDecimal decimal(Object value) {
    if (value instanceof Number number) return BigDecimal.valueOf(number.doubleValue());
    if (value == null) return BigDecimal.ZERO;
    try {
      return new BigDecimal(String.valueOf(value));
    } catch (Exception ex) {
      return BigDecimal.ZERO;
    }
  }
}
