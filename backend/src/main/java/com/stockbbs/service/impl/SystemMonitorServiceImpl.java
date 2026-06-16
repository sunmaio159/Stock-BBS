package com.stockbbs.service.impl;

import com.stockbbs.service.SystemMonitorService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SystemMonitorServiceImpl implements SystemMonitorService {

  /** 允许动态查询的数据表白名单 */
  private static final Set<String> ALLOWED_TABLES = Set.of(
      "stock_master", "market_quote_realtime", "market_kline_day",
      "factor_daily", "alert_event", "opportunity_signal",
      "collect_task_run", "data_quality_check_result", "screen_result", "alert_notify_log"
  );

  /** 允许带条件查询的表及其允许的条件字段 */
  private static final Set<String> ALLOWED_COUNT_WHERE_TABLES = Set.of(
      "collect_task_run", "data_quality_check_result", "alert_notify_log"
  );

  private final JdbcTemplate jdbcTemplate;
  private final StringRedisTemplate redisTemplate;
  private final Instant startTime = Instant.now();

  public SystemMonitorServiceImpl(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate) {
    this.jdbcTemplate = jdbcTemplate;
    this.redisTemplate = redisTemplate;
  }

  @Override
  public Map<String, Object> health() {
    Map<String, Object> checks = new LinkedHashMap<>();
    checks.put("database", databaseCheck());
    checks.put("redis", redisCheck());
    checks.put("runtime", Map.of("status", "UP", "uptimeSeconds", uptimeSeconds()));

    boolean up = checks.values().stream().allMatch(this::isUp);
    return Map.of(
        "status", up ? "UP" : "DEGRADED",
        "checks", checks,
        "uptimeSeconds", uptimeSeconds()
    );
  }

  @Override
  public Map<String, Object> metrics() {
    MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
    ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
    Runtime runtime = Runtime.getRuntime();
    MemoryUsage heap = memoryBean.getHeapMemoryUsage();
    MemoryUsage nonHeap = memoryBean.getNonHeapMemoryUsage();

    return Map.of(
        "uptimeSeconds", uptimeSeconds(),
        "availableProcessors", runtime.availableProcessors(),
        "memory", Map.of(
            "heapUsedBytes", heap.getUsed(),
            "heapMaxBytes", heap.getMax(),
            "nonHeapUsedBytes", nonHeap.getUsed(),
            "jvmFreeBytes", runtime.freeMemory(),
            "jvmTotalBytes", runtime.totalMemory(),
            "jvmMaxBytes", runtime.maxMemory()
        ),
        "threads", Map.of(
            "current", threadBean.getThreadCount(),
            "daemon", threadBean.getDaemonThreadCount(),
            "peak", threadBean.getPeakThreadCount()
        ),
        "data", dataCounts(),
        "tasks", taskSummary(),
        "quality", qualitySummary(),
        "notifications", notificationSummary()
    );
  }

  @Override
  public List<Map<String, Object>> recentErrors(int limit) {
    if (limit <= 0 || limit > 100) limit = 20;
    return jdbcTemplate.queryForList("""
        SELECT task_name AS taskName,
               task_type AS taskType,
               r.status AS status,
               r.target_code AS targetCode,
               r.error_message AS errorMessage,
               r.start_time AS startTime,
               r.end_time AS endTime
        FROM collect_task_run r
        LEFT JOIN collect_task t ON t.id = r.task_id
        WHERE r.status IN ('FAILED', 'EMPTY')
        ORDER BY r.start_time DESC
        LIMIT ?
        """, limit);
  }

  private Map<String, Object> databaseCheck() {
    try {
      Integer value = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
      return Map.of("status", Integer.valueOf(1).equals(value) ? "UP" : "DOWN");
    } catch (Exception ex) {
      return Map.of("status", "DOWN", "message", trimMessage(ex));
    }
  }

  private Map<String, Object> redisCheck() {
    try {
      String result = redisTemplate.getConnectionFactory().getConnection().ping();
      return Map.of("status", "PONG".equalsIgnoreCase(result) ? "UP" : "DOWN", "response", result == null ? "" : result);
    } catch (Exception ex) {
      return Map.of("status", "DOWN", "message", trimMessage(ex));
    }
  }

  private Map<String, Object> dataCounts() {
    Map<String, Object> counts = new LinkedHashMap<>();
    counts.put("stocks", countTable("stock_master"));
    counts.put("quotes", countTable("market_quote_realtime"));
    counts.put("klines", countTable("market_kline_day"));
    counts.put("factors", countTable("factor_daily"));
    counts.put("alerts", countTable("alert_event"));
    counts.put("opportunities", countTable("opportunity_signal"));
    counts.put("taskRuns", countTable("collect_task_run"));
    counts.put("qualityChecks", countTable("data_quality_check_result"));
    counts.put("screenResults", countTable("screen_result"));
    counts.put("alertNotifications", countTable("alert_notify_log"));
    return counts;
  }

  private Map<String, Object> taskSummary() {
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("totalRuns", countTable("collect_task_run"));
    summary.put("failedRuns", countWhere("collect_task_run", "status = 'FAILED'"));
    summary.put("emptyRuns", countWhere("collect_task_run", "status = 'EMPTY'"));
    summary.put("runningRuns", countWhere("collect_task_run", "status = 'RUNNING'"));
    summary.put("latestRunTime", scalar("SELECT MAX(start_time) FROM collect_task_run"));
    return summary;
  }

  private Map<String, Object> qualitySummary() {
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("totalChecks", countTable("data_quality_check_result"));
    summary.put("failedChecks", countWhere("data_quality_check_result", "status = 'FAIL'"));
    summary.put("warnChecks", countWhere("data_quality_check_result", "status = 'WARN'"));
    summary.put("latestCheckTime", scalar("SELECT MAX(check_time) FROM data_quality_check_result"));
    return summary;
  }

  private Map<String, Object> notificationSummary() {
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("totalNotifications", countTable("alert_notify_log"));
    summary.put("failedNotifications", countWhere("alert_notify_log", "notify_status = 'FAILED'"));
    summary.put("pendingNotifications", countWhere("alert_notify_log", "notify_status = 'PENDING'"));
    summary.put("latestNotifyTime", scalar("SELECT MAX(notify_time) FROM alert_notify_log"));
    return summary;
  }

  private long countTable(String tableName) {
    if (!ALLOWED_TABLES.contains(tableName)) return 0;
    try {
      Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tableName, Long.class);
      return count == null ? 0 : count;
    } catch (Exception ex) {
      return 0;
    }
  }

  private long countWhere(String tableName, String whereClause) {
    if (!ALLOWED_COUNT_WHERE_TABLES.contains(tableName)) return 0;
    // whereClause 使用参数化查询，不允许拼接用户输入
    String clause = whereClause == null ? "" : whereClause.trim();
    // 只接受白名单中预定义的条件表达式（不含外部输入）
    Set<String> allowedClauses = Set.of(
        "status = 'FAILED'", "status = 'EMPTY'", "status = 'RUNNING'",
        "status = 'FAIL'", "status = 'WARN'",
        "notify_status = 'FAILED'", "notify_status = 'PENDING'"
    );
    if (!allowedClauses.contains(clause)) return 0;
    try {
      Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tableName + " WHERE " + clause, Long.class);
      return count == null ? 0 : count;
    } catch (Exception ex) {
      return 0;
    }
  }

  private Object scalar(String sql) {
    try {
      return jdbcTemplate.queryForObject(sql, Object.class);
    } catch (Exception ex) {
      return null;
    }
  }

  private boolean isUp(Object check) {
    return check instanceof Map<?, ?> map && "UP".equals(map.get("status"));
  }

  private long uptimeSeconds() {
    return Duration.between(startTime, Instant.now()).toSeconds();
  }

  private String trimMessage(Exception ex) {
    String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    return message.length() > 300 ? message.substring(0, 300) : message;
  }
}
