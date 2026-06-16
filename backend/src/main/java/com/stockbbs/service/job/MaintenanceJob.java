package com.stockbbs.service.job;

import com.stockbbs.mapper.CollectLogMapper;
import com.stockbbs.model.CollectLog;
import com.stockbbs.service.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 定时维护任务：行情采集 → 因子计算 → 选股筛选 → 数据质检 → 告警扫描。
 *
 * 运行顺序（依赖链）：
 *   行情数据 → 因子计算 → 选股筛选 → 数据质检
 *                                    → 告警扫描
 *
 * 行情采集每 5 分钟执行一次；因子、筛选、质检、告警每小时整点执行。
 */
@Component
public class MaintenanceJob {

  private static final Logger log = LoggerFactory.getLogger(MaintenanceJob.class);

  private final MarketService marketService;
  private final FactorService factorService;
  private final ScreenerService screenerService;
  private final DataQualityService dataQualityService;
  private final PlatformAnalyticsService platformAnalyticsService;
  private final CollectLogMapper collectLogMapper;

  public MaintenanceJob(MarketService marketService,
      FactorService factorService,
      ScreenerService screenerService,
      DataQualityService dataQualityService,
      PlatformAnalyticsService platformAnalyticsService,
      CollectLogMapper collectLogMapper) {
    this.marketService = marketService;
    this.factorService = factorService;
    this.screenerService = screenerService;
    this.dataQualityService = dataQualityService;
    this.platformAnalyticsService = platformAnalyticsService;
    this.collectLogMapper = collectLogMapper;
  }

  /**
   * 行情采集：5 分钟间隔（避开整点高峰，8 分执行）
   */
  @Scheduled(cron = "0 8/5 * * * ?")
  public void collectQuotes() {
    try {
      List<String> codes = List.of();
      // 不传参则采集所有监控股票
      Map<String, Object> result = marketService.collectQuotes(codes);
      int count = (int) result.getOrDefault("count", 0);
      log.info("[maintenance] quotes collected count={}", count);
      saveCollectLog(null, 1, "market_quote", "行情采集完成 " + count + " 条");
    } catch (Exception ex) {
      log.error("[maintenance] quote collection failed", ex);
      saveCollectLog(null, 0, "market_quote", "行情采集失败：" + ex.getMessage());
    }
  }

  /**
   * 因子计算 + 选股筛选 + 数据质检 + 告警扫描：每小时执行（15 分执行）
   */
  @Scheduled(cron = "0 15 * * * ?")
  public void maintain() {
    collectKline();
    calculateFactors();
    runScreener();
    runQualityChecks();
    scanAlerts();
  }

  private void collectKline() {
    try {
      List<String> codes = marketService.getCodesWithKline();
      int count = 0;
      for (String code : codes) {
        try {
          marketService.collectKline(code, 5);
          count++;
        } catch (Exception ex) {
          log.warn("[maintenance] kline collect failed code={}", code, ex);
        }
      }
      log.info("[maintenance] kline collected codes={} count={}", codes.size(), count);
    } catch (Exception ex) {
      log.error("[maintenance] kline collection failed", ex);
    }
  }

  private void calculateFactors() {
    try {
      // 因子计算需要带 codes 参数，传入空列表让 service 自己查
      Map<String, Object> result = factorService.calculateDaily(List.of());
      int count = (int) result.getOrDefault("count", 0);
      log.info("[maintenance] factors calculated count={}", count);
    } catch (Exception ex) {
      log.error("[maintenance] factor calculation failed", ex);
    }
  }

  private void runScreener() {
    try {
      Map<String, Object> result = screenerService.runStrategy(null);
      int matched = (int) result.getOrDefault("matched", 0);
      log.info("[maintenance] screener matched={}", matched);
    } catch (Exception ex) {
      log.error("[maintenance] screener failed", ex);
    }
  }

  private void runQualityChecks() {
    try {
      Map<String, Object> result = dataQualityService.runChecks();
      int total = (int) result.getOrDefault("total", 0);
      log.info("[maintenance] quality checks total={}", total);
    } catch (Exception ex) {
      log.error("[maintenance] quality check failed", ex);
    }
  }

  private void scanAlerts() {
    try {
      Map<String, Object> result = platformAnalyticsService.scanAlerts();
      int created = (int) result.getOrDefault("created", 0);
      int updated = (int) result.getOrDefault("updated", 0);
      log.info("[maintenance] alerts scanned created={} updated={}", created, updated);
    } catch (Exception ex) {
      log.error("[maintenance] alert scan failed", ex);
    }
  }

  private void saveCollectLog(String stockCode, int status, String taskType, String message) {
    CollectLog logRecord = new CollectLog();
    logRecord.setStockCode(stockCode);
    logRecord.setCollectStatus(status);
    logRecord.setCollectMessage(message);
    logRecord.setPostCount(0);
    logRecord.setCommentCount(0);
    logRecord.setCollectTime(LocalDateTime.now());
    try {
      collectLogMapper.insert(logRecord);
    } catch (Exception ex) {
      log.warn("[maintenance] failed to save collect log", ex);
    }
  }
}
