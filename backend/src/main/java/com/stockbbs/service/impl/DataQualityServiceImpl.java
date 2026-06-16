package com.stockbbs.service.impl;

import com.stockbbs.mapper.CollectTaskMapper;
import com.stockbbs.mapper.DataQualityMapper;
import com.stockbbs.model.CollectTask;
import com.stockbbs.model.CollectTaskRun;
import com.stockbbs.model.DataQualityCheckResult;
import com.stockbbs.service.DataQualityService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DataQualityServiceImpl implements DataQualityService {
  private static final String TASK_DATA_QUALITY = "DATA_QUALITY";

  private final DataQualityMapper dataQualityMapper;
  private final CollectTaskMapper collectTaskMapper;
  private final JdbcTemplate jdbcTemplate;

  public DataQualityServiceImpl(DataQualityMapper dataQualityMapper, CollectTaskMapper collectTaskMapper, JdbcTemplate jdbcTemplate) {
    this.dataQualityMapper = dataQualityMapper;
    this.collectTaskMapper = collectTaskMapper;
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public Map<String, Object> runChecks() {
    LocalDateTime checkTime = LocalDateTime.now();
    Map<String, Map<String, Object>> rules = dataQualityMapper.findEnabledRules().stream()
        .collect(Collectors.toMap(rule -> stringValue(rule, "ruleCode"), Function.identity(), (a, b) -> a, LinkedHashMap::new));
    CollectTask task = collectTaskMapper.findByTaskType(TASK_DATA_QUALITY);
    CollectTaskRun run = startRun(task == null ? null : task.getId());
    List<DataQualityCheckResult> results = new ArrayList<>();

    try {
      List<String> codes = dataQualityMapper.findMonitorCodes();
      for (String code : codes) {
        checkMarketQuote(rules, code, checkTime, results);
        checkKlines(rules, code, checkTime, results);
        checkFactors(rules, code, checkTime, results);
      }
      checkCollectTasks(rules, checkTime, results);
      for (DataQualityCheckResult result : results) {
        dataQualityMapper.insertResult(result);
      }
      Map<String, Long> counts = results.stream().collect(Collectors.groupingBy(DataQualityCheckResult::getStatus, Collectors.counting()));
      finishRun(run, results.isEmpty() ? "EMPTY" : "SUCCESS", results.size(), null);
      auditRun(run, results.size(), counts, "数据质量检查完成");
      return Map.of(
          "checked", results.size(),
          "pass", counts.getOrDefault("PASS", 0L),
          "warn", counts.getOrDefault("WARN", 0L),
          "fail", counts.getOrDefault("FAIL", 0L),
          "status", run.getStatus());
    } catch (Exception ex) {
      finishRun(run, "FAILED", 0, trimMessage(ex));
      auditRun(run, 0, Map.of(), trimMessage(ex));
      throw new IllegalStateException("数据质量检查失败：" + trimMessage(ex), ex);
    }
  }

  @Override
  public List<DataQualityCheckResult> getRecentResults(String status, int limit) {
    if (limit <= 0 || limit > 500) limit = 100;
    return dataQualityMapper.findRecentResults(status, limit);
  }

  @Override
  public List<Map<String, Object>> getSummary() {
    return dataQualityMapper.findSummary();
  }

  private void checkMarketQuote(Map<String, Map<String, Object>> rules, String code, LocalDateTime checkTime, List<DataQualityCheckResult> results) {
    Map<String, Object> rule = rules.get("MARKET_QUOTE_MISSING");
    if (rule == null) return;
    int count = dataQualityMapper.countQuotes(code);
    results.add(result(rule, "STOCK", code, count > 0 ? "PASS" : "WARN",
        count > 0 ? "已有实时行情快照" : "缺少实时行情快照，请先运行行情采集", checkTime));
  }

  private void checkKlines(Map<String, Map<String, Object>> rules, String code, LocalDateTime checkTime, List<DataQualityCheckResult> results) {
    Map<String, Object> rule = rules.get("MARKET_KLINE_INSUFFICIENT");
    if (rule == null) return;
    int count = dataQualityMapper.countKlines(code);
    results.add(result(rule, "STOCK", code, count >= 20 ? "PASS" : "WARN",
        count >= 20 ? "日K数量满足基础指标计算" : "日K数量不足20条，当前 " + count + " 条", checkTime));
  }

  private void checkFactors(Map<String, Map<String, Object>> rules, String code, LocalDateTime checkTime, List<DataQualityCheckResult> results) {
    Map<String, Object> rule = rules.get("FACTOR_DAILY_MISSING");
    if (rule == null) return;
    int klineCount = dataQualityMapper.countKlines(code);
    int factorCount = dataQualityMapper.countFactors(code);
    String status = klineCount == 0 || factorCount > 0 ? "PASS" : "WARN";
    String message = klineCount == 0 ? "暂无日K，跳过因子检查" : factorCount > 0 ? "已有日频因子" : "有日K但缺少因子，请运行每日技术因子计算";
    results.add(result(rule, "STOCK", code, status, message, checkTime));
  }

  private void checkCollectTasks(Map<String, Map<String, Object>> rules, LocalDateTime checkTime, List<DataQualityCheckResult> results) {
    Map<String, Object> failedRule = rules.get("COLLECT_TASK_FAILED");
    Map<String, Object> emptyRule = rules.get("COLLECT_TASK_EMPTY");
    for (Map<String, Object> taskRun : dataQualityMapper.findLatestTaskRuns()) {
      String status = stringValue(taskRun, "status");
      String taskName = stringValue(taskRun, "taskName");
      String taskType = stringValue(taskRun, "taskType");
      if ("FAILED".equals(status) && failedRule != null) {
        results.add(result(failedRule, "TASK", taskType, "FAIL", taskName + " 最近运行失败：" + stringValue(taskRun, "errorMessage"), checkTime));
      } else if ("EMPTY".equals(status) && emptyRule != null) {
        results.add(result(emptyRule, "TASK", taskType, "WARN", taskName + " 最近运行为空，请检查数据源或目标代码", checkTime));
      }
    }
  }

  private DataQualityCheckResult result(Map<String, Object> rule, String targetType, String targetCode,
      String status, String message, LocalDateTime checkTime) {
    DataQualityCheckResult result = new DataQualityCheckResult();
    result.setRuleCode(stringValue(rule, "ruleCode"));
    result.setRuleName(stringValue(rule, "ruleName"));
    result.setRuleType(stringValue(rule, "ruleType"));
    result.setSeverity(stringValue(rule, "severity"));
    result.setTargetType(targetType);
    result.setTargetCode(targetCode);
    result.setStatus(status);
    result.setMessage(message);
    result.setCheckTime(checkTime);
    return result;
  }

  private CollectTaskRun startRun(Long taskId) {
    CollectTaskRun run = new CollectTaskRun();
    run.setTaskId(taskId == null ? 0L : taskId);
    run.setStatus("RUNNING");
    run.setTargetCode("ALL");
    run.setStartTime(LocalDateTime.now());
    run.setSuccessCount(0);
    if (taskId != null) collectTaskMapper.insertRun(run);
    return run;
  }

  private void finishRun(CollectTaskRun run, String status, int successCount, String errorMessage) {
    run.setStatus(status);
    run.setEndTime(LocalDateTime.now());
    run.setDurationMs(Duration.between(run.getStartTime(), run.getEndTime()).toMillis());
    run.setSuccessCount(successCount);
    run.setErrorMessage(errorMessage);
    if (run.getId() != null) collectTaskMapper.updateRun(run);
  }

  private void auditRun(CollectTaskRun run, int checkedCount, Map<String, Long> counts, String message) {
    try {
      jdbcTemplate.update("INSERT INTO data_quality_run_audit (run_id, status, checked_count, pass_count, warn_count, fail_count, message) VALUES (?, ?, ?, ?, ?, ?, ?)",
          run.getId(), run.getStatus(), checkedCount,
          counts.getOrDefault("PASS", 0L).intValue(), counts.getOrDefault("WARN", 0L).intValue(), counts.getOrDefault("FAIL", 0L).intValue(), message);
    } catch (Exception ignored) {
    }
  }

  private String stringValue(Map<String, Object> map, String key) {
    Object value = map == null ? null : map.get(key);
    return value == null ? "" : String.valueOf(value);
  }

  private String trimMessage(Exception ex) {
    String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    return message.length() > 900 ? message.substring(0, 900) : message;
  }
}
