package com.stockbbs.service.job;

import com.stockbbs.mapper.CollectLogMapper;
import com.stockbbs.model.CollectLog;
import com.stockbbs.service.PostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Component
public class StockMonitorJob {

  private static final Logger log = LoggerFactory.getLogger(StockMonitorJob.class);
  private final PostService postService;
  private final CollectLogMapper collectLogMapper;

  public StockMonitorJob(PostService postService, CollectLogMapper collectLogMapper) {
    this.postService = postService;
    this.collectLogMapper = collectLogMapper;
  }

  @Scheduled(cron = "${crawl.stock-monitor-cron:0 7/5 * * * ?}")
  public void run() {
    List<String> codes = List.of();
    try {
      codes = postService.getDueMonitorCodes();
      if (codes.isEmpty()) {
        log.info("[scheduled] no due monitored stocks, skip this run");
        return;
      }
      log.info("[scheduled] start monitoring {} due stocks: {}", codes.size(), codes);
      Map<String, Object> result = postService.refreshPosts(codes);
      postService.markMonitorCodesCollected(codes);
      saveCollectLogs(codes, result, null);
    } catch (Exception ex) {
      log.error("[scheduled] run failed", ex);
      saveCollectLogs(codes, null, ex);
    }
  }

  private void saveCollectLogs(List<String> codes, Map<String, Object> result, Exception ex) {
    if (codes == null || codes.isEmpty()) {
      saveCollectLog(null, result, ex);
      return;
    }
    for (String code : codes) {
      saveCollectLog(code, result, ex);
    }
  }

  private void saveCollectLog(String code, Map<String, Object> result, Exception ex) {
    CollectLog collectLog = new CollectLog();
    collectLog.setStockCode(code);
    collectLog.setCollectStatus(ex == null ? 1 : 0);
    collectLog.setCollectMessage(ex == null ? null : ex.getMessage());
    collectLog.setPostCount(readInt(result, "fetched"));
    collectLog.setCommentCount(0);
    collectLog.setCollectTime(LocalDateTime.now());
    collectLogMapper.insert(collectLog);
  }

  private int readInt(Map<String, Object> result, String key) {
    if (result == null) {
      return 0;
    }
    Object value = result.get(key);
    if (value instanceof Number number) {
      return number.intValue();
    }
    return 0;
  }
}
