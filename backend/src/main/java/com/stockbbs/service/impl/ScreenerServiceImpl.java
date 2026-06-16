package com.stockbbs.service.impl;

import com.stockbbs.mapper.ScreenerMapper;
import com.stockbbs.model.OpportunitySignal;
import com.stockbbs.model.ScreenCondition;
import com.stockbbs.model.ScreenResult;
import com.stockbbs.model.ScreenStrategy;
import com.stockbbs.service.ScreenerService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ScreenerServiceImpl implements ScreenerService {
  private final ScreenerMapper screenerMapper;

  public ScreenerServiceImpl(ScreenerMapper screenerMapper) {
    this.screenerMapper = screenerMapper;
  }

  @Override
  public List<ScreenStrategy> listStrategies() {
    List<ScreenStrategy> strategies = screenerMapper.findStrategies();
    attachConditions(strategies);
    return strategies;
  }

  @Override
  @Transactional
  public Map<String, Object> runStrategy(Long strategyId) {
    if (strategyId == null) {
      throw new IllegalArgumentException("screen strategy id is required");
    }
    ScreenStrategy strategy = screenerMapper.findStrategyById(strategyId);
    if (strategy == null) {
      throw new IllegalArgumentException("screen strategy not found: " + strategyId);
    }
    if (Integer.valueOf(0).equals(strategy.getEnabled())) {
      throw new IllegalStateException("screen strategy is disabled: " + strategy.getStrategyCode());
    }
    attachConditions(List.of(strategy));
    if (strategy.getConditions().isEmpty()) {
      throw new IllegalStateException("screen strategy has no conditions: " + strategy.getStrategyCode());
    }
    LocalDateTime runTime = LocalDateTime.now();
    int matched = 0;
    for (Map<String, Object> row : screenerMapper.findLatestFactorRows()) {
      MatchResult match = match(strategy, row);
      if (!match.matched()) continue;
      ScreenResult result = new ScreenResult();
      result.setStrategyId(strategy.getId());
      result.setStrategyCode(strategy.getStrategyCode());
      result.setStockCode(stringValue(row, "stockCode"));
      result.setStockName(stringValue(row, "stockName"));
      result.setTradeDate(dateValue(row.get("tradeDate")));
      result.setMatchScore(BigDecimal.valueOf(match.score()).setScale(4, RoundingMode.HALF_UP));
      result.setMatchedConditions(match.reason());
      result.setRunTime(runTime);
      screenerMapper.insertResult(result);
      OpportunitySignal signal = toSignal(strategy, result, runTime);
      screenerMapper.deleteTodaySignal(signal.getSignalCode());
      screenerMapper.insertSignal(signal);
      matched++;
    }
    return Map.of("strategyId", strategyId, "strategyCode", strategy.getStrategyCode(), "matched", matched, "runTime", runTime.toString());
  }

  @Override
  public List<ScreenResult> recentResults(Long strategyId, int limit) {
    if (limit <= 0 || limit > 500) limit = 100;
    return screenerMapper.findRecentResults(strategyId, limit);
  }

  @Override
  public List<OpportunitySignal> todaySignals(int limit) {
    if (limit <= 0 || limit > 500) limit = 100;
    return screenerMapper.findTodaySignals(limit);
  }

  private void attachConditions(List<ScreenStrategy> strategies) {
    if (strategies.isEmpty()) return;
    List<ScreenCondition> conditions = screenerMapper.findConditionsByStrategyIds(strategies.stream().map(ScreenStrategy::getId).toList());
    Map<Long, List<ScreenCondition>> grouped = conditions.stream().collect(Collectors.groupingBy(ScreenCondition::getStrategyId));
    for (ScreenStrategy strategy : strategies) {
      strategy.setConditions(grouped.getOrDefault(strategy.getId(), List.of()));
    }
  }

  private MatchResult match(ScreenStrategy strategy, Map<String, Object> row) {
    List<String> reasons = new ArrayList<>();
    double score = 0;
    for (ScreenCondition condition : strategy.getConditions()) {
      double value = metricValue(row, condition.getMetricCode());
      if (!compare(value, condition.getOperator(), condition.getThresholdValue())) {
        return new MatchResult(false, 0, "");
      }
      double weight = condition.getWeight() == null ? 1 : condition.getWeight().doubleValue();
      score += Math.min(100, Math.abs(value)) * weight;
      reasons.add(metricLabel(condition.getMetricCode()) + condition.getOperator() + condition.getThresholdValue() + "，当前" + round(value));
    }
    double normalized = strategy.getConditions().isEmpty() ? 0 : Math.min(100, score / strategy.getConditions().size());
    return new MatchResult(true, normalized, String.join("；", reasons));
  }

  private OpportunitySignal toSignal(ScreenStrategy strategy, ScreenResult result, LocalDateTime runTime) {
    OpportunitySignal signal = new OpportunitySignal();
    signal.setSignalCode(strategy.getStrategyCode() + "_" + result.getStockCode());
    signal.setStockCode(result.getStockCode());
    signal.setStockName(result.getStockName());
    signal.setSignalType(signalType(strategy));
    signal.setSignalLevel(result.getMatchScore() != null && result.getMatchScore().doubleValue() >= 80 ? "STRONG" : "INFO");
    signal.setScore(result.getMatchScore());
    signal.setReason(strategy.getStrategyName() + "：" + result.getMatchedConditions());
    signal.setSignalTime(runTime);
    return signal;
  }

  private boolean compare(double value, String operator, Double threshold) {
    double target = threshold == null ? 0 : threshold;
    String op = operator == null ? ">=" : operator;
    return switch (op) {
      case ">" -> value > target;
      case "<" -> value < target;
      case "<=" -> value <= target;
      case "=", "==" -> Double.compare(value, target) == 0;
      default -> value >= target;
    };
  }

  private String signalType(ScreenStrategy strategy) {
    boolean hasHeat = strategy.getConditions().stream().anyMatch(condition -> "heat_score".equals(condition.getMetricCode()));
    boolean hasRisk = strategy.getConditions().stream().anyMatch(condition -> "risk_score".equals(condition.getMetricCode()));
    if (hasHeat) return "HEAT";
    if (hasRisk) return "RISK";
    return "TECHNICAL";
  }

  private double metricValue(Map<String, Object> row, String metricCode) {
    String key = switch (metricCode) {
      case "change_pct" -> "changePct";
      case "volume_ratio" -> "volumeRatio";
      case "turnover" -> "turnover";
      case "amount" -> "amount";
      case "trend_score" -> "trendScore";
      case "heat_score" -> "heatScore";
      case "risk_score" -> "riskScore";
      case "total_score" -> "totalScore";
      case "volatility20" -> "volatility20";
      default -> metricCode;
    };
    Object value = row.get(key);
    return value instanceof Number number ? number.doubleValue() : 0;
  }

  private String metricLabel(String metricCode) {
    return switch (metricCode) {
      case "total_score" -> "综合分";
      case "trend_score" -> "趋势分";
      case "heat_score" -> "热度分";
      case "risk_score" -> "风险分";
      case "change_pct" -> "涨跌幅";
      case "volume_ratio" -> "量比";
      case "turnover" -> "换手率";
      case "amount" -> "成交额";
      case "volatility20" -> "20日波动";
      default -> metricCode;
    };
  }

  private String stringValue(Map<String, Object> row, String key) {
    Object value = row.get(key);
    return value == null ? "" : String.valueOf(value);
  }

  private LocalDate dateValue(Object value) {
    if (value instanceof LocalDate date) return date;
    return value == null ? null : LocalDate.parse(String.valueOf(value));
  }

  private String round(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
  }

  private record MatchResult(boolean matched, double score, String reason) {}
}
