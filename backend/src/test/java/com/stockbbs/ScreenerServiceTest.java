package com.stockbbs;

import com.stockbbs.controller.OpportunitiesController;
import com.stockbbs.controller.ScreenerController;
import com.stockbbs.mapper.ScreenerMapper;
import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.OpportunitySignal;
import com.stockbbs.model.ScreenCondition;
import com.stockbbs.model.ScreenResult;
import com.stockbbs.model.ScreenStrategy;
import com.stockbbs.service.OpportunityService;
import com.stockbbs.service.ScreenerService;
import com.stockbbs.service.impl.ScreenerServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScreenerServiceTest {

  @Mock private ScreenerMapper screenerMapper;
  @Mock private ScreenerService screenerService;
  @Mock private OpportunityService opportunityService;

  private ScreenerServiceImpl service;

  @BeforeEach
  void setUp() {
    service = new ScreenerServiceImpl(screenerMapper);
  }

  @Test
  void runStrategy_matchingRow_shouldInsertResultAndReplaceTodaySignal() {
    ScreenStrategy strategy = createStrategy(1L, "HOT_TREND", 1);
    ScreenCondition totalScore = createCondition(1L, "total_score", ">=", 65, BigDecimal.ONE);
    ScreenCondition heatScore = createCondition(1L, "heat_score", ">=", 55, BigDecimal.ONE);

    when(screenerMapper.findStrategyById(1L)).thenReturn(strategy);
    when(screenerMapper.findConditionsByStrategyIds(List.of(1L))).thenReturn(List.of(totalScore, heatScore));
    when(screenerMapper.findLatestFactorRows()).thenReturn(List.of(Map.of(
        "stockCode", "600519",
        "stockName", "贵州茅台",
        "tradeDate", LocalDate.of(2026, 6, 13),
        "totalScore", BigDecimal.valueOf(80),
        "heatScore", BigDecimal.valueOf(60)
    )));

    Map<String, Object> result = service.runStrategy(1L);

    assertEquals(1, result.get("matched"));

    ArgumentCaptor<ScreenResult> resultCaptor = ArgumentCaptor.forClass(ScreenResult.class);
    verify(screenerMapper).insertResult(resultCaptor.capture());
    assertEquals("600519", resultCaptor.getValue().getStockCode());
    assertEquals(0, BigDecimal.valueOf(70).setScale(4).compareTo(resultCaptor.getValue().getMatchScore()));

    ArgumentCaptor<OpportunitySignal> signalCaptor = ArgumentCaptor.forClass(OpportunitySignal.class);
    verify(screenerMapper).deleteTodaySignal("HOT_TREND_600519");
    verify(screenerMapper).insertSignal(signalCaptor.capture());
    assertEquals("HOT_TREND_600519", signalCaptor.getValue().getSignalCode());
    assertEquals("HEAT", signalCaptor.getValue().getSignalType());
  }

  @Test
  void runStrategy_disabledStrategy_shouldReject() {
    when(screenerMapper.findStrategyById(2L)).thenReturn(createStrategy(2L, "DISABLED", 0));

    IllegalStateException exception = assertThrows(IllegalStateException.class, () -> service.runStrategy(2L));

    assertTrue(exception.getMessage().contains("disabled"));
    verify(screenerMapper, never()).findLatestFactorRows();
  }

  @Test
  void runStrategy_nullStrategyId_shouldReject() {
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> service.runStrategy(null));

    assertTrue(exception.getMessage().contains("required"));
    verifyNoInteractions(screenerMapper);
  }

  @Test
  void controllerRun_missingStrategyId_shouldReturnBadRequest() {
    ScreenerController controller = new ScreenerController(screenerService);

    ResponseEntity<ApiResponse<Map<String, Object>>> response = controller.run(Map.of());

    assertEquals(400, response.getStatusCodeValue());
    assertEquals("strategyId is required", response.getBody().getData().get("message"));
    verifyNoInteractions(screenerService);
  }

  @Test
  void opportunitiesController_today_shouldDelegateToScreenerService() {
    OpportunitySignal signal = new OpportunitySignal();
    signal.setSignalCode("HOT_TREND_600519");
    when(screenerService.todaySignals(20)).thenReturn(List.of(signal));
    OpportunitiesController controller = new OpportunitiesController(screenerService, opportunityService);

    ResponseEntity<ApiResponse<List<OpportunitySignal>>> response = controller.today(20);

    assertEquals(200, response.getStatusCodeValue());
    assertNotNull(response.getBody());
    assertEquals("HOT_TREND_600519", response.getBody().getData().get(0).getSignalCode());
    verify(screenerService).todaySignals(20);
  }

  private ScreenStrategy createStrategy(Long id, String code, Integer enabled) {
    ScreenStrategy strategy = new ScreenStrategy();
    strategy.setId(id);
    strategy.setStrategyCode(code);
    strategy.setStrategyName(code);
    strategy.setEnabled(enabled);
    return strategy;
  }

  private ScreenCondition createCondition(Long strategyId, String metricCode, String operator, double threshold, BigDecimal weight) {
    ScreenCondition condition = new ScreenCondition();
    condition.setStrategyId(strategyId);
    condition.setMetricCode(metricCode);
    condition.setOperator(operator);
    condition.setThresholdValue(threshold);
    condition.setWeight(weight);
    return condition;
  }
}
