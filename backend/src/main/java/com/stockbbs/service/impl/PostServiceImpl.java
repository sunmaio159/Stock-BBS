package com.stockbbs.service.impl;

import com.stockbbs.mapper.PostMapper;
import com.stockbbs.mapper.SentimentMapper;
import com.stockbbs.mapper.StockConfigMapper;
import com.stockbbs.model.Post;
import com.stockbbs.model.Sentiment;
import com.stockbbs.model.StockConfig;
import com.stockbbs.service.CrawlerService;
import com.stockbbs.service.PostService;
import com.stockbbs.service.SentimentService;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

@Service
public class PostServiceImpl implements PostService {

  private static final Logger log = LoggerFactory.getLogger(PostServiceImpl.class);

  private final PostMapper postMapper;
  private final SentimentMapper sentimentMapper;
  private final SentimentService sentimentService;
  private final CrawlerService crawlerService;
  private final StockConfigMapper stockConfigMapper;
  private final Executor crawlExecutor;

  public PostServiceImpl(PostMapper postMapper, SentimentMapper sentimentMapper,
      SentimentService sentimentService, CrawlerService crawlerService,
      StockConfigMapper stockConfigMapper, Executor crawlExecutor) {
    this.postMapper = postMapper;
    this.sentimentMapper = sentimentMapper;
    this.sentimentService = sentimentService;
    this.crawlerService = crawlerService;
    this.stockConfigMapper = stockConfigMapper;
    this.crawlExecutor = crawlExecutor;
  }

  @Override
  public Map<String, Object> getPosts(String stockCode, String keyword, String postSource, int page, int size) {
    PageHelper.startPage(page, size);
    List<Post> list = postMapper.findByCondition(stockCode, keyword, postSource);
    PageInfo<Post> pageInfo = new PageInfo<>(list);

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("content", pageInfo.getList());
    result.put("totalElements", pageInfo.getTotal());
    result.put("totalPages", pageInfo.getPages());
    result.put("currentPage", pageInfo.getPageNum());
    result.put("pageSize", pageInfo.getPageSize());
    return result;
  }

  @Override
  @CacheEvict(value = {"overview"}, allEntries = true, beforeInvocation = true)
  @Transactional
  public Map<String, Object> refreshPosts(List<String> stockCodes) throws Exception {
    List<String> requestedCodes = stockCodes == null ? List.of() : stockCodes.stream()
        .filter(code -> code != null && !code.isBlank())
        .map(String::trim)
        .toList();
    log.info("[refresh] start requestedCodes={}", requestedCodes);

    List<Post> fetched;
    if (requestedCodes.isEmpty()) {
      fetched = List.of();
    } else {
      List<CompletableFuture<List<Post>>> futures = requestedCodes.stream()
          .map(code -> CompletableFuture.supplyAsync(() -> {
            try {
              return crawlerService.crawlPosts(code);
            } catch (Exception ex) {
              log.warn("[refresh-crawl] stockCode={} error={}", code, ex.getMessage());
              return List.<Post>of();
            }
          }, crawlExecutor))
          .toList();

      fetched = futures.stream()
          .flatMap(f -> {
            try {
              return f.join().stream();
            } catch (Exception ex) {
              log.warn("[refresh-crawl] future join failed: {}", ex.getMessage());
              return java.util.stream.Stream.<Post>empty();
            }
          })
          .collect(Collectors.toList());
    }
    log.info("[refresh] crawler returned {} posts", fetched.size());
    fillStockMetadata(fetched, requestedCodes);

    List<Post> changedPosts = new ArrayList<>();
    int added = 0, updated = 0, unchanged = 0;

    for (Post post : fetched) {
      Post existing = postMapper.findByFid(post.getFid());
      if (existing == null) {
        savePost(post);
        changedPosts.add(post);
        added++;
        log.info("[refresh] added fid={}, stockCode={}, title={}",
            post.getFid(), post.getStockCode(), post.getTitle());
        continue;
      }

      boolean changed = false;
      if ((existing.getContent() == null || existing.getContent().isBlank())
          && post.getContent() != null && !post.getContent().isBlank()) {
        existing.setContent(post.getContent());
        changed = true;
      }
      if ((existing.getAuthor() == null || existing.getAuthor().isBlank())
          && post.getAuthor() != null && !post.getAuthor().isBlank()) {
        existing.setAuthor(post.getAuthor());
        changed = true;
      }
      if (existing.getPublishTime() == null && post.getPublishTime() != null) {
        existing.setPublishTime(post.getPublishTime());
        changed = true;
      }
      String mergedSource = mergePostSource(existing.getPostSource(), post.getPostSource());
      if (!Objects.equals(existing.getPostSource(), mergedSource)) {
        existing.setPostSource(mergedSource);
        changed = true;
      }

      if (changed) {
        existing.setUpdateTime(LocalDateTime.now());
        postMapper.update(existing);
        changedPosts.add(existing);
        updated++;
        log.info("[refresh] updated fid={}, stockCode={}, title={}",
            existing.getFid(), existing.getStockCode(), existing.getTitle());
      } else {
        unchanged++;
      }
    }

    analyzeBatch(changedPosts);
    log.info("[refresh] summary requested={}, fetched={}, added={}, updated={}, unchanged={}, saved={}",
        requestedCodes.size(), fetched.size(), added, updated, unchanged, added + updated);

    Map<String, Object> dimensions = new LinkedHashMap<>();
    for (String code : requestedCodes) {
      Map<String, Object> stats = crawlerService.getLastCrawlStats(code);
      if (stats != null && !stats.isEmpty()) {
        dimensions.put(code, stats);
      }
    }

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("requested", requestedCodes.size());
    result.put("codes", requestedCodes);
    result.put("fetched", fetched.size());
    result.put("added", added);
    result.put("updated", updated);
    result.put("unchanged", unchanged);
    result.put("saved", added + updated);
    result.put("dimensions", dimensions);
    result.put("timestamp", LocalDateTime.now().toString());
    return result;
  }

  @Override
  @Transactional
  public Post savePost(Post post) {
    if (post.getPublishTime() == null) {
      post.setPublishTime(LocalDateTime.now());
    }
    post.setUpdateTime(LocalDateTime.now());
    postMapper.insert(post);
    return post;
  }

  @Override
  @Cacheable(value = "overview", key = "#stockCode")
  public Map<String, Object> getOverview(String stockCode) {
    StockConfig config = stockConfigMapper.findByStockCode(stockCode);
    String stockName = config != null && config.getStockName() != null && !config.getStockName().isBlank()
        ? config.getStockName() : stockCode;
    String gubaName = config != null && config.getGubaName() != null && !config.getGubaName().isBlank()
        ? config.getGubaName() : stockName + "吧";
    List<Post> recent = postMapper.findTop5ByStockCodeAndPublishTimeNotNullOrderByPublishTimeDesc(stockCode);
    if (recent.isEmpty()) {
      return Map.of(
          "stockCode", stockCode,
          "stockName", stockName,
          "gubaName", gubaName,
          "total", 0L,
          "latestPostTime", "无",
          "sentimentSummary", "无数据"
      );
    }

    long total = postMapper.countByStockCode(stockCode);
    String time = recent.get(0).getPublishTime().toLocalDate().toString();
    double sentimentScore = recent.stream().mapToDouble(this::sentimentScore).sum();

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("stockCode", stockCode);
    result.put("stockName", stockName);
    result.put("gubaName", gubaName);
    result.put("total", total);
    result.put("latestPostTime", time);
    result.put("sentimentSummary", String.format("最近5贴情感指数%.2f", sentimentScore));
    return result;
  }

  @Override
  public List<Map<String, Object>> getOverviewBatch(List<String> stockCodes) {
    if (stockCodes == null || stockCodes.isEmpty()) {
      return List.of();
    }
    Map<String, StockConfig> configByCode = stockConfigMapper.findByStockCodeIn(stockCodes).stream()
        .collect(Collectors.toMap(StockConfig::getStockCode, config -> config, (left, right) -> left));
    List<Map<String, Object>> rows = postMapper.findOverviewBatch(stockCodes);
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      String code = (String) row.get("stockCode");
      StockConfig config = configByCode.get(code);
      String stockName = config != null && config.getStockName() != null && !config.getStockName().isBlank()
          ? config.getStockName() : code;
      String gubaName = config != null && config.getGubaName() != null && !config.getGubaName().isBlank()
          ? config.getGubaName() : stockName + "吧";
      long total = ((Number) row.get("total")).longValue();
      String latestPostTime = row.get("latestPostTime") != null ? row.get("latestPostTime").toString() : "无";
      double sentimentScore = row.get("sentimentScore") != null ? ((Number) row.get("sentimentScore")).doubleValue() : 0.0;

      Map<String, Object> entry = new LinkedHashMap<>();
      entry.put("stockCode", code);
      entry.put("stockName", stockName);
      entry.put("gubaName", gubaName);
      entry.put("total", total);
      entry.put("latestPostTime", latestPostTime);
      entry.put("sentimentSummary", String.format("最近5贴情感指数%.2f", sentimentScore));
      result.add(entry);
    }
    Set<String> foundCodes = result.stream().map(m -> (String) m.get("stockCode")).collect(Collectors.toSet());
    for (String code : stockCodes) {
      if (!foundCodes.contains(code)) {
        StockConfig config = configByCode.get(code);
        String stockName = config != null && config.getStockName() != null && !config.getStockName().isBlank()
            ? config.getStockName() : code;
        String gubaName = config != null && config.getGubaName() != null && !config.getGubaName().isBlank()
            ? config.getGubaName() : stockName + "吧";
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("stockCode", code);
        entry.put("stockName", stockName);
        entry.put("gubaName", gubaName);
        entry.put("total", 0L);
        entry.put("latestPostTime", "无");
        entry.put("sentimentSummary", "无数据");
        result.add(entry);
      }
    }
    return result;
  }

  @Override
  public List<String> getMonitorCodes() {
    return stockConfigMapper.findByIsMonitor(1).stream()
        .map(StockConfig::getStockCode)
        .toList();
  }

  @Override
  @Transactional
  public List<String> getDueMonitorCodes() {
    LocalDateTime now = LocalDateTime.now();
    List<StockConfig> configs = stockConfigMapper.findByIsMonitor(1);

    List<String> dueCodes = configs.stream()
        .filter(config -> isDue(config, now))
        .map(StockConfig::getStockCode)
        .toList();
    log.info("[scheduled] getDueMonitorCodes: due={}/{} intervalCheck={}",
        dueCodes.size(), configs.size(), dueCodes.isEmpty() ? "none" : dueCodes);
    return dueCodes;
  }

  @Override
  @Transactional
  public void markMonitorCodesCollected(List<String> stockCodes) {
    if (stockCodes == null || stockCodes.isEmpty()) {
      return;
    }
    LocalDateTime now = LocalDateTime.now();
    List<StockConfig> configs = stockConfigMapper.findByStockCodeIn(stockCodes);
    for (StockConfig config : configs) {
      config.setLastCollectTime(now);
      stockConfigMapper.update(config);
    }
    log.info("[scheduled] marked {} monitor stocks collected: {}", configs.size(), stockCodes);
  }

  private boolean isDue(StockConfig config, LocalDateTime now) {
    int intervalMinutes = config.getCollectInterval() != null && config.getCollectInterval() > 0
        ? config.getCollectInterval() : 60;
    LocalDateTime lastCollectTime = config.getLastCollectTime();
    return lastCollectTime == null || !now.isBefore(lastCollectTime.plusMinutes(intervalMinutes));
  }

  @Override
  public List<Map<String, Object>> getSentimentHistory(String stockCode, int days) {
    if (days <= 0 || days > 90) days = 7;
    LocalDateTime since = LocalDateTime.now().minusDays(days);
    List<Map<String, Object>> rows = sentimentMapper.findDailySentimentHistory(stockCode, since);
    List<Map<String, Object>> result = new ArrayList<>();
    for (Map<String, Object> row : rows) {
      Map<String, Object> entry = new LinkedHashMap<>();
      entry.put("date", row.get("statDate") != null ? row.get("statDate").toString() : "");
      entry.put("avgScore", row.get("avgScore") != null ? row.get("avgScore") : 0);
      entry.put("positive", ((Number) row.get("positive")).intValue());
      entry.put("neutral", ((Number) row.get("neutral")).intValue());
      entry.put("negative", ((Number) row.get("negative")).intValue());
      entry.put("total", ((Number) row.get("total")).intValue());
      result.add(entry);
    }
    return result;
  }

  private String mergePostSource(String existingSource, String newSource) {
    LinkedHashSet<String> sources = new LinkedHashSet<>();
    addPostSources(sources, existingSource);
    addPostSources(sources, newSource);
    if (sources.isEmpty()) {
      sources.add("LATEST_POST");
    }
    return String.join(",", sources);
  }

  private void addPostSources(Set<String> sources, String source) {
    if (source == null || source.isBlank()) {
      return;
    }
    for (String item : source.split(",")) {
      String trimmed = item.trim();
      if (!trimmed.isBlank()) {
        sources.add(trimmed);
      }
    }
  }

  private void fillStockMetadata(List<Post> posts, List<String> requestedCodes) {
    if (posts.isEmpty()) {
      return;
    }

    Map<String, StockConfig> configByCode = stockConfigMapper.findByStockCodeIn(requestedCodes).stream()
        .collect(Collectors.toMap(StockConfig::getStockCode, config -> config, (left, right) -> left));

    for (Post post : posts) {
      StockConfig config = configByCode.get(post.getStockCode());
      if (post.getStockName() == null || post.getStockName().isBlank()) {
        post.setStockName(config != null && config.getStockName() != null && !config.getStockName().isBlank()
            ? config.getStockName() : post.getStockCode());
      }
      if (post.getGubaName() == null || post.getGubaName().isBlank()) {
        post.setGubaName(config != null && config.getGubaName() != null && !config.getGubaName().isBlank()
            ? config.getGubaName() : post.getStockName() + "吧");
      }
      if (post.getTitle() == null || post.getTitle().isBlank()) {
        post.setTitle("无标题");
      }
      if (post.getPostSource() == null || post.getPostSource().isBlank()) {
        post.setPostSource("LATEST_POST");
      }
    }
  }

  private double sentimentScore(Post post) {
    Sentiment sentiment = sentimentMapper.findTopByPostIdAndSource(
        post.getId(), Sentiment.Source.CONTENT.name());
    return sentiment != null && sentiment.getScore() != null ? sentiment.getScore() : 0.0;
  }

  private void analyzeBatch(List<Post> posts) {
    if (posts.isEmpty()) {
      log.info("[sentiment] skip analyze because no changed posts");
      return;
    }

    List<Long> postIds = posts.stream().map(Post::getId).toList();
    List<Map<String, Object>> existingRows = sentimentMapper.findBatchScores(postIds, Sentiment.Source.CONTENT.name());
    Set<Long> existingPostIds = existingRows.stream()
        .map(arr -> ((Number) arr.get("postId")).longValue())
        .collect(Collectors.toSet());

    List<Sentiment> sentiments = new ArrayList<>();
    for (Post post : posts) {
      if (existingPostIds.contains(post.getId())) {
        log.debug("[sentiment] skip postId={} already analyzed", post.getId());
        continue;
      }
      String text = Optional.ofNullable(post.getTitle()).orElse("") + " "
          + Optional.ofNullable(post.getContent()).orElse("");
      Sentiment sentiment = sentimentService.predict(post, text);
      sentiment.setPostId(post.getId());
      sentiments.add(sentiment);
    }
    if (!sentiments.isEmpty()) {
      sentimentMapper.insertBatch(sentiments);
    }
    log.info("[sentiment] analyzed {} new posts (skipped {} existing)",
        sentiments.size(), existingPostIds.size());
  }
}
