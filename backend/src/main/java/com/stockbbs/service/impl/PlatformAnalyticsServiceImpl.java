package com.stockbbs.service.impl;

import com.stockbbs.mapper.AlertEventMapper;
import com.stockbbs.mapper.AlertNotifyLogMapper;
import com.stockbbs.mapper.AlertRuleMapper;
import com.stockbbs.mapper.CollectLogMapper;
import com.stockbbs.mapper.CommentMapper;
import com.stockbbs.mapper.PostMapper;
import com.stockbbs.mapper.SentimentMapper;
import com.stockbbs.mapper.StockConfigMapper;
import com.stockbbs.model.AlertEvent;
import com.stockbbs.model.AlertNotifyLog;
import com.stockbbs.model.AlertRule;
import com.stockbbs.model.AlertRuleCondition;
import com.stockbbs.model.Post;
import com.stockbbs.model.StockConfig;
import com.stockbbs.service.FactorService;
import com.stockbbs.service.MarketService;
import com.stockbbs.service.PlatformAnalyticsService;
import com.stockbbs.service.PostService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PlatformAnalyticsServiceImpl implements PlatformAnalyticsService {

  private final PostMapper postMapper;
  private final CommentMapper commentMapper;
  private final SentimentMapper sentimentMapper;
  private final CollectLogMapper collectLogMapper;
  private final StockConfigMapper stockConfigMapper;
  private final AlertEventMapper alertEventMapper;
  private final AlertRuleMapper alertRuleMapper;
  private final AlertNotifyLogMapper alertNotifyLogMapper;
  private final PostService postService;
  private final MarketService marketService;
  private final FactorService factorService;
  private final RestTemplate restTemplate;

  /** 企业微信 Webhook URL（空则不推送） */
  @Value("${alert.webhook.wechat:}")
  private String wechatWebhook;

  /** 钉钉 Webhook URL（空则不推送） */
  @Value("${alert.webhook.dingtalk:}")
  private String dingtalkWebhook;

  public PlatformAnalyticsServiceImpl(PostMapper postMapper, CommentMapper commentMapper,
      SentimentMapper sentimentMapper, CollectLogMapper collectLogMapper,
      StockConfigMapper stockConfigMapper, AlertEventMapper alertEventMapper,
      AlertRuleMapper alertRuleMapper, AlertNotifyLogMapper alertNotifyLogMapper,
      PostService postService, MarketService marketService, FactorService factorService,
      RestTemplate restTemplate) {
    this.postMapper = postMapper;
    this.commentMapper = commentMapper;
    this.sentimentMapper = sentimentMapper;
    this.collectLogMapper = collectLogMapper;
    this.stockConfigMapper = stockConfigMapper;
    this.alertEventMapper = alertEventMapper;
    this.alertRuleMapper = alertRuleMapper;
    this.alertNotifyLogMapper = alertNotifyLogMapper;
    this.postService = postService;
    this.marketService = marketService;
    this.factorService = factorService;
    this.restTemplate = restTemplate;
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
    result.put("stockName", config.getDisplayName());
    result.put("gubaName", config.getDisplayGubaName());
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
    result.put("quote", marketService.getLatestQuote(stockCode));
    result.put("klineDays", marketService.getKlineDays(stockCode, 90));
    result.put("factor", factorService.getLatestDaily(stockCode));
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
    Map<String, AlertRule> rules = enabledRules();
    int created = 0;
    int updated = 0;
    for (StockConfig config : configs) {
      List<AlertEvent> alerts = buildAlerts(config, rules);
      for (AlertEvent alert : alerts) {
        AlertEvent existing = alertEventMapper.findOpenToday(alert.getStockCode(), alert.getAlertType(), LocalDate.now().atStartOfDay());
        if (existing == null) {
          alertEventMapper.insert(alert);
          recordLocalNotify(alert);
          created++;
        } else {
          existing.setRuleId(alert.getRuleId());
          existing.setRuleCode(alert.getRuleCode());
          existing.setMetricCode(alert.getMetricCode());
          existing.setMetricValue(alert.getMetricValue());
          existing.setThresholdValue(alert.getThresholdValue());
          existing.setMetricUnit(alert.getMetricUnit());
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

  @Override
  public void closeAlert(Long alertId) {
    alertEventMapper.close(alertId, LocalDateTime.now());
  }

  private List<AlertEvent> buildAlerts(StockConfig config, Map<String, AlertRule> rules) {
    String stockCode = config.getStockCode();
    LocalDateTime now = LocalDateTime.now();
    LocalDateTime since24h = now.minusHours(24);
    LocalDateTime since7d = now.minusDays(7);
    Map<String, Object> postStats = nullSafe(postMapper.findStockPostStats(stockCode, since24h, since7d));
    Map<String, Object> sentiment = nullSafe(sentimentMapper.findSentimentSummary(stockCode, since24h));
    Map<String, Object> collectStatus = nullSafe(collectLogMapper.findRecentStatus(stockCode, since24h));

    List<AlertEvent> alerts = new ArrayList<>();
    AlertRule negativeRule = rules.get("NEGATIVE_SENTIMENT_SPIKE");
    long sentimentTotal = longValue(sentiment.get("total"));
    long negative = longValue(sentiment.get("negative"));
    if (negativeRule != null && sentimentTotal >= 3) {
      double negativeRatio = negative * 1.0 / sentimentTotal;
      double threshold = threshold(negativeRule, "negative_ratio", 0.4);
      if (matches(negativeRule, "negative_ratio", negativeRatio)) {
        alerts.add(alert(config, negativeRule, "negative_ratio", "负面情绪占比偏高",
            String.format("近24小时负面占比 %.0f%%，超过阈值 %.0f%%", negativeRatio * 100, threshold * 100),
            negativeRatio, threshold));
      }
    }

    AlertRule postRule = rules.get("HOT_POST_SPIKE");
    long postCount24h = longValue(postStats.get("postCount24h"));
    double dailyAveragePosts = longValue(postStats.get("postCount7d")) / 7.0;
    if (postRule != null && dailyAveragePosts > 0) {
      double ratio = postCount24h / dailyAveragePosts;
      double threshold = threshold(postRule, "post_spike_ratio", 2.0);
      if (matches(postRule, "post_spike_ratio", ratio)) {
        alerts.add(alert(config, postRule, "post_spike_ratio", "帖子量异常放大",
            String.format("近24小时帖子数 %d，达到7日均值 %.1f 的 %.1f 倍", postCount24h, dailyAveragePosts, ratio),
            ratio, threshold));
      }
    }

    AlertRule commentRule = rules.get("COMMENT_SPIKE");
    long commentCount24h = longValue(postStats.get("commentCount24h"));
    double dailyAverageComments = longValue(postStats.get("commentCount7d")) / 7.0;
    if (commentRule != null && dailyAverageComments > 0) {
      double ratio = commentCount24h / dailyAverageComments;
      double threshold = threshold(commentRule, "comment_spike_ratio", 2.0);
      if (matches(commentRule, "comment_spike_ratio", ratio)) {
        alerts.add(alert(config, commentRule, "comment_spike_ratio", "评论热度异常放大",
            String.format("近24小时评论数 %d，达到7日均值 %.1f 的 %.1f 倍", commentCount24h, dailyAverageComments, ratio),
            ratio, threshold));
      }
    }

    AlertRule collectRule = rules.get("COLLECT_FAILURE");
    long totalRuns = longValue(collectStatus.get("totalRuns"));
    long failedRuns = longValue(collectStatus.get("failedRuns"));
    if (collectRule != null && totalRuns > 0 && failedRuns == totalRuns && matches(collectRule, "failed_runs", failedRuns)) {
      alerts.add(alert(config, collectRule, "failed_runs", "采集任务最近持续失败",
          String.format("近24小时采集 %d 次均失败，请检查 Cookie、网络或目标接口", failedRuns),
          failedRuns, threshold(collectRule, "failed_runs", 1.0)));
    }
    return alerts;
  }

  private void recordLocalNotify(AlertEvent alert) {
    AlertNotifyLog log = new AlertNotifyLog();
    log.setAlertId(alert.getId());
    log.setRuleCode(alert.getRuleCode());
    log.setNotifyChannel("LOCAL");
    log.setNotifyStatus("SKIPPED");
    log.setNotifyTarget("alert-center");
    log.setMessage(alert.getTitle() + "：" + alert.getMessage());
    log.setNotifyTime(LocalDateTime.now());
    alertNotifyLogMapper.insert(log);

    // 尝试推送到企业微信 webhook
    if (wechatWebhook != null && !wechatWebhook.isBlank()) {
      pushWechat(alert);
    }
    // 尝试推送到钉钉 webhook
    if (dingtalkWebhook != null && !dingtalkWebhook.isBlank()) {
      pushDingtalk(alert);
    }
  }

  private void pushWechat(AlertEvent alert) {
    try {
      String title = alert.getSeverity() + " - " + alert.getTitle();
      String message = alert.getMessage() + "\n股票：" + alert.getStockName()
          + "（" + alert.getStockCode() + "）\n时间：" + LocalDateTime.now();
      Map<String, Object> markdown = Map.of("msgtype", "markdown",
          "markdown", Map.of("content", "## " + title + "\n" + message));
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);
      String response = restTemplate.postForObject(wechatWebhook,
          new HttpEntity<>(markdown, headers), String.class);
      // Consume response body to release the connection
      if (response != null) {
        alertNotifyLogMapper.insert(notifyLog(alert.getId(), alert.getRuleCode(),
            "WECHAT", "SUCCESS", wechatWebhook, "推送成功：" + response));
      } else {
        alertNotifyLogMapper.insert(notifyLog(alert.getId(), alert.getRuleCode(),
            "WECHAT", "SUCCESS", wechatWebhook, "推送成功"));
      }
    } catch (Exception ex) {
      alertNotifyLogMapper.insert(notifyLog(alert.getId(), alert.getRuleCode(),
          "WECHAT", "FAILED", wechatWebhook, "推送失败：" + trimMessage(ex)));
    }
  }

  private void pushDingtalk(AlertEvent alert) {
    try {
      String message = "### " + alert.getTitle() + "\n"
          + alert.getMessage() + "\n"
          + "股票：" + alert.getStockName() + "（" + alert.getStockCode() + "）\n"
          + "时间：" + LocalDateTime.now();
      Map<String, Object> body = Map.of("msgtype", "markdown",
          "markdown", Map.of("title", alert.getTitle(), "text", message));
      HttpHeaders headers = new HttpHeaders();
      headers.setContentType(MediaType.APPLICATION_JSON);
      String response = restTemplate.postForObject(dingtalkWebhook,
          new HttpEntity<>(body, headers), String.class);
      // Consume response body to release the connection
      if (response != null) {
        alertNotifyLogMapper.insert(notifyLog(alert.getId(), alert.getRuleCode(),
            "DINGTALK", "SUCCESS", dingtalkWebhook, "推送成功：" + response));
      } else {
        alertNotifyLogMapper.insert(notifyLog(alert.getId(), alert.getRuleCode(),
            "DINGTALK", "SUCCESS", dingtalkWebhook, "推送成功"));
      }
    } catch (Exception ex) {
      alertNotifyLogMapper.insert(notifyLog(alert.getId(), alert.getRuleCode(),
          "DINGTALK", "FAILED", dingtalkWebhook, "推送失败：" + trimMessage(ex)));
    }
  }

  private AlertNotifyLog notifyLog(Long alertId, String ruleCode, String channel,
      String status, String target, String message) {
    AlertNotifyLog log = new AlertNotifyLog();
    log.setAlertId(alertId);
    log.setRuleCode(ruleCode);
    log.setNotifyChannel(channel);
    log.setNotifyStatus(status);
    log.setNotifyTarget(target);
    log.setMessage(message);
    log.setNotifyTime(LocalDateTime.now());
    return log;
  }

  private String trimMessage(Exception ex) {
    String msg = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    return msg.length() > 300 ? msg.substring(0, 300) : msg;
  }

  private AlertEvent alert(StockConfig config, AlertRule rule, String metricCode, String title,
      String message, double metricValue, double thresholdValue) {
    LocalDateTime now = LocalDateTime.now();
    AlertEvent event = new AlertEvent();
    event.setStockCode(config.getStockCode());
    event.setStockName(config.getDisplayName());
    event.setAlertType(rule.getAlertType());
    event.setRuleId(rule.getId());
    event.setRuleCode(rule.getRuleCode());
    event.setSeverity(rule.getSeverity());
    event.setTitle(title);
    event.setMessage(message);
    event.setMetricCode(metricCode);
    event.setMetricValue(metricValue);
    event.setThresholdValue(thresholdValue);
    event.setMetricUnit(metricUnit(rule, metricCode));
    event.setStatus("OPEN");
    event.setTriggerCount(1);
    event.setFirstTriggerTime(now);
    event.setLastTriggerTime(now);
    event.setCreateTime(now);
    event.setUpdateTime(now);
    return event;
  }

  private Map<String, AlertRule> enabledRules() {
    List<AlertRule> rules = alertRuleMapper.findEnabled();
    if (rules.isEmpty()) return Map.of();
    List<AlertRuleCondition> conditions = alertRuleMapper.findConditionsByRuleIds(rules.stream().map(AlertRule::getId).toList());
    Map<Long, List<AlertRuleCondition>> conditionMap = conditions.stream().collect(Collectors.groupingBy(AlertRuleCondition::getRuleId));
    for (AlertRule rule : rules) {
      rule.setConditions(conditionMap.getOrDefault(rule.getId(), List.of()));
    }
    return rules.stream().collect(Collectors.toMap(AlertRule::getRuleCode, Function.identity()));
  }

  private boolean matches(AlertRule rule, String metricCode, double value) {
    AlertRuleCondition condition = condition(rule, metricCode);
    if (condition == null) return false;
    double threshold = condition.getThresholdValue() != null ? condition.getThresholdValue() : 0;
    String operator = condition.getOperator() == null ? ">=" : condition.getOperator();
    return switch (operator) {
      case ">" -> value > threshold;
      case "<" -> value < threshold;
      case "<=" -> value <= threshold;
      case "=" -> Double.compare(value, threshold) == 0;
      default -> value >= threshold;
    };
  }

  private double threshold(AlertRule rule, String metricCode, double fallback) {
    AlertRuleCondition condition = condition(rule, metricCode);
    return condition != null && condition.getThresholdValue() != null ? condition.getThresholdValue() : fallback;
  }

  private String metricUnit(AlertRule rule, String metricCode) {
    AlertRuleCondition condition = condition(rule, metricCode);
    return condition == null ? null : condition.getUnit();
  }

  private AlertRuleCondition condition(AlertRule rule, String metricCode) {
    return rule.getConditions().stream()
        .filter(item -> metricCode.equals(item.getMetricCode()))
        .findFirst()
        .orElse(null);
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
