package com.stockbbs;

import com.stockbbs.mapper.AlertRuleMapper;
import com.stockbbs.mapper.CollectTaskMapper;
import com.stockbbs.mapper.DataQualityMapper;
import com.stockbbs.model.AlertRule;
import com.stockbbs.model.CollectTask;
import com.stockbbs.service.impl.AlertRuleServiceImpl;
import com.stockbbs.service.impl.DataQualityServiceImpl;
import com.stockbbs.service.impl.EnhancementServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlatformAuditLogTest {

  @Mock private DataQualityMapper dataQualityMapper;
  @Mock private CollectTaskMapper collectTaskMapper;
  @Mock private AlertRuleMapper alertRuleMapper;
  @Mock private JdbcTemplate jdbcTemplate;

  @Test
  void dataQualityRun_shouldWriteAuditLog() {
    CollectTask task = new CollectTask();
    task.setId(9L);
    when(collectTaskMapper.findByTaskType("DATA_QUALITY")).thenReturn(task);
    when(dataQualityMapper.findEnabledRules()).thenReturn(List.of(Map.of(
        "ruleCode", "MARKET_QUOTE_MISSING",
        "ruleName", "行情缺失",
        "ruleType", "MARKET",
        "severity", "WARN")));
    when(dataQualityMapper.findMonitorCodes()).thenReturn(List.of("600519"));
    when(dataQualityMapper.countQuotes("600519")).thenReturn(1);
    when(dataQualityMapper.findLatestTaskRuns()).thenReturn(List.of());
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    DataQualityServiceImpl service = new DataQualityServiceImpl(dataQualityMapper, collectTaskMapper, jdbcTemplate);

    Map<String, Object> result = service.runChecks();

    assertEquals("SUCCESS", result.get("status"));
    verify(jdbcTemplate).update(contains("data_quality_run_audit"), isNull(), eq("SUCCESS"), eq(1), eq(1), eq(0), eq(0), eq("数据质量检查完成"));
  }

  @Test
  void alertRuleToggle_shouldWriteOperationLog() {
    AlertRule rule = new AlertRule();
    rule.setId(3L);
    rule.setEnabled(1);
    when(alertRuleMapper.findAll()).thenReturn(List.of(rule));
    when(alertRuleMapper.findConditionsByRuleIds(List.of(3L))).thenReturn(List.of());
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    AlertRuleServiceImpl service = new AlertRuleServiceImpl(alertRuleMapper, jdbcTemplate);

    AlertRule result = service.toggleRule(3L, true);

    assertNotNull(result);
    verify(alertRuleMapper).toggle(3L, 1);
    verify(jdbcTemplate).update(contains("alert_rule_operation_log"), eq(3L), eq("TOGGLE"), eq(1), eq("SUCCESS"), eq("告警规则启停完成"));
  }

  @Test
  void rebuildSearch_shouldWriteRebuildLog() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    EnhancementServiceImpl service = new EnhancementServiceImpl(jdbcTemplate, null);

    Map<String, Object> result = service.rebuildSearch();

    assertEquals("SUCCESS", result.get("status"));
    verify(jdbcTemplate).update(contains("search_rebuild_log"), startsWith("DOC_REBUILD_"), eq(1), eq("搜索索引重建完成"));
  }
}
