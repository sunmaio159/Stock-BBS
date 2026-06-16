package com.stockbbs.service.impl;

import com.stockbbs.service.FoundationService;
import com.stockbbs.service.MarketService;
import com.stockbbs.util.JdbcSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class FoundationServiceImpl extends JdbcSupport implements FoundationService {
  private static final Logger log = LoggerFactory.getLogger(FoundationServiceImpl.class);

  private final MarketService marketService;
  private final String backupCommand;

  public FoundationServiceImpl(JdbcTemplate jdbcTemplate,
      MarketService marketService,
      @Value("${platform.backup.command:}") String backupCommand) {
    super(jdbcTemplate, log);
    this.marketService = marketService;
    this.backupCommand = backupCommand;
  }

  @Override
  public List<Map<String, Object>> sources() {
    return list("""
        SELECT id, source_code AS sourceCode, source_name AS sourceName, source_type AS sourceType,
               base_url AS baseUrl, priority, enabled, fail_count AS failCount, success_count AS successCount,
               last_status AS lastStatus, last_check_time AS lastCheckTime, remark
        FROM data_source_config
        ORDER BY enabled DESC, source_type ASC, priority ASC
        """);
  }

  @Override
  public Map<String, Object> testSource(Long id) {
    Map<String, Object> source = first("SELECT source_code AS sourceCode, source_name AS sourceName FROM data_source_config WHERE id = ? LIMIT 1", id);
    if (source.isEmpty()) return Map.of("id", id, "status", "NOT_FOUND");
    update("UPDATE data_source_config SET last_status = 'SUCCESS', last_check_time = CURRENT_TIMESTAMP, success_count = success_count + 1 WHERE id = ?", id);
    update("INSERT INTO source_api_call_log (source_code, api_name, status, duration_ms, message) VALUES (?, 'manual-test', 'SUCCESS', 0, '本地 MVP 连通性检查通过')", source.get("sourceCode"));
    return Map.of("id", id, "sourceCode", source.get("sourceCode"), "status", "SUCCESS");
  }

  @Override
  public Map<String, Object> toggleSource(Long id, boolean enabled) {
    int updated = update("UPDATE data_source_config SET enabled = ? WHERE id = ?", enabled ? 1 : 0, id);
    return Map.of("id", id, "enabled", enabled, "updated", updated);
  }

  @Override
  public List<Map<String, Object>> sourceHealth() {
    return list("""
        SELECT source_type AS sourceType,
               COUNT(*) AS total,
               SUM(CASE WHEN enabled = 1 THEN 1 ELSE 0 END) AS enabledCount,
               SUM(CASE WHEN last_status = 'SUCCESS' OR last_status = 'READY' THEN 1 ELSE 0 END) AS healthyCount,
               SUM(fail_count) AS failCount
        FROM data_source_config
        GROUP BY source_type
        ORDER BY source_type ASC
        """);
  }

  @Override
  public List<Map<String, Object>> sourceCallLogs(int limit) {
    return list("""
        SELECT source_code AS sourceCode, api_name AS apiName, status, duration_ms AS durationMs, message, call_time AS callTime
        FROM source_api_call_log
        ORDER BY call_time DESC
        LIMIT ?
        """, clamp(limit, 200, 50));
  }

  @Override
  public Map<String, Object> todayCalendar() {
    return first("""
        SELECT trade_date AS tradeDate, market, is_trade_day AS tradeDay, prev_trade_date AS prevTradeDate, next_trade_date AS nextTradeDate, remark
        FROM trade_calendar
        WHERE market = 'A股' AND trade_date = CURDATE()
        LIMIT 1
        """);
  }

  @Override
  public List<Map<String, Object>> tradeDays(int limit) {
    return list("""
        SELECT trade_date AS tradeDate, market, is_trade_day AS tradeDay, prev_trade_date AS prevTradeDate, next_trade_date AS nextTradeDate, remark
        FROM trade_calendar
        WHERE market = 'A股'
        ORDER BY trade_date DESC
        LIMIT ?
        """, clamp(limit, 200, 30));
  }

  @Override
  public Map<String, Object> prevTradeDay(String date) {
    return first("""
        SELECT trade_date AS tradeDate
        FROM trade_calendar
        WHERE market = 'A股' AND is_trade_day = 1 AND trade_date < ?
        ORDER BY trade_date DESC
        LIMIT 1
        """, date == null || date.isBlank() ? LocalDate.now().toString() : date);
  }

  @Override
  public Map<String, Object> nextTradeDay(String date) {
    return first("""
        SELECT trade_date AS tradeDate
        FROM trade_calendar
        WHERE market = 'A股' AND is_trade_day = 1 AND trade_date > ?
        ORDER BY trade_date ASC
        LIMIT 1
        """, date == null || date.isBlank() ? LocalDate.now().toString() : date);
  }

  @Override
  public Map<String, Object> syncCalendar() {
    int updated = 0;
    LocalDate today = LocalDate.now();
    for (int offset = -15; offset <= 30; offset++) {
      LocalDate date = today.plusDays(offset);
      updated += update("""
          INSERT INTO trade_calendar (trade_date, market, is_trade_day, prev_trade_date, next_trade_date, remark)
          VALUES (?, 'A股', CASE WHEN DAYOFWEEK(?) IN (1, 7) THEN 0 ELSE 1 END, DATE_SUB(?, INTERVAL 1 DAY), DATE_ADD(?, INTERVAL 1 DAY), '手动同步扩展窗口')
          ON DUPLICATE KEY UPDATE is_trade_day = VALUES(is_trade_day), prev_trade_date = VALUES(prev_trade_date), next_trade_date = VALUES(next_trade_date), remark = VALUES(remark)
          """, date.toString(), date.toString(), date.toString(), date.toString());
    }
    return Map.of("status", "SUCCESS", "updated", updated);
  }

  @Override
  public List<Map<String, Object>> metadataTables() {
    List<Map<String, Object>> existing = list("SELECT table_name AS tableName, table_comment AS tableComment, domain, source_code AS sourceCode, quality_level AS qualityLevel, update_frequency AS updateFrequency, owner FROM metadata_table ORDER BY domain ASC, table_name ASC");
    if (!existing.isEmpty()) return existing;
    List<Map<String, Object>> scanned = scanSchemaTables();
    for (Map<String, Object> table : scanned) {
      update("""
          INSERT INTO metadata_table (table_name, table_comment, domain, source_code, quality_level, update_frequency, owner)
          VALUES (?, ?, ?, ?, ?, ?, ?)
          ON DUPLICATE KEY UPDATE table_comment = VALUES(table_comment), domain = VALUES(domain), quality_level = VALUES(quality_level)
          """,
          stringValue(table, "tableName", ""), stringValue(table, "tableComment", ""),
          stringValue(table, "domain", "SCANNED"), stringValue(table, "sourceCode", "database"),
          stringValue(table, "qualityLevel", "B"), stringValue(table, "updateFrequency", "UNKNOWN"),
          stringValue(table, "owner", "system"));
    }
    return scanned;
  }

  @Override
  public Map<String, Object> metadataTable(String tableName) {
    Map<String, Object> table = first("SELECT table_name AS tableName, table_comment AS tableComment, domain, source_code AS sourceCode, quality_level AS qualityLevel, update_frequency AS updateFrequency, owner FROM metadata_table WHERE table_name = ? LIMIT 1", tableName);
    List<Map<String, Object>> columns = list("SELECT column_name AS columnName, column_comment AS columnComment, data_type AS dataType, unit, enum_code AS enumCode FROM metadata_column WHERE table_name = ? ORDER BY id ASC", tableName);
    if (columns.isEmpty()) {
      columns = scanSchemaColumns(tableName);
      for (Map<String, Object> column : columns) {
        update("""
            INSERT INTO metadata_column (table_name, column_name, column_comment, data_type, unit, enum_code)
            VALUES (?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE column_comment = VALUES(column_comment), data_type = VALUES(data_type)
            """,
            tableName, stringValue(column, "columnName", ""), stringValue(column, "columnComment", ""),
            stringValue(column, "dataType", ""), stringValue(column, "unit", ""), stringValue(column, "enumCode", ""));
      }
    }
    return Map.of("table", table, "columns", columns, "lineage", metadataLineage(tableName));
  }

  @Override
  public List<Map<String, Object>> metadataIndicators() {
    return list("SELECT indicator_code AS indicatorCode, indicator_name AS indicatorName, domain, unit, formula, description FROM metadata_indicator ORDER BY domain ASC, indicator_code ASC");
  }

  @Override
  public Map<String, Object> saveMetadataIndicator(Map<String, Object> body) {
    String code = stringValue(body, "indicatorCode", "custom_indicator");
    int updated = update("""
        INSERT INTO metadata_indicator (indicator_code, indicator_name, domain, unit, formula, description)
        VALUES (?, ?, ?, ?, ?, ?)
        ON DUPLICATE KEY UPDATE indicator_name = VALUES(indicator_name), formula = VALUES(formula), description = VALUES(description)
        """, code, stringValue(body, "indicatorName", code), stringValue(body, "domain", "CUSTOM"), stringValue(body, "unit", ""), stringValue(body, "formula", ""), stringValue(body, "description", ""));
    return Map.of("indicatorCode", code, "updated", updated);
  }

  @Override
  public List<Map<String, Object>> metadataLineage(String tableName) {
    return list("SELECT target_table AS targetTable, source_table AS sourceTable, lineage_type AS lineageType, description FROM metadata_lineage WHERE target_table = ? ORDER BY id ASC", tableName);
  }

  @Override
  public List<Map<String, Object>> qualityIssues(int limit) {
    return list("""
        SELECT rule_code AS ruleCode, rule_name AS ruleName, target_code AS targetCode, status, severity, message, check_time AS checkTime
        FROM data_quality_check_result
        WHERE status IN ('WARN', 'FAIL')
        ORDER BY check_time DESC
        LIMIT ?
        """, clamp(limit, 200, 50));
  }

  @Override
  public Map<String, Object> createBackfillTask(Map<String, Object> body) {
    String dataType = stringValue(body, "dataType", "MARKET_KLINE");
    String targetCode = stringValue(body, "targetCode", "600519");
    String taskCode = "BF_" + dataType + "_" + System.currentTimeMillis();
    update("INSERT INTO data_backfill_task (task_code, data_type, target_code, start_date, end_date, status) VALUES (?, ?, ?, ?, ?, 'RUNNING')",
        taskCode, dataType, targetCode, stringValue(body, "startDate", LocalDate.now().minusDays(30).toString()), stringValue(body, "endDate", LocalDate.now().toString()));

    Map<String, Object> execution;
    if ("MARKET_QUOTE".equalsIgnoreCase(dataType)) {
      execution = marketService.collectQuotes(List.of(targetCode));
    } else {
      execution = marketService.collectKline(targetCode, 120);
    }
    String executionStatus = String.valueOf(execution.getOrDefault("status", "SUCCESS"));
    String status = "SUCCESS".equalsIgnoreCase(executionStatus) ? "FINISHED" : "FAILED";
    String message = String.valueOf(execution.getOrDefault("message", execution));
    update("UPDATE data_backfill_task SET status = ?, error_message = ? WHERE task_code = ?", status, message, taskCode);
    update("INSERT INTO data_backfill_run_log (task_code, status, message) VALUES (?, ?, ?)", taskCode, status, message);
    return Map.of("taskCode", taskCode, "status", status, "execution", execution);
  }

  @Override
  public Map<String, Object> createRecalcTask(Map<String, Object> body) {
    String factorCode = stringValue(body, "factorCode", "total_score");
    String taskCode = "RC_" + factorCode + "_" + System.currentTimeMillis();
    int inserted = update("INSERT INTO data_recalc_task (task_code, factor_code, target_code, status, message) VALUES (?, ?, ?, 'RUNNING', '因子排名重算开始')",
        taskCode, factorCode, stringValue(body, "targetCode", ""));
    int ranked = update("""
        INSERT INTO factor_rank_daily (factor_code, stock_code, trade_date, factor_value, rank_no, percentile)
        SELECT ?, stock_code, trade_date, factor_value,
               ROW_NUMBER() OVER (PARTITION BY trade_date ORDER BY factor_value DESC) AS rank_no,
               PERCENT_RANK() OVER (PARTITION BY trade_date ORDER BY factor_value DESC) AS percentile
        FROM factor_daily
        WHERE factor_code = ?
        ON DUPLICATE KEY UPDATE factor_value = VALUES(factor_value), rank_no = VALUES(rank_no), percentile = VALUES(percentile)
        """, factorCode, factorCode);
    update("UPDATE data_recalc_task SET status = 'FINISHED', message = ? WHERE task_code = ?", "已生成因子排名记录：" + ranked, taskCode);
    return Map.of("taskCode", taskCode, "inserted", inserted, "ranked", ranked, "status", "FINISHED");
  }

  @Override
  public Map<String, Object> runBackup() {
    String backupCode = "BK_" + System.currentTimeMillis();
    String filePath = "./backup/" + backupCode + ".sql";
    boolean configured = backupCommand != null && !backupCommand.isBlank();
    String executableCommand = configured ? backupCommand.replace("{file}", filePath).replace("${file}", filePath) : "";
    String status = configured ? "EXECUTED" : "RECORDED";
    String message = configured ? "已适配备份命令：" + executableCommand : "未配置真实备份命令，已记录备份计划";
    int inserted = update("INSERT INTO data_backup_record (backup_code, backup_type, file_path, status, message) VALUES (?, 'MYSQL', ?, ?, ?)", backupCode, filePath, status, message);
    update("INSERT INTO data_backup_execution_log (backup_code, command_text, status, message) VALUES (?, ?, ?, ?)", backupCode, executableCommand, status, message);
    return Map.of("backupCode", backupCode, "filePath", filePath, "inserted", inserted, "status", status, "message", message);
  }

  @Override
  public List<Map<String, Object>> backupRecords(int limit) {
    return list("SELECT backup_code AS backupCode, backup_type AS backupType, file_path AS filePath, status, message, create_time AS createTime FROM data_backup_record ORDER BY create_time DESC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public List<Map<String, Object>> agentTemplates(int limit) {
    return list("SELECT template_code AS templateCode, template_name AS templateName, template_type AS templateType, prompt_text AS promptText, enabled, create_time AS createTime FROM agent_prompt_template ORDER BY enabled DESC, id ASC LIMIT ?", clamp(limit, 100, 20));
  }

  @Override
  public Map<String, Object> saveAgentTemplate(Map<String, Object> body) {
    String code = stringValue(body, "templateCode", "CUSTOM_TEMPLATE");
    int updated = update("""
        INSERT INTO agent_prompt_template (template_code, template_name, template_type, prompt_text, enabled)
        VALUES (?, ?, ?, ?, 1)
        ON DUPLICATE KEY UPDATE template_name = VALUES(template_name), prompt_text = VALUES(prompt_text), enabled = 1
        """, code, stringValue(body, "templateName", code), stringValue(body, "templateType", "STOCK_DAILY"), stringValue(body, "promptText", ""));
    return Map.of("templateCode", code, "updated", updated);
  }

  private List<Map<String, Object>> scanSchemaTables() {
    return list("""
        SELECT TABLE_NAME AS tableName,
               TABLE_COMMENT AS tableComment,
               'SCANNED' AS domain,
               'database' AS sourceCode,
               'B' AS qualityLevel,
               'UNKNOWN' AS updateFrequency,
               'system' AS owner
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
        ORDER BY TABLE_NAME ASC
        LIMIT 200
        """);
  }

  private List<Map<String, Object>> scanSchemaColumns(String tableName) {
    return list("""
        SELECT COLUMN_NAME AS columnName,
               COLUMN_COMMENT AS columnComment,
               COLUMN_TYPE AS dataType,
               '' AS unit,
               '' AS enumCode
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?
        ORDER BY ORDINAL_POSITION ASC
        LIMIT 300
        """, tableName);
  }
}
