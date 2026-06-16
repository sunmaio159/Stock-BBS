package com.stockbbs.datasource;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Component
public class DataSourceRouter {

  private final List<MarketDataClient> marketClients;
  private final JdbcTemplate jdbcTemplate;

  private static final int MAX_RETRIES = 2;

  public DataSourceRouter(List<MarketDataClient> marketClients, JdbcTemplate jdbcTemplate) {
    this.marketClients = marketClients;
    this.jdbcTemplate = jdbcTemplate;
  }

  public Map<String, Object> routeQuote(String businessType, String stockCode) {
    Map<String, Object> rule = first("SELECT business_type AS businessType, primary_source AS primarySource, backup_source AS backupSource, fail_threshold AS failThreshold, enabled FROM data_source_failover WHERE business_type = ? AND enabled = 1 LIMIT 1", businessType);
    String primarySource = String.valueOf(rule.getOrDefault("primarySource", "sina_quote"));
    String backupSource = String.valueOf(rule.getOrDefault("backupSource", "eastmoney_quote"));
    RuntimeException primaryError = null;
    try {
      return execute(primarySource, stockCode, "PRIMARY", () -> client(primarySource).quote(stockCode));
    } catch (RuntimeException ex) {
      primaryError = ex;
      recordFailure(primarySource, businessType, ex.getMessage());
    }
    try {
      Map<String, Object> backup = execute(backupSource, stockCode, "BACKUP", () -> client(backupSource).quote(stockCode));
      recordFailover(businessType, primarySource, backupSource, stockCode, primaryError == null ? "主源失败" : primaryError.getMessage(), "SUCCESS");
      return backup;
    } catch (RuntimeException backupError) {
      recordFailure(backupSource, businessType, backupError.getMessage());
      recordFailover(businessType, primarySource, backupSource, stockCode, backupError.getMessage(), "FAILED");
      throw backupError;
    }
  }

  /**
   * Smart quote: tries sina first with retries, falls back to eastmoney with retries.
   * Returns a standardized Map with keys: stockCode, stockName, price, change, changePct,
   * volume, high, low, open, preClose.
   */
  public Map<String, Object> smartQuote(String stockCode) {
    String normalizedCode = stockCode == null || stockCode.isBlank() ? "600519" : stockCode.trim();
    RuntimeException lastError = null;

    // Try Sina first (max 2 retries)
    for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
      try {
        MarketDataClient sinaClient = findClient("sina_quote");
        if (sinaClient != null) {
          Map<String, Object> raw = sinaClient.quote(normalizedCode);
          Map<String, Object> standardized = standardizeFromSina(raw, normalizedCode);
          recordSuccess("sina_quote", normalizedCode, "smartQuote-SINA", attempt);
          return standardized;
        }
      } catch (RuntimeException ex) {
        lastError = ex;
        recordFailure("sina_quote", "smartQuote", "attempt " + (attempt + 1) + ": " + ex.getMessage());
        if (attempt < MAX_RETRIES) {
          sleepRetry(attempt);
        }
      }
    }

    // Fallback to EastMoney (max 2 retries)
    for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
      try {
        MarketDataClient emClient = findClient("eastmoney_quote");
        if (emClient != null) {
          Map<String, Object> raw = emClient.quote(normalizedCode);
          Map<String, Object> standardized = standardizeFromEastMoney(raw, normalizedCode);
          recordSuccess("eastmoney_quote", normalizedCode, "smartQuote-EASTMONEY-FALLBACK", attempt);
          return standardized;
        }
      } catch (RuntimeException ex) {
        lastError = ex;
        recordFailure("eastmoney_quote", "smartQuote", "attempt " + (attempt + 1) + ": " + ex.getMessage());
        if (attempt < MAX_RETRIES) {
          sleepRetry(attempt);
        }
      }
    }

    throw new IllegalStateException("smartQuote failed for " + normalizedCode + " after all retries", lastError);
  }

  private MarketDataClient findClient(String sourceCode) {
    return marketClients.stream()
        .filter(c -> c.sourceCode().equals(sourceCode))
        .findFirst()
        .orElse(null);
  }

  /**
   * Standardize Sina response into uniform format.
   * Sina fields: [0]=name, [1]=open, [2]=preClose, [3]=price, [4]=high, [5]=low, [8]=volume
   */
  private Map<String, Object> standardizeFromSina(Map<String, Object> raw, String stockCode) {
    LinkedHashMap<String, Object> result = new LinkedHashMap<>();
    result.put("stockCode", stockCode);
    result.put("stockName", raw.getOrDefault("stockName", ""));
    result.put("price", raw.get("price"));
    result.put("change", raw.get("changeAmount"));
    result.put("changePct", raw.get("changePct"));
    result.put("volume", raw.get("volume"));
    result.put("high", raw.get("high"));
    result.put("low", raw.get("low"));
    result.put("open", raw.get("open"));
    result.put("preClose", raw.get("prevClose"));
    result.put("source", "sina");
    result.put("fetchTime", raw.getOrDefault("fetchTime", LocalDateTime.now().toString()));
    return result;
  }

  /**
   * Standardize EastMoney response into uniform format.
   * EastMoney fields: f2=price, f3=changePct, f4=change, f5=volume
   */
  private Map<String, Object> standardizeFromEastMoney(Map<String, Object> raw, String stockCode) {
    LinkedHashMap<String, Object> result = new LinkedHashMap<>();
    result.put("stockCode", stockCode);
    result.put("stockName", raw.getOrDefault("stockName", ""));
    result.put("price", raw.get("price"));
    result.put("change", raw.get("changeAmount"));
    result.put("changePct", raw.get("changePct"));
    result.put("volume", raw.get("volume"));
    // EastMoney doesn't directly provide high/low/open/preClose in the basic quote
    result.put("high", raw.getOrDefault("high", null));
    result.put("low", raw.getOrDefault("low", null));
    result.put("open", raw.getOrDefault("open", null));
    result.put("preClose", raw.getOrDefault("prevClose", null));
    result.put("source", "eastmoney");
    result.put("fetchTime", raw.getOrDefault("fetchTime", LocalDateTime.now().toString()));
    return result;
  }

  private void sleepRetry(int attempt) {
    try {
      Thread.sleep((attempt + 1) * 200L);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private void recordSuccess(String sourceCode, String stockCode, String routeType, int attempts) {
    jdbcTemplate.update(
        "INSERT INTO source_api_call_log (source_code, api_name, status, duration_ms, message) VALUES (?, 'smartQuote', 'SUCCESS', 0, ?)",
        sourceCode, routeType + " code=" + stockCode + " attempts=" + (attempts + 1));
  }

  private Map<String, Object> execute(String sourceCode, String stockCode, String routeType, Supplier<Map<String, Object>> supplier) {
    LocalDateTime start = LocalDateTime.now();
    Map<String, Object> quote = supplier.get();
    long durationMs = Duration.between(start, LocalDateTime.now()).toMillis();
    jdbcTemplate.update("INSERT INTO source_api_call_log (source_code, api_name, status, duration_ms, message) VALUES (?, 'quote', 'SUCCESS', ?, ?)", sourceCode, durationMs, routeType + " quote code=" + stockCode);
    jdbcTemplate.update("UPDATE data_source_config SET last_status = 'SUCCESS', last_check_time = CURRENT_TIMESTAMP, success_count = success_count + 1, fail_count = 0 WHERE source_code = ?", sourceCode);
    jdbcTemplate.update("INSERT INTO source_health_metric (source_code, metric_time, success_count, fail_count, avg_duration_ms, health_score) VALUES (?, NOW(), 1, 0, ?, 100) ON DUPLICATE KEY UPDATE success_count = success_count + 1, avg_duration_ms = ?, health_score = 100", sourceCode, durationMs, durationMs);
    LinkedHashMap<String, Object> result = new LinkedHashMap<>(quote);
    result.put("routeType", routeType);
    result.put("selectedSource", sourceCode);
    result.put("status", "SUCCESS");
    result.put("durationMs", durationMs);
    return result;
  }

  private MarketDataClient client(String sourceCode) {
    return marketClients.stream()
        .filter(client -> client.sourceCode().equals(sourceCode))
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("数据源客户端未注册：" + sourceCode));
  }

  private void recordFailure(String sourceCode, String businessType, String message) {
    jdbcTemplate.update("INSERT INTO source_api_call_log (source_code, api_name, status, duration_ms, message) VALUES (?, ?, 'FAILED', 0, ?)", sourceCode, businessType + "-quote", trim(message));
    jdbcTemplate.update("UPDATE data_source_config SET last_status = 'FAILED', last_check_time = CURRENT_TIMESTAMP, fail_count = fail_count + 1 WHERE source_code = ?", sourceCode);
    jdbcTemplate.update("INSERT INTO source_health_metric (source_code, metric_time, success_count, fail_count, avg_duration_ms, health_score) VALUES (?, NOW(), 0, 1, 0, 0) ON DUPLICATE KEY UPDATE fail_count = fail_count + 1, health_score = GREATEST(health_score - 20, 0)", sourceCode);
  }

  private void recordFailover(String businessType, String primarySource, String backupSource, String stockCode, String reason, String status) {
    jdbcTemplate.update("INSERT INTO source_failover_event (business_type, primary_source, backup_source, target_code, fail_reason, switch_status) VALUES (?, ?, ?, ?, ?, ?)", businessType, primarySource, backupSource, stockCode, trim(reason), status);
  }

  private Map<String, Object> first(String sql, Object... args) {
    try {
      List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, args);
      return rows.isEmpty() ? Map.of() : rows.get(0);
    } catch (Exception ex) {
      return Map.of();
    }
  }

  private String trim(String message) {
    String normalized = message == null ? "" : message;
    return normalized.length() <= 900 ? normalized : normalized.substring(0, 900);
  }
}
