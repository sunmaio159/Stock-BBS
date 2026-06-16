package com.stockbbs.service.impl;

import com.stockbbs.model.MarketQuoteRealtime;
import com.stockbbs.service.MarketService;
import com.stockbbs.service.WatchlistService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class WatchlistServiceImpl implements WatchlistService {

  private static final Logger log = LoggerFactory.getLogger(WatchlistServiceImpl.class);

  private final JdbcTemplate jdbcTemplate;
  private final MarketService marketService;

  public WatchlistServiceImpl(JdbcTemplate jdbcTemplate, MarketService marketService) {
    this.jdbcTemplate = jdbcTemplate;
    this.marketService = marketService;
  }

  @Override
  public List<Map<String, Object>> list(Long userId, String group) {
    String sql = "SELECT id, user_id, stock_code, stock_name, group_name, sort_order, " +
        "price_alert_high, price_alert_low, sentiment_alert, sentiment_threshold, remark, created_at " +
        "FROM user_watchlist WHERE user_id = ?";
    List<Object> params = new ArrayList<>();
    params.add(userId);
    if (group != null && !group.isEmpty()) {
      sql += " AND group_name = ?";
      params.add(group);
    }
    sql += " ORDER BY sort_order ASC, created_at DESC";
    return jdbcTemplate.queryForList(sql, params.toArray());
  }

  @Override
  public Map<String, Object> add(Long userId, String stockCode, String stockName, String group) {
    // 检查是否已存在
    Integer count = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM user_watchlist WHERE user_id = ? AND stock_code = ?",
        Integer.class, userId, stockCode);
    if (count != null && count > 0) {
      throw new RuntimeException("自选股已存在：" + stockCode);
    }
    // 获取最大排序序号
    Integer maxSort = jdbcTemplate.queryForObject(
        "SELECT COALESCE(MAX(sort_order), 0) FROM user_watchlist WHERE user_id = ?",
        Integer.class, userId);
    int sortOrder = (maxSort != null ? maxSort : 0) + 1;

    jdbcTemplate.update(
        "INSERT INTO user_watchlist (user_id, stock_code, stock_name, group_name, sort_order) VALUES (?, ?, ?, ?, ?)",
        userId, stockCode, stockName, group != null ? group : "默认", sortOrder);

    Map<String, Object> result = new HashMap<>();
    result.put("stockCode", stockCode);
    result.put("stockName", stockName);
    result.put("group", group != null ? group : "默认");
    return result;
  }

  @Override
  public void remove(Long id) {
    jdbcTemplate.update("DELETE FROM user_watchlist WHERE id = ?", id);
  }

  @Override
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    List<String> setClauses = new ArrayList<>();
    List<Object> params = new ArrayList<>();

    if (body.containsKey("groupName")) {
      setClauses.add("group_name = ?");
      params.add(body.get("groupName"));
    }
    if (body.containsKey("sortOrder")) {
      setClauses.add("sort_order = ?");
      params.add(body.get("sortOrder"));
    }
    if (body.containsKey("priceAlertHigh")) {
      setClauses.add("price_alert_high = ?");
      params.add(body.get("priceAlertHigh"));
    }
    if (body.containsKey("priceAlertLow")) {
      setClauses.add("price_alert_low = ?");
      params.add(body.get("priceAlertLow"));
    }
    if (body.containsKey("sentimentAlert")) {
      setClauses.add("sentiment_alert = ?");
      params.add(body.get("sentimentAlert"));
    }
    if (body.containsKey("sentimentThreshold")) {
      setClauses.add("sentiment_threshold = ?");
      params.add(body.get("sentimentThreshold"));
    }
    if (body.containsKey("remark")) {
      setClauses.add("remark = ?");
      params.add(body.get("remark"));
    }

    if (setClauses.isEmpty()) {
      return Map.of("updated", id);
    }

    params.add(id);
    jdbcTemplate.update("UPDATE user_watchlist SET " + String.join(", ", setClauses) + " WHERE id = ?", params.toArray());
    return Map.of("updated", id);
  }

  @Override
  public List<Map<String, Object>> getQuotesWithAlerts(Long userId) {
    // 获取用户自选股列表
    List<Map<String, Object>> watchlist = list(userId, null);
    if (watchlist.isEmpty()) {
      return Collections.emptyList();
    }

    // 提取股票代码
    List<String> codes = watchlist.stream()
        .map(w -> (String) w.get("stock_code"))
        .collect(Collectors.toList());

    // 批量获取实时行情
    List<MarketQuoteRealtime> quotes = marketService.getLatestQuotes(codes);
    Map<String, MarketQuoteRealtime> quoteMap = quotes.stream()
        .collect(Collectors.toMap(MarketQuoteRealtime::getStockCode, q -> q, (a, b) -> a));

    // 组装结果
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> item : watchlist) {
      Map<String, Object> row = new LinkedHashMap<>();
      String code = (String) item.get("stock_code");
      row.put("id", item.get("id"));
      row.put("stockCode", code);
      row.put("stockName", item.get("stock_name"));
      row.put("group", item.get("group_name"));
      row.put("remark", item.get("remark"));

      MarketQuoteRealtime quote = quoteMap.get(code);
      if (quote != null) {
        row.put("price", quote.getPrice());
        row.put("changePct", quote.getChangePct());
        row.put("volume", quote.getVolume());
        row.put("amount", quote.getAmount());
        row.put("quoteTime", quote.getQuoteTime());

        // 检测价格提醒
        List<String> alerts = detectPriceAlerts(item, quote);
        row.put("alerts", alerts);
      } else {
        row.put("price", null);
        row.put("changePct", null);
        row.put("alerts", Collections.emptyList());
      }
      result.add(row);
    }
    return result;
  }

  private List<String> detectPriceAlerts(Map<String, Object> watchItem, MarketQuoteRealtime quote) {
    List<String> alerts = new ArrayList<>();
    BigDecimal price = quote.getPrice();
    if (price == null) return alerts;

    Object highObj = watchItem.get("price_alert_high");
    Object lowObj = watchItem.get("price_alert_low");

    if (highObj != null) {
      BigDecimal high = new BigDecimal(highObj.toString());
      if (price.compareTo(high) >= 0) {
        alerts.add("价格突破上限 " + high + "，当前 " + price);
      }
    }
    if (lowObj != null) {
      BigDecimal low = new BigDecimal(lowObj.toString());
      if (price.compareTo(low) <= 0) {
        alerts.add("价格跌破下限 " + low + "，当前 " + price);
      }
    }
    return alerts;
  }

  @Override
  public List<Map<String, Object>> getAlerts(Long userId, int limit) {
    return jdbcTemplate.queryForList(
        "SELECT id, user_id, stock_code, alert_type, alert_message, is_read, created_at " +
        "FROM watchlist_alert_log WHERE user_id = ? ORDER BY created_at DESC LIMIT ?",
        userId, limit);
  }

  @Override
  public void markAlertRead(Long alertId) {
    jdbcTemplate.update("UPDATE watchlist_alert_log SET is_read = 1 WHERE id = ?", alertId);
  }

  @Override
  public List<String> getGroups(Long userId) {
    return jdbcTemplate.queryForList(
        "SELECT DISTINCT group_name FROM user_watchlist WHERE user_id = ? ORDER BY group_name",
        String.class, userId);
  }

  @Override
  public void snapshotAndDetect() {
    log.info("[watchlist] 开始执行价格快照和异动检测");
    // 获取所有有行情的自选股代码
    List<String> allCodes = jdbcTemplate.queryForList(
        "SELECT DISTINCT stock_code FROM user_watchlist", String.class);
    if (allCodes.isEmpty()) {
      log.info("[watchlist] 无自选股，跳过");
      return;
    }

    // 批量获取实时行情
    List<MarketQuoteRealtime> quotes = marketService.getLatestQuotes(allCodes);
    if (quotes.isEmpty()) {
      log.info("[watchlist] 无实时行情数据，跳过");
      return;
    }

    LocalDateTime now = LocalDateTime.now();
    for (MarketQuoteRealtime quote : quotes) {
      // 写入价格快照
      jdbcTemplate.update(
          "INSERT INTO watchlist_price_snapshot (stock_code, current_price, change_pct, volume, amount, snapshot_at) " +
          "VALUES (?, ?, ?, ?, ?, ?)",
          quote.getStockCode(), quote.getPrice(), quote.getChangePct(),
          quote.getVolume(), quote.getAmount(), now);

      // 检测该股票相关的用户提醒
      detectAndCreateAlerts(quote);
    }
    log.info("[watchlist] 价格快照和异动检测完成，处理 {} 只股票", quotes.size());
  }

  private void detectAndCreateAlerts(MarketQuoteRealtime quote) {
    String code = quote.getStockCode();
    BigDecimal price = quote.getPrice();
    if (price == null) return;

    // 获取关注该股票的用户
    List<Map<String, Object>> watchers = jdbcTemplate.queryForList(
        "SELECT id, user_id, price_alert_high, price_alert_low FROM user_watchlist WHERE stock_code = ?",
        code);

    for (Map<String, Object> watcher : watchers) {
      Long userId = ((Number) watcher.get("user_id")).longValue();
      Long watchId = ((Number) watcher.get("id")).longValue();

      // 价格上限提醒
      Object highObj = watcher.get("price_alert_high");
      if (highObj != null) {
        BigDecimal high = new BigDecimal(highObj.toString());
        if (price.compareTo(high) >= 0) {
          createAlertIfNotExists(userId, code, "PRICE_HIGH",
              "自选股 " + code + " 价格突破上限 " + high + "，当前 " + price);
        }
      }

      // 价格下限提醒
      Object lowObj = watcher.get("price_alert_low");
      if (lowObj != null) {
        BigDecimal low = new BigDecimal(lowObj.toString());
        if (price.compareTo(low) <= 0) {
          createAlertIfNotExists(userId, code, "PRICE_LOW",
              "自选股 " + code + " 价格跌破下限 " + low + "，当前 " + price);
        }
      }
    }
  }

  private void createAlertIfNotExists(Long userId, String code, String alertType, String message) {
    // 避免重复提醒：检查最近1小时内是否已有相同类型的提醒
    Integer recentCount = jdbcTemplate.queryForObject(
        "SELECT COUNT(*) FROM watchlist_alert_log WHERE user_id = ? AND stock_code = ? AND alert_type = ? " +
        "AND created_at > DATE_SUB(NOW(), INTERVAL 1 HOUR)",
        Integer.class, userId, code, alertType);
    if (recentCount == null || recentCount == 0) {
      jdbcTemplate.update(
          "INSERT INTO watchlist_alert_log (user_id, stock_code, alert_type, alert_message) VALUES (?, ?, ?, ?)",
          userId, code, alertType, message);
    }
  }
}
