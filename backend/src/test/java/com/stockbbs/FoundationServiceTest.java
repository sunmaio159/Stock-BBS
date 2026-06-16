package com.stockbbs;

import com.stockbbs.controller.*;
import com.stockbbs.model.ApiResponse;
import com.stockbbs.service.FoundationService;
import com.stockbbs.service.MarketService;
import com.stockbbs.service.impl.FoundationServiceImpl;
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
class FoundationServiceTest {

  @Mock private JdbcTemplate jdbcTemplate;
  @Mock private MarketService marketService;
  @Mock private FoundationService foundationService;

  @Test
  void metadataTables_shouldPersistScannedSchemaWhenMetadataTableIsEmpty() {
    when(jdbcTemplate.queryForList(startsWith("SELECT table_name AS tableName"))).thenReturn(List.of());
    when(jdbcTemplate.queryForList(contains("information_schema.TABLES")))
        .thenReturn(List.of(Map.of("tableName", "stock_master", "tableComment", "股票主表")));
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    List<Map<String, Object>> result = service.metadataTables();

    assertEquals("stock_master", result.get(0).get("tableName"));
    verify(jdbcTemplate).update(contains("metadata_table"), eq("stock_master"), eq("股票主表"), anyString(), anyString(), anyString(), anyString(), anyString());
  }

  @Test
  void createRecalcTask_shouldGenerateFactorRanksWhenFactorRowsExist() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    Map<String, Object> result = service.createRecalcTask(Map.of("factorCode", "total_score", "targetCode", "600519"));

    assertEquals("FINISHED", result.get("status"));
    verify(jdbcTemplate).update(contains("factor_rank_daily"), eq("total_score"), eq("total_score"));
  }

  @Test
  void runBackup_shouldMarkExecutedWhenBackupCommandConfigured() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "mysqldump stock-bbs-db");

    Map<String, Object> result = service.runBackup();

    assertEquals("EXECUTED", result.get("status"));
    assertTrue(String.valueOf(result.get("message")).contains("mysqldump"));
  }

  @Test
  void metadataTable_shouldScanAndPersistColumnsWhenColumnMetadataIsEmpty() {
    when(jdbcTemplate.queryForList(contains("FROM metadata_table WHERE table_name = ?"), eq("stock_master")))
        .thenReturn(List.of(Map.of("tableName", "stock_master")));
    when(jdbcTemplate.queryForList(contains("FROM metadata_column WHERE table_name = ?"), eq("stock_master")))
        .thenReturn(List.of());
    when(jdbcTemplate.queryForList(contains("information_schema.COLUMNS"), eq("stock_master")))
        .thenReturn(List.of(Map.of("columnName", "stock_code", "columnComment", "股票代码", "dataType", "varchar", "unit", "", "enumCode", "")));
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    Map<String, Object> result = service.metadataTable("stock_master");

    List<?> columns = (List<?>) result.get("columns");
    assertEquals(1, columns.size());
    verify(jdbcTemplate).update(contains("metadata_column"), eq("stock_master"), eq("stock_code"), eq("股票代码"), eq("varchar"), eq(""), eq(""));
  }

  @Test
  void createBackfillTask_shouldMarkFailedAndWriteRetryLogWhenCollectorFails() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    when(marketService.collectKline(eq("600519"), eq(120))).thenReturn(Map.of("status", "FAILED", "message", "网络失败"));
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    Map<String, Object> result = service.createBackfillTask(Map.of("dataType", "MARKET_KLINE", "targetCode", "600519"));

    assertEquals("FAILED", result.get("status"));
    verify(jdbcTemplate).update(contains("SET status = ?"), eq("FAILED"), contains("网络失败"), anyString());
    verify(jdbcTemplate).update(contains("data_backfill_run_log"), anyString(), eq("FAILED"), contains("网络失败"));
  }

  @Test
  void runBackup_shouldReplaceBackupTemplateVariables() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "mysqldump stock_bbs > {file}");

    Map<String, Object> result = service.runBackup();

    assertEquals("EXECUTED", result.get("status"));
    assertFalse(String.valueOf(result.get("message")).contains("{file}"));
    verify(jdbcTemplate).update(contains("data_backup_execution_log"), anyString(), contains("mysqldump stock_bbs > ./backup/"), eq("EXECUTED"), anyString());
  }

  @Test
  void syncCalendar_shouldGenerateMonthWindow() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    Map<String, Object> result = service.syncCalendar();

    assertEquals("SUCCESS", result.get("status"));
    assertEquals(46, result.get("updated"));
    verify(jdbcTemplate, times(46)).update(contains("trade_calendar"), anyString(), anyString(), anyString(), anyString());
  }

  @Test
  void sources_shouldReturnConfiguredSources() {
    when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(Map.of("sourceCode", "sina_quote")));
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    List<Map<String, Object>> result = service.sources();

    assertEquals("sina_quote", result.get(0).get("sourceCode"));
  }

  @Test
  void testSource_shouldUpdateStatusAndWriteCallLog() {
    when(jdbcTemplate.queryForList(contains("WHERE id = ?"), eq(1L))).thenReturn(List.of(Map.of("sourceCode", "sina_quote", "sourceName", "新浪")));
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    Map<String, Object> result = service.testSource(1L);

    assertEquals("SUCCESS", result.get("status"));
    verify(jdbcTemplate).update(contains("source_api_call_log"), eq("sina_quote"));
  }

  @Test
  void calendarAndMetadata_shouldUseLocalTablesSafely() {
    when(jdbcTemplate.queryForList(contains("FROM trade_calendar"), any(Object[].class))).thenReturn(List.of(Map.of("tradeDate", "2026-06-13")));
    when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(Map.of("indicatorCode", "total_score")));
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    assertEquals("2026-06-13", service.tradeDays(30).get(0).get("tradeDate"));
    assertEquals("total_score", service.metadataIndicators().get(0).get("indicatorCode"));
  }

  @Test
  void backfillRecalcAndBackup_shouldCreateLocalRecords() {
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    when(marketService.collectKline(eq("600519"), eq(120))).thenReturn(Map.of("status", "SUCCESS"));
    FoundationServiceImpl service = new FoundationServiceImpl(jdbcTemplate, marketService, "");

    assertEquals("FINISHED", service.createBackfillTask(Map.of("dataType", "MARKET_KLINE", "targetCode", "600519")).get("status"));
    assertEquals("FINISHED", service.createRecalcTask(Map.of("factorCode", "total_score")).get("status"));
    assertEquals("RECORDED", service.runBackup().get("status"));
  }

  @Test
  void foundationControllers_shouldDelegate() {
    when(foundationService.sources()).thenReturn(List.of(Map.of("sourceCode", "eastmoney_guba")));
    when(foundationService.todayCalendar()).thenReturn(Map.of("tradeDay", 1));
    when(foundationService.metadataTables()).thenReturn(List.of(Map.of("tableName", "stock_master")));
    when(foundationService.createBackfillTask(anyMap())).thenReturn(Map.of("status", "FINISHED"));
    when(foundationService.agentTemplates(20)).thenReturn(List.of(Map.of("templateCode", "STOCK_DAILY_DEFAULT")));

    assertEquals("eastmoney_guba", new DataSourceController(foundationService).sources().getBody().getData().get(0).get("sourceCode"));
    assertEquals(1, new TradeCalendarController(foundationService).today().getBody().get("tradeDay"));
    assertEquals("stock_master", new MetadataController(foundationService).tables().getBody().getData().get(0).get("tableName"));
    assertEquals("FINISHED", new FoundationOpsController(foundationService).backfill(Map.of()).getBody().getData().get("status"));
    assertEquals("STOCK_DAILY_DEFAULT", new FoundationOpsController(foundationService).agentTemplates(20).getBody().getData().get(0).get("templateCode"));
  }
}
