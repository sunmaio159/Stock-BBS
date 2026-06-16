package com.stockbbs.service.impl;

import com.stockbbs.mapper.CollectTaskMapper;
import com.stockbbs.mapper.FactorMapper;
import com.stockbbs.model.CollectTask;
import com.stockbbs.model.CollectTaskRun;
import com.stockbbs.model.FactorDaily;
import com.stockbbs.model.MarketKlineDay;
import com.stockbbs.model.StockScoreDaily;
import com.stockbbs.service.FactorService;
import com.stockbbs.util.CollectTaskHelper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class FactorServiceImpl implements FactorService {
  private static final String TASK_FACTOR_DAILY = "FACTOR_DAILY";

  // 趋势评分权重常量
  private static final double TREND_SCORE_BASE = 50.0;
  private static final double TREND_MA5_ABOVE_CLOSE = 12.0;
  private static final double TREND_MA5_ABOVE_MA10 = 14.0;
  private static final double TREND_MA10_ABOVE_MA20 = 14.0;
  private static final double TREND_CHANGE_PCT_FACTOR = 1.4;
  private static final double TREND_CHANGE_PCT_CLAMP_MIN = -20.0;
  private static final double TREND_CHANGE_PCT_CLAMP_MAX = 20.0;

  // 热度评分权重常量
  private static final double HEAT_SCORE_BASE = 40.0;
  private static final double HEAT_VOL_RATIO_FACTOR = 18.0;
  private static final double HEAT_VOL_RANGE_MIN = -15.0;
  private static final double HEAT_VOL_RANGE_MAX = 30.0;
  private static final double HEAT_TURNOVER_FACTOR = 2.0;
  private static final double HEAT_TURNOVER_CLAMP_MAX = 25.0;
  private static final double HEAT_AMOUNT_LOG_FACTOR = 4.0;
  private static final double HEAT_AMOUNT_CLAMP_MAX = 25.0;

  // 风险评分权重常量
  private static final double RISK_SCORE_BASE = 30.0;
  private static final double RISK_VOLATILITY_MAX = 50.0;
  private static final double RISK_CRASH_BONUS = 20.0;
  private static final double RISK_CRASH_THRESHOLD = -5.0;

  private final FactorMapper factorMapper;
  private final CollectTaskMapper collectTaskMapper;

  public FactorServiceImpl(FactorMapper factorMapper, CollectTaskMapper collectTaskMapper) {
    this.factorMapper = factorMapper;
    this.collectTaskMapper = collectTaskMapper;
  }

  @Override
  public Map<String, Object> calculateDaily(List<String> codes) {
    List<String> targets = normalizeCodes(codes);
    CollectTask task = collectTaskMapper.findByTaskType(TASK_FACTOR_DAILY);
    CollectTaskRun run = CollectTaskHelper.startRun(collectTaskMapper, task == null ? null : task.getId(), String.join(",", targets));
    int calculated = 0;
    List<String> skipped = new ArrayList<>();
    try {
      for (String code : targets) {
        FactorDaily factor = calculateOne(code);
        if (factor == null) {
          skipped.add(code);
          continue;
        }
        factorMapper.upsertFactorDaily(factor);
        factorMapper.upsertStockScore(toScore(factor));
        calculated++;
      }
      CollectTaskHelper.finishRun(run, collectTaskMapper, calculated == 0 ? "EMPTY" : "SUCCESS", calculated, null);
      return Map.of("requested", targets.size(), "calculated", calculated, "skipped", skipped, "status", run.getStatus());
    } catch (Exception ex) {
      CollectTaskHelper.finishRun(run, collectTaskMapper, "FAILED", calculated, CollectTaskHelper.trimMessage(ex));
      throw new IllegalStateException("因子计算失败：" + CollectTaskHelper.trimMessage(ex), ex);
    }
  }

  @Override
  public FactorDaily getLatestDaily(String stockCode) {
    return factorMapper.findLatestFactor(stockCode);
  }

  @Override
  public List<Map<String, Object>> getRank(String factor, LocalDate tradeDate, int limit) {
    if (limit <= 0 || limit > 200) limit = 50;
    LocalDate date = tradeDate != null ? tradeDate : factorMapper.findLatestTradeDate();
    if (date == null) return List.of();
    return factorMapper.findFactorRank(factor == null ? "total_score" : factor, date, limit);
  }

  private List<String> normalizeCodes(List<String> codes) {
    return CollectTaskHelper.normalizeCodes(codes, factorMapper::findCodesWithKline);
  }

  private FactorDaily calculateOne(String stockCode) {
    List<MarketKlineDay> recentDesc = factorMapper.findRecentKlines(stockCode, 60);
    if (recentDesc == null || recentDesc.isEmpty()) return null;
    List<MarketKlineDay> klines = recentDesc.stream()
        .filter(k -> k.getClose() != null)
        .sorted(Comparator.comparing(MarketKlineDay::getTradeDate))
        .toList();
    if (klines.isEmpty()) return null;

    MarketKlineDay latest = klines.get(klines.size() - 1);
    MarketKlineDay previous = klines.size() >= 2 ? klines.get(klines.size() - 2) : null;
    Map<String, Object> quote = factorMapper.findLatestQuoteMetrics(stockCode);

    FactorDaily factor = new FactorDaily();
    factor.setStockCode(stockCode);
    factor.setTradeDate(latest.getTradeDate());
    factor.setClosePrice(scale(latest.getClose()));
    factor.setChangePct(changePct(latest, previous));
    factor.setMa5(avgClose(klines, 5));
    factor.setMa10(avgClose(klines, 10));
    factor.setMa20(avgClose(klines, 20));
    factor.setVolumeRatio(volumeRatio(klines, latest));
    factor.setTurnover(decimalFromMap(quote, "turnover"));
    factor.setAmount(latest.getAmount() != null ? latest.getAmount() : decimalFromMap(quote, "amount"));
    factor.setVolatility20(volatility(klines, 20, latest.getClose()));
    factor.setTrendScore(trendScore(factor));
    factor.setHeatScore(heatScore(factor));
    factor.setRiskScore(riskScore(factor));
    return factor;
  }

  private BigDecimal avgClose(List<MarketKlineDay> klines, int period) {
    if (klines.size() < period) return null;
    return klines.subList(klines.size() - period, klines.size()).stream()
        .map(MarketKlineDay::getClose)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add)
        .divide(BigDecimal.valueOf(period), 4, RoundingMode.HALF_UP);
  }

  private BigDecimal changePct(MarketKlineDay latest, MarketKlineDay previous) {
    if (previous == null || previous.getClose() == null || previous.getClose().compareTo(BigDecimal.ZERO) == 0) return null;
    return latest.getClose().subtract(previous.getClose())
        .multiply(BigDecimal.valueOf(100))
        .divide(previous.getClose(), 4, RoundingMode.HALF_UP);
  }

  private BigDecimal volumeRatio(List<MarketKlineDay> klines, MarketKlineDay latest) {
    if (latest.getVolume() == null || klines.size() < 20) return null;
    BigDecimal avgVolume = klines.subList(klines.size() - 20, klines.size()).stream()
        .map(MarketKlineDay::getVolume)
        .filter(Objects::nonNull)
        .map(BigDecimal::valueOf)
        .reduce(BigDecimal.ZERO, BigDecimal::add)
        .divide(BigDecimal.valueOf(20), 4, RoundingMode.HALF_UP);
    if (avgVolume.compareTo(BigDecimal.ZERO) == 0) return null;
    return BigDecimal.valueOf(latest.getVolume()).divide(avgVolume, 4, RoundingMode.HALF_UP);
  }

  private BigDecimal volatility(List<MarketKlineDay> klines, int period, BigDecimal latestClose) {
    if (latestClose == null || latestClose.compareTo(BigDecimal.ZERO) == 0 || klines.size() < period) return null;
    List<MarketKlineDay> window = klines.subList(klines.size() - period, klines.size());
    BigDecimal high = window.stream().map(MarketKlineDay::getHigh).filter(Objects::nonNull).max(BigDecimal::compareTo).orElse(null);
    BigDecimal low = window.stream().map(MarketKlineDay::getLow).filter(Objects::nonNull).min(BigDecimal::compareTo).orElse(null);
    if (high == null || low == null) return null;
    return high.subtract(low).multiply(BigDecimal.valueOf(100)).divide(latestClose, 4, RoundingMode.HALF_UP);
  }

  private BigDecimal trendScore(FactorDaily factor) {
    double score = TREND_SCORE_BASE;
    BigDecimal close = factor.getClosePrice();
    if (close != null && factor.getMa5() != null && close.compareTo(factor.getMa5()) > 0) score += TREND_MA5_ABOVE_CLOSE;
    if (factor.getMa5() != null && factor.getMa10() != null && factor.getMa5().compareTo(factor.getMa10()) > 0) score += TREND_MA5_ABOVE_MA10;
    if (factor.getMa10() != null && factor.getMa20() != null && factor.getMa10().compareTo(factor.getMa20()) > 0) score += TREND_MA10_ABOVE_MA20;
    if (factor.getChangePct() != null) score += clamp(factor.getChangePct().doubleValue() * TREND_CHANGE_PCT_FACTOR, TREND_CHANGE_PCT_CLAMP_MIN, TREND_CHANGE_PCT_CLAMP_MAX);
    return score(score);
  }

  private BigDecimal heatScore(FactorDaily factor) {
    double score = HEAT_SCORE_BASE;
    if (factor.getVolumeRatio() != null) score += clamp((factor.getVolumeRatio().doubleValue() - 1) * HEAT_VOL_RATIO_FACTOR, HEAT_VOL_RANGE_MIN, HEAT_VOL_RANGE_MAX);
    if (factor.getTurnover() != null) score += clamp(factor.getTurnover().doubleValue() * HEAT_TURNOVER_FACTOR, 0, HEAT_TURNOVER_CLAMP_MAX);
    if (factor.getAmount() != null) score += clamp(Math.log10(factor.getAmount().doubleValue() + 1) * HEAT_AMOUNT_LOG_FACTOR, 0, HEAT_AMOUNT_CLAMP_MAX);
    return score(score);
  }

  private BigDecimal riskScore(FactorDaily factor) {
    double score = RISK_SCORE_BASE;
    if (factor.getVolatility20() != null) score += clamp(factor.getVolatility20().doubleValue(), 0, RISK_VOLATILITY_MAX);
    if (factor.getChangePct() != null && factor.getChangePct().doubleValue() < RISK_CRASH_THRESHOLD) score += RISK_CRASH_BONUS;
    return score(score);
  }

  private StockScoreDaily toScore(FactorDaily factor) {
    StockScoreDaily score = new StockScoreDaily();
    score.setStockCode(factor.getStockCode());
    score.setTradeDate(factor.getTradeDate());
    score.setTrendScore(factor.getTrendScore());
    score.setHeatScore(factor.getHeatScore());
    score.setRiskScore(factor.getRiskScore());
    double total = number(factor.getTrendScore()) * 0.45 + number(factor.getHeatScore()) * 0.35 + (100 - number(factor.getRiskScore())) * 0.20;
    score.setTotalScore(score(total));
    score.setScoreReason(String.format("趋势 %.1f，热度 %.1f，风险 %.1f", number(factor.getTrendScore()), number(factor.getHeatScore()), number(factor.getRiskScore())));
    return score;
  }

  private BigDecimal decimalFromMap(Map<String, Object> map, String key) {
    if (map == null) return null;
    Object value = map.get(key);
    if (value instanceof BigDecimal decimal) return decimal;
    if (value instanceof Number number) return BigDecimal.valueOf(number.doubleValue()).setScale(4, RoundingMode.HALF_UP);
    return null;
  }

  private BigDecimal scale(BigDecimal value) {
    return value == null ? null : value.setScale(4, RoundingMode.HALF_UP);
  }

  private BigDecimal score(double value) {
    return BigDecimal.valueOf(clamp(value, 0, 100)).setScale(4, RoundingMode.HALF_UP);
  }

  private double number(BigDecimal value) {
    return value == null ? 0 : value.doubleValue();
  }

  private double clamp(double value, double min, double max) {
    return Math.max(min, Math.min(max, value));
  }
}
