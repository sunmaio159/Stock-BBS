package com.stockbbs.service.impl;

import com.stockbbs.mapper.AlertEventMapper;
import com.stockbbs.mapper.CollectLogMapper;
import com.stockbbs.mapper.CommentMapper;
import com.stockbbs.mapper.PostMapper;
import com.stockbbs.mapper.SentimentMapper;
import com.stockbbs.mapper.StockConfigMapper;
import com.stockbbs.model.AlertEvent;
import com.stockbbs.model.Post;
import com.stockbbs.model.StockConfig;
import com.stockbbs.service.PlatformAnalyticsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PlatformAnalyticsServiceImpl implements PlatformAnalyticsService {

  private static final double NEGATIVE_THRESHOLD = 0.4;
  private static final double SPIKE_THRESHOLD = 2.0;

  private final PostMapper postMapper;
  private final CommentMapper commentMapper;
  private final SentimentMapper sentimentMapper;
  private final CollectLogMapper collectLogMapper;
  private final StockConfigMapper stockConfigMapper;
  private final AlertEventMapper alertEventMapper;
  private final PostServiceImpl postService;

  public PlatformAnalyticsServiceImpl(PostMapper postMapper, CommentMapper commentMapper,
      SentimentMapper sentimentMapper, CollectLogMapper collectLogMapper,
      StockConfigMapper stockConfigMapper, AlertEventMapper alertEventMapper,
      PostServiceImpl postService) {
    this.postMapper = postMapper;
    this.commentMapper = commentMapper;
    this.sentimentMapper = sentimentMapper;
    this.collectLogMapper = collectLogMapper;
    this.stockConfigMapper = stockConfigMapper;
    this.alertEventMapper = alertEventMapper;
    this.postService = postService;
  }

  @Override
  public Map<String, Object> getProfile(String stockCode) {
    LocalDateTime now = LocalDateTime.now();
    LocalDateTime since24h = now.minusHours(24);
    LocalDateTime since7d = now.minusDays(7);

    StockConfig config = stockConfigMapper.findByStockCode(stockCode);
    Map<String, Object> postStats = nullSafe(postMapper.findStockPostStats(stockCode, since24h, since7d));
    Map<String, Object> commentStats = nullSafe(commentMapper.findStockCommentStats(stockCode, since24h));
    Map<String, Object> sentiment = nullSafe(sentimentMapper.findSentimentSummary(stockCode, since7d));
    List<Map<String, Object>> sentimentHistory = postService.getSentimentHistory(stockCode, 7);
    List<Post> hotPosts = postMapper.findTopHotByStockCode(stockCode, 8);
    List<AlertEvent> alerts = alertEventMapper.findOpenByStockCode(stockCode, 5);

    long postCount = longValue(postStats.get("totalPosts"));
    long commentCount = longValue(postStats.get("totalCommentCount"));
    long readCount = longValue(postStats.get("totalReadCount"));
    long likeCount = longValue(postStats.get("totalLikeCount"));
    double hotScore = hotScore(postCount, commentCount, readCount, likeCount);

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("stockCode", stockCode);
    result.put("stockName", stockName(config, stockCode));
    result.put("gubaName", gubaName(config, stockCode));
    result.put("postStats", Map.of(
        "totalPosts", postCount,
        "postCount24h", longValue(postStats.get("postCount24h")),
        "postCount7d", longValue(postStats.get("postCount7d")),
        "listedCommentCount", commentCount,
        "storedComments", longValue(commentStats.get("storedComments")),
        "storedComments24h", longValue(commentStats.get("storedComments24h")),
        "readCount", readCount,
        "likeCount", likeCount));
    result.put("hotScore", hotScore);
    result.put("sentiment", Map.of(
        "avgScore", doubleValue(sentiment.get("avgScore")),
        "positive", longValue(sentiment.get("positive")),
        "neutral", longValue(sentiment.get("neutral")),
        "negative", longValue(sentiment.get("negative")),
        "total", longValue(sentiment.get("total"))));
    result.put("sentimentHistory", sentimentHistory);
    result.put("hotPosts", hotPosts);
    result.put("openAlertCount", alertEventMapper.countOpenByStockCode(stockCode));
    result.put("alerts", alerts);
    return result;
  }

  @Override
  public List<Map<String, Object>> getHotRank(int days, int limit) {
    if (days <= 0 || days > 30) days = 1;
    if (limit <= 0 || limit > 100) limit = 20;
    return postMapper.findHotRank(LocalDateTime.now().minusDays(days), limit);
  }

  @Override
  public List<Map<String, Object>> getCollectHealth(int limit) {
    if (limit <= 0 || limit > 100) limit = 20;
    return collectLogMapper.findCollectHealth(limit);
  }

  @Override
  public List<AlertEvent> getAlerts(String status, int limit) {
    if (limit <= 0 || limit > 100) limit = 50;
    return alertEventMapper.findRecent(status, limit);
  }

  @Override
  @Transactional
  public Map<String, Object> scanAlerts() {
    List<StockConfig> configs = stockConfigMapper.findByIsMonitor(1);
    int created = 0;
    int updated = 0;
    for (StockConfig config : configs) {
      List<AlertEvent> alerts = buildAlerts(config);
      for (AlertEvent alert : alerts) {
        AlertEvent existing = alertEventMapper.findOpenToday(alert.getStockCode(), alert.getAlertType(), LocalDate.now().atStartOfDay());
        if (existing == null) {
          alertEventMapper.insert(alert);
          created++;
        } else {
          existing.setMetricValue(alert.getMetricValue());
          existing.setThresholdValue(alert.getThresholdValue());
          existing.setMessage(alert.getMessage());
          existing.setLastTriggerTime(LocalDateTime.now());
          existing.setUpdateTime(LocalDateTime.now());
          alertEventMapper.bump(existing);
          updated++;
        }
      }
    }
    return Map.of("scanned", configs.size(), "created", created, "updated", updated, "timestamp", LocalDateTime.now().toString());
  }

  private List<AlertEvent> buildAlerts(StockConfig config) {
    String stockCode = config.getStockCode();
    LocalDateTime now = LocalDateTime.now();
    LocalDateTime since24h = now.minusHours(24);
    LocalDateTime since7d = now.minusDays(7);
    Map<String, Object> postStats = nullSafe(postMapper.findStockPostStats(stockCode, since24h, since7d));
    Map<String, Object> sentiment = nullSafe(sentimentMapper.findSentimentSummary(stockCode, since24h));
    Map<String, Object> collectStatus = nullSafe(collectLogMapper.findRecentStatus(stockCode, since24h));

    List<AlertEvent> alerts = new ArrayList<>();
    long sentimentTotal = longValue(sentiment.get("total"));
    long negative = longValue(sentiment.get("negative"));
    if (sentimentTotal >= 3) {
      double negativeRatio = negative * 1.0 / sentimentTotal;
      if (negativeRatio >= NEGATIVE_THRESHOLD) {
        alerts.add(alert(config, "NEGATIVE_SENTIMENT_SPIKE", "WARN", "负面情绪占比偏高",
            String.format("近24小时负面占比 %.0f%%，超过阈值 %.0f%%", negativeRatio * 100, NEGATIVE_THRESHOLD * 100),
            negativeRatio, NEGATIVE_THRESHOLD));
      }
    }

    long postCount24h = longValue(postStats.get("postCount24h"));
    double dailyAveragePosts = longValue(postStats.get("postCount7d")) / 7.0;
    if (dailyAveragePosts > 0 && postCount24h >= dailyAveragePosts * SPIKE_THRESHOLD) {
      alerts.add(alert(config, "HOT_POST_SPIKE", "WARN", "帖子量异常放大",
          String.format("近24小时帖子数 %d，达到7日均值 %.1f 的 %.1f 倍", postCount24h, dailyAveragePosts, postCount24h / dailyAveragePosts),
          postCount24h, dailyAveragePosts * SPIKE_THRESHOLD));
    }

    long commentCount24h = longValue(postStats.get("commentCount24h"));
    double dailyAverageComments = longValue(postStats.get("commentCount7d")) / 7.0;
    if (dailyAverageComments > 0 && commentCount24h >= dailyAverageComments * SPIKE_THRESHOLD) {
      alerts.add(alert(config, "COMMENT_SPIKE", "WARN", "评论热度异常放大",
          String.format("近24小时评论数 %d，达到7日均值 %.1f 的 %.1f 倍", commentCount24h, dailyAverageComments, commentCount24h / dailyAverageComments),
          commentCount24h, dailyAverageComments * SPIKE_THRESHOLD));
    }

    long totalRuns = longValue(collectStatus.get("totalRuns"));
    long failedRuns = longValue(collectStatus.get("failedRuns"));
    if (totalRuns > 0 && failedRuns == totalRuns) {
      alerts.add(alert(config, "COLLECT_FAILURE", "CRITICAL", "采集任务最近持续失败",
          String.format("近24小时采集 %d 次均失败，请检查 Cookie、网络或目标接口", failedRuns),
          failedRuns, 1.0));
    }
    return alerts;
  }

  private AlertEvent alert(StockConfig config, String type, String severity, String title,
      String message, double metricValue, double thresholdValue) {
    LocalDateTime now = LocalDateTime.now();
    AlertEvent event = new AlertEvent();
    event.setStockCode(config.getStockCode());
    event.setStockName(stockName(config, config.getStockCode()));
    event.setAlertType(type);
    event.setSeverity(severity);
    event.setTitle(title);
    event.setMessage(message);
    event.setMetricValue(metricValue);
    event.setThresholdValue(thresholdValue);
    event.setStatus("OPEN");
    event.setTriggerCount(1);
    event.setFirstTriggerTime(now);
    event.setLastTriggerTime(now);
    event.setCreateTime(now);
    event.setUpdateTime(now);
    return event;
  }

  private String stockName(StockConfig config, String fallback) {
    return config != null && config.getStockName() != null && !config.getStockName().isBlank()
        ? config.getStockName()
        : fallback;
  }

  private String gubaName(StockConfig config, String stockCode) {
    return config != null && config.getGubaName() != null && !config.getGubaName().isBlank()
        ? config.getGubaName()
        : stockName(config, stockCode) + "吧";
  }

  private Map<String, Object> nullSafe(Map<String, Object> map) {
    return map == null ? Map.of() : map;
  }

  private long longValue(Object value) {
    return value instanceof Number number ? number.longValue() : 0L;
  }

  private double doubleValue(Object value) {
    return value instanceof Number number ? number.doubleValue() : 0.0;
  }

  private double hotScore(long postCount, long commentCount, long readCount, long likeCount) {
    return Math.round((postCount * 5 + commentCount * 3 + likeCount * 2 + Math.log10(readCount + 1) * 10) * 100.0) / 100.0;
  }
}
