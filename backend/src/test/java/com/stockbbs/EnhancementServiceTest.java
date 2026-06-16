package com.stockbbs;

import com.stockbbs.controller.EnhancementController;
import com.stockbbs.service.EnhancementService;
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
class EnhancementServiceTest {

  @Mock private JdbcTemplate jdbcTemplate;
  @Mock private EnhancementService enhancementService;

  @Test
  void fallbackRun_shouldUsePrimarySourceBeforeFailThreshold() {
    when(jdbcTemplate.queryForList(contains("data_source_failover"), eq("MARKET_QUOTE")))
        .thenReturn(List.of(Map.of(
            "businessType", "MARKET_QUOTE",
            "primarySource", "sina_quote",
            "backupSource", "tencent_quote",
            "failThreshold", 3,
            "enabled", 1)));
    when(jdbcTemplate.queryForList(contains("data_source_config"), eq("sina_quote")))
        .thenReturn(List.of(Map.of("sourceCode", "sina_quote", "enabled", 1, "failCount", 0, "lastStatus", "SUCCESS")));
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    EnhancementServiceImpl service = new EnhancementServiceImpl(jdbcTemplate, null);

    Map<String, Object> result = service.runFallback("MARKET_QUOTE", "600519");

    assertEquals("sina_quote", result.get("selectedSource"));
    assertEquals("PRIMARY", result.get("routeType"));
  }

  @Test
  void fallbackRun_shouldUseBackupWhenPrimaryReachesFailThreshold() {
    when(jdbcTemplate.queryForList(contains("data_source_failover"), eq("MARKET_QUOTE")))
        .thenReturn(List.of(Map.of(
            "businessType", "MARKET_QUOTE",
            "primarySource", "eastmoney_quote",
            "backupSource", "sina_quote",
            "failThreshold", 2,
            "enabled", 1)));
    when(jdbcTemplate.queryForList(contains("data_source_config"), eq("eastmoney_quote")))
        .thenReturn(List.of(Map.of("sourceCode", "eastmoney_quote", "enabled", 1, "failCount", 2, "lastStatus", "FAIL")));
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    EnhancementServiceImpl service = new EnhancementServiceImpl(jdbcTemplate, null);

    Map<String, Object> result = service.runFallback("MARKET_QUOTE", "600519");

    assertEquals("sina_quote", result.get("selectedSource"));
    assertEquals("BACKUP", result.get("routeType"));
  }

  @Test
  void localEnhancementFunctions_shouldWorkWithSeededData() {
    when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(Map.of("key", "v")));
    when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of("key", "v")));
    lenient().when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    EnhancementServiceImpl service = new EnhancementServiceImpl(jdbcTemplate, null);

    assertNotNull(service.fallbackPlan("MARKET_QUOTE"));
    assertNotNull(service.sectors(20));
    assertNotNull(service.hotSectors(20));
    assertNotNull(service.capitalAbnormal(20));
    assertNotNull(service.lhbDaily(20));
    assertNotNull(service.limitUpToday(20));
    assertNotNull(service.latestEvents(20));
    assertNotNull(service.factorDefinitions(50));
    assertNotNull(service.strategies(20));
    assertNotNull(service.agentRunLogs(20));
    assertNotNull(service.searchTrends(20));
    assertNotNull(service.roles());
  }

  @Test
  void evaluateFactor_shouldWriteEvaluationLog() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    EnhancementServiceImpl service = new EnhancementServiceImpl(jdbcTemplate, null);

    Map<String, Object> result = service.evaluateFactor("total_score");

    assertEquals("SUCCESS", result.get("status"));
    verify(jdbcTemplate).update(contains("factor_evaluation_log"), eq("total_score"), eq("本地 MVP 因子评估完成"));
  }

  @Test
  void saveStrategy_shouldWriteStrategySaveLog() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    EnhancementServiceImpl service = new EnhancementServiceImpl(jdbcTemplate, null);

    Map<String, Object> result = service.saveStrategy(Map.of(
        "strategyCode", "S001",
        "strategyName", "强势策略",
        "ruleJson", "{}"));

    assertEquals("ACTIVE", result.get("status"));
    verify(jdbcTemplate).update(contains("strategy_save_log"), eq("S001"), eq("强势策略"), eq("策略保存完成并生成默认净值曲线"));
  }

  @Test
  void knowledgeQuery_shouldWriteQueryLog() {
    when(jdbcTemplate.queryForList(contains("knowledge_chunk"), eq("%AI%"), eq(20)))
        .thenReturn(List.of(Map.of("chunkCode", "C001"), Map.of("chunkCode", "C002")));
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    EnhancementServiceImpl service = new EnhancementServiceImpl(jdbcTemplate, null);

    List<Map<String, Object>> rows = service.knowledgeQuery("AI", 20);

    assertEquals(2, rows.size());
    verify(jdbcTemplate).update(contains("knowledge_query_log"), eq("AI"), eq(2), eq("知识库检索完成"));
  }

  @Test
  void enhancementController_shouldDelegateNineKeyEndpoints() {
    when(enhancementService.hotSectors(20)).thenReturn(List.of(Map.of("sectorName", "白酒")));
    when(enhancementService.capitalAbnormal(20)).thenReturn(List.of(Map.of("stockCode", "600519")));
    when(enhancementService.latestEvents(20)).thenReturn(List.of(Map.of("eventTitle", "事件")));
    when(enhancementService.factorDefinitions(50)).thenReturn(List.of(Map.of("factorCode", "ma5")));
    when(enhancementService.strategies(20)).thenReturn(List.of(Map.of("strategyName", "增强")));
    when(enhancementService.agentRunLogs(20)).thenReturn(List.of(Map.of("taskCode", "LOG")));
    when(enhancementService.searchTrends(20)).thenReturn(List.of(Map.of("keyword", "茅台")));
    when(enhancementService.roles()).thenReturn(List.of(Map.of("roleName", "管理员")));
    EnhancementController controller = new EnhancementController(enhancementService);

    assertEquals("白酒", controller.hotSectors(20).getBody().getData().get(0).get("sectorName"));
    assertEquals("600519", controller.capitalAbnormal(20).getBody().getData().get(0).get("stockCode"));
    assertEquals("事件", controller.latestEvents(20).getBody().getData().get(0).get("eventTitle"));
    assertEquals("ma5", controller.factorDefinitions(50).getBody().getData().get(0).get("factorCode"));
    assertEquals("增强", controller.strategies(20).getBody().getData().get(0).get("strategyName"));
    assertEquals("LOG", controller.agentRunLogs(20).getBody().getData().get(0).get("taskCode"));
    assertEquals("茅台", controller.searchTrends(20).getBody().getData().get(0).get("keyword"));
    assertEquals("管理员", controller.roles().getBody().getData().get(0).get("roleName"));
  }
}
