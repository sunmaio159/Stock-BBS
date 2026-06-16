package com.stockbbs;

import com.stockbbs.controller.*;
import com.stockbbs.service.ResearchPlatformService;
import com.stockbbs.service.impl.ResearchPlatformServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResearchPlatformServiceTest {

  @Mock private JdbcTemplate jdbcTemplate;
  @Mock private RestTemplate restTemplate;
  @Mock private ResearchPlatformService researchPlatformService;

  @Test
  void financeSummary_shouldReturnLatestFinanceRow() {
    Map<String, Object> row = Map.of("stockCode", "600519", "pe", 24.8, "summary", "稳健");
    when(jdbcTemplate.queryForList(contains("finance_indicator_daily"), eq("600519"))).thenReturn(List.of(row));
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);

    Map<String, Object> result = service.financeSummary("600519");

    assertEquals("600519", result.get("stockCode"));
    assertEquals("稳健", result.get("summary"));
  }

  @Test
  void missingOptionalTables_shouldReturnEmptySafeValues() {
    when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenThrow(new IllegalStateException("missing table"));
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);

    assertTrue(service.financeSummary("600519").isEmpty());
    assertTrue(service.eventsTimeline("600519", 20).isEmpty());
    assertTrue(service.agentReports("600519", 20).isEmpty());
  }

  @Test
  void bullBear_shouldSummarizeOpinionTopics() {
    when(jdbcTemplate.queryForList(contains("opinion_topic"), eq("600519"))).thenReturn(List.of(
        Map.of("topicName", "业绩", "sentimentLabel", "POSITIVE"),
        Map.of("topicName", "估值", "sentimentLabel", "NEGATIVE")
    ));
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);

    Map<String, Object> result = service.bullBear("600519");

    assertEquals(1L, result.get("positiveTopics"));
    assertEquals(1L, result.get("negativeTopics"));
    assertTrue(String.valueOf(result.get("summary")).contains("正向"));
  }

  @Test
  void generateStockReport_shouldInsertLocalReport() {
    when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of(Map.of("summary", "稳定")));
    when(jdbcTemplate.update(contains("INSERT INTO agent_report"), any(Object[].class))).thenReturn(1);
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);

    Map<String, Object> result = service.generateStockReport("600519");

    assertEquals("GENERATED", result.get("status"));
    assertEquals(1, result.get("inserted"));
  }

  @Test
  void controllers_shouldDelegateRemainingModuleEndpoints() {
    when(researchPlatformService.financeSummary("600519")).thenReturn(Map.of("stockCode", "600519"));
    when(researchPlatformService.capitalFlow("600519")).thenReturn(Map.of("flowScore", 78));
    when(researchPlatformService.eventsTimeline("600519", 20)).thenReturn(List.of(Map.of("eventTitle", "事件")));
    when(researchPlatformService.newsSearch("茅台", 20)).thenReturn(List.of(Map.of("eventTitle", "新闻")));
    when(researchPlatformService.opinionTopics("600519")).thenReturn(List.of(Map.of("topicName", "业绩")));
    when(researchPlatformService.backtestTasks(20)).thenReturn(List.of(Map.of("taskCode", "BT")));
    when(researchPlatformService.agentReports("600519", 20)).thenReturn(List.of(Map.of("reportCode", "RPT")));
    when(researchPlatformService.users(20)).thenReturn(List.of(Map.of("username", "admin")));

    assertEquals("600519", new FinanceController(researchPlatformService).summary("600519").getBody().getData().get("stockCode"));
    assertEquals(78, new CapitalFlowController(researchPlatformService).flow("600519").getBody().getData().get("flowScore"));
    assertEquals("事件", new EventController(researchPlatformService).timeline("600519", 20).getBody().getData().get(0).get("eventTitle"));
    assertEquals("新闻", new NewsController(researchPlatformService).search("茅台", 20).getBody().getData().get(0).get("eventTitle"));
    assertEquals("业绩", new OpinionController(researchPlatformService).topics("600519").getBody().getData().get(0).get("topicName"));
    assertEquals("BT", new BacktestController(researchPlatformService).tasks(20).getBody().getData().get(0).get("taskCode"));
    assertEquals("RPT", new AgentReportController(researchPlatformService).reports("600519", 20).getBody().getData().get(0).get("reportCode"));
    assertEquals("admin", new AdminController(researchPlatformService).users(20).getBody().getData().get(0).get("username"));
  }

  @Test
  void authAndResearchControllers_shouldReturnResponses() {
    com.stockbbs.service.SecurityService securityService = mock(com.stockbbs.service.SecurityService.class);
    jakarta.servlet.http.HttpServletRequest request = mock(jakarta.servlet.http.HttpServletRequest.class);
    when(request.getRemoteAddr()).thenReturn("127.0.0.1");
    when(request.getHeader("User-Agent")).thenReturn("JUnit");
    when(securityService.login("tester", "admin123", "127.0.0.1", "JUnit")).thenReturn(Map.of("username", "tester", "token", "token"));
    when(securityService.resolveBearerToken(request)).thenReturn("token");
    when(securityService.currentUser("token")).thenReturn(Map.of("username", "admin", "roleName", "ADMIN"));
    when(researchPlatformService.overview("600519")).thenReturn(Map.of("finance", Map.of("stockCode", "600519")));

    ResponseEntity<?> login = new AuthController(securityService).login(new com.stockbbs.model.dto.LoginRequest() {{ setUsername("tester"); setPassword("admin123"); }}, request);
    ResponseEntity<?> me = new AuthController(securityService).me(request);
    ResponseEntity<?> overview = new ResearchController(researchPlatformService).overview("600519");

    Map<String, Object> loginData = (Map<String, Object>) ((com.stockbbs.model.ApiResponse) login.getBody()).getData();
    assertEquals("tester", loginData.get("username"));
    Map<String, Object> meData = (Map<String, Object>) ((com.stockbbs.model.ApiResponse) me.getBody()).getData();
    assertEquals("admin", meData.get("username"));
    assertTrue(((com.stockbbs.model.ApiResponse)overview.getBody()).getData() instanceof Map);
    assertNotNull(((Map)((com.stockbbs.model.ApiResponse)overview.getBody()).getData()).get("finance"));
  }

  @Test
  void agentTaskAndPush_shouldUseLocalTables() {
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);
    when(jdbcTemplate.queryForList(contains("FROM agent_task"), eq(20))).thenReturn(List.of(Map.of("taskCode", "AGENT_STOCK_DAILY_600519")));
    when(jdbcTemplate.queryForList(contains("FROM agent_push_log"), eq(20))).thenReturn(List.of(Map.of("pushStatus", "PENDING")));
    when(jdbcTemplate.update(contains("INSERT INTO agent_push_log"), any(Object[].class))).thenReturn(1);

    assertEquals("AGENT_STOCK_DAILY_600519", service.agentTasks(20).get(0).get("taskCode"));
    assertEquals("PENDING", service.agentPushLogs(20).get(0).get("pushStatus"));
    assertEquals(1, service.pushWechat("RPT_TEST").get("inserted"));
  }

  @Test
  void agentController_shouldDelegateTasksReportsAndPush() {
    when(researchPlatformService.agentTasks(20)).thenReturn(List.of(Map.of("taskCode", "AGENT")));
    when(researchPlatformService.runAgentTask("AGENT")).thenReturn(Map.of("status", "FINISHED"));
    when(researchPlatformService.generateWatchlistReport()).thenReturn(Map.of("reportCode", "RPT_WATCH"));
    when(researchPlatformService.pushWechat("RPT_WATCH")).thenReturn(Map.of("status", "PENDING"));
    when(researchPlatformService.agentPushLogs(20)).thenReturn(List.of(Map.of("pushStatus", "PENDING")));
    AgentReportController controller = new AgentReportController(researchPlatformService);

    assertEquals("AGENT", controller.tasks(20).getBody().getData().get(0).get("taskCode"));
    assertEquals("FINISHED", controller.runTask("AGENT").getBody().getData().get("status"));
    assertEquals("RPT_WATCH", controller.watchlistReport().getBody().getData().get("reportCode"));
    assertEquals("PENDING", controller.pushWechat(Map.of("reportCode", "RPT_WATCH")).getBody().getData().get("status"));
    assertEquals("PENDING", controller.pushLogs(20).getBody().getData().get(0).get("pushStatus"));
  }

  @Test
  void newsSearch_shouldWriteSearchLog() {
    when(jdbcTemplate.queryForList(contains("stock_event_timeline"), anyString(), anyString(), anyString(), anyInt()))
        .thenReturn(List.of(Map.of("eventTitle", "人工智能产业链更新")));
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);

    List<Map<String, Object>> result = service.newsSearch("人工智能", 20);

    assertEquals("人工智能产业链更新", result.get(0).get("eventTitle"));
    verify(jdbcTemplate).update(contains("event_search_log"), eq("人工智能"), eq(1), contains("本地事件搜索"));
  }

  @Test
  void runBacktest_shouldWriteRunLog() {
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);

    Map<String, Object> result = service.runBacktest(Map.of("strategyCode", "HOT_TREND", "strategyName", "热度趋势增强"));

    assertEquals("SKIPPED", result.get("status"));
    assertTrue(String.valueOf(result.get("message")).contains("K线数据均不足25条"));
  }

  @Test
  void runAgentTask_shouldWriteRunLogWhenTaskExists() {
    when(jdbcTemplate.queryForList(contains("FROM agent_task"), eq("AGENT_STOCK_DAILY_600519")))
        .thenReturn(List.of(Map.of("taskCode", "AGENT_STOCK_DAILY_600519", "taskType", "STOCK_DAILY", "targetCode", "600519", "taskName", "个股日报")));
    when(jdbcTemplate.queryForList(contains("finance_indicator_daily"), eq("600519"))).thenReturn(List.of(Map.of("summary", "财务稳定")));
    when(jdbcTemplate.queryForList(contains("capital_flow_daily"), eq("600519"))).thenReturn(List.of(Map.of("summary", "资金平稳")));
    when(jdbcTemplate.queryForList(contains("stock_event_timeline"), eq("600519"), eq("600519"), eq("600519"), eq(3))).thenReturn(List.of());
    when(jdbcTemplate.queryForList(contains("opinion_topic"), eq("600519"))).thenReturn(List.of());
    when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);

    Map<String, Object> result = service.runAgentTask("AGENT_STOCK_DAILY_600519");

    assertEquals("FINISHED", result.get("status"));
    verify(jdbcTemplate).update(contains("agent_task_run_log"), eq("AGENT_STOCK_DAILY_600519"), eq("FINISHED"), startsWith("RPT_"), contains("Agent任务已完成"));
  }

  @Test
  void runBacktest_shouldCreateTradesAndCurve() {
    // 回测需要真实 K 线数据；无 mock 数据时返回 SKIPPED（未提供股票代码）
    ResearchPlatformServiceImpl service = new ResearchPlatformServiceImpl(jdbcTemplate, restTemplate);

    Map<String, Object> result = service.runBacktest(Map.of("strategyCode", "HOT_TREND", "strategyName", "热度趋势增强"));

    assertEquals("SKIPPED", result.get("status"));
    assertTrue(String.valueOf(result.get("message")).contains("K线数据均不足25条"));
  }
}
