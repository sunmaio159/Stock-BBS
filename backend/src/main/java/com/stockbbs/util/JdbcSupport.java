package com.stockbbs.util;

import org.slf4j.Logger;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Shared helpers for service classes that query the database via JdbcTemplate.
 * Each subclass passes its own logger so log prefixes are per-service.
 */
public abstract class JdbcSupport {

  protected final JdbcTemplate jdbcTemplate;
  private final Logger log;

  protected JdbcSupport(JdbcTemplate jdbcTemplate, Logger log) {
    this.jdbcTemplate = jdbcTemplate;
    this.log = log;
  }

  /** Execute a SELECT query; returns empty list on any SQL error. */
  protected List<Map<String, Object>> list(String sql, Object... args) {
    try {
      return args == null || args.length == 0
          ? jdbcTemplate.queryForList(sql)
          : jdbcTemplate.queryForList(sql, args);
    } catch (Exception ex) {
      log.warn("[{}] SQL query failed: {}", log.getName(), ex.getMessage());
      return List.of();
    }
  }

  /** Return the first row of a query, or an empty map. */
  protected Map<String, Object> first(String sql, Object... args) {
    List<Map<String, Object>> rows = list(sql, args);
    return rows.isEmpty() ? Map.of() : rows.get(0);
  }

  /** Execute an INSERT/UPDATE/DELETE; returns affected rows or 0 on error. */
  protected int update(String sql, Object... args) {
    try {
      return jdbcTemplate.update(sql, args);
    } catch (Exception ex) {
      log.warn("[{}] SQL update failed: {}", log.getName(), ex.getMessage());
      return 0;
    }
  }

  /** Clamp a limit parameter: must be > 0 and <= max, otherwise return fallback. */
  protected int clamp(int limit, int max, int fallback) {
    return limit <= 0 || limit > max ? fallback : limit;
  }

  /** Safely extract a string value from a Map, returning fallback if absent or blank. */
  protected String stringValue(Map<String, Object> map, String key, String fallback) {
    Object value = map == null ? null : map.get(key);
    return value == null || String.valueOf(value).isBlank() ? fallback : String.valueOf(value);
  }

  /** Safely extract a BigDecimal from a Map, returning fallback on error. */
  protected BigDecimal decimalValue(Map<String, Object> map, String key, BigDecimal fallback) {
    Object value = map == null ? null : map.get(key);
    if (value instanceof Number number) return BigDecimal.valueOf(number.doubleValue());
    try {
      return value == null ? fallback : new BigDecimal(String.valueOf(value));
    } catch (Exception ex) {
      return fallback;
    }
  }

  /** Safely extract an int from a Map, returning fallback on error. */
  protected int intValue(Map<String, Object> map, String key, int fallback) {
    Object value = map == null ? null : map.get(key);
    if (value instanceof Number number) return number.intValue();
    try {
      return value == null ? fallback : Integer.parseInt(String.valueOf(value));
    } catch (NumberFormatException ex) {
      return fallback;
    }
  }

  /** Convert a numeric object to double, returning 0 for null/non-number. */
  protected double number(Object value) {
    if (value instanceof Number n) return n.doubleValue();
    if (value == null) return 0.0;
    try {
      return Double.parseDouble(String.valueOf(value));
    } catch (NumberFormatException ex) {
      return 0.0;
    }
  }

  /** Convert a numeric object to int, returning fallback for null/non-number. */
  protected int intValue(Object value, int fallback) {
    if (value == null) return fallback;
    if (value instanceof Number number) return number.intValue();
    try {
      return Integer.parseInt(String.valueOf(value));
    } catch (NumberFormatException ex) {
      return fallback;
    }
  }

  /** Return the string representation of a value, or "暂无数据" if null. */
  protected String value(Object value) {
    return value == null ? "暂无数据" : String.valueOf(value);
  }

  /** Safe cast to Map, returning empty map for null. */
  @SuppressWarnings("unchecked")
  protected Map<String, Object> nullSafe(Map<String, Object> map) {
    return map == null ? Map.of() : map;
  }

  /** Safe long extraction from an object. */
  protected long longValue(Object value) {
    return value instanceof Number number ? number.longValue() : 0L;
  }

  /** Safe double extraction from an object. */
  protected double doubleValue(Object value) {
    return value instanceof Number number ? number.doubleValue() : 0.0;
  }
}
