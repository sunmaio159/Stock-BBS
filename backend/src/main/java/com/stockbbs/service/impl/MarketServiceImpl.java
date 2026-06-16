package com.stockbbs.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockbbs.mapper.CollectTaskMapper;
import com.stockbbs.mapper.MarketMapper;
import com.stockbbs.mapper.StockConfigMapper;
import com.stockbbs.model.CollectTask;
import com.stockbbs.model.CollectTaskRun;
import com.stockbbs.model.MarketKlineDay;
import com.stockbbs.model.MarketQuoteRealtime;
import com.stockbbs.model.StockConfig;
import com.stockbbs.service.MarketService;
import com.stockbbs.util.CollectTaskHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class MarketServiceImpl implements MarketService {
  private static final Logger log = LoggerFactory.getLogger(MarketServiceImpl.class);
  private static final String SOURCE = "EASTMONEY";
  private static final String TASK_QUOTE = "MARKET_QUOTE";
  private static final String TASK_KLINE_DAY = "MARKET_KLINE_DAY";
  private static final DateTimeFormatter QUOTE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
  private static final DateTimeFormatter TRADE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

  private final MarketMapper marketMapper;
  private final CollectTaskMapper collectTaskMapper;
  private final StockConfigMapper stockConfigMapper;
  private final HttpClient httpClient;
  private final ObjectMapper objectMapper;
  private static final String[] QUOTE_USER_AGENTS = {
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36",
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36",
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:127.0) Gecko/20100101 Firefox/127.0",
  };
  private static final Random UA_RANDOM = new Random();

  public MarketServiceImpl(MarketMapper marketMapper, CollectTaskMapper collectTaskMapper,
      StockConfigMapper stockConfigMapper, ObjectMapper objectMapper) {
    this.marketMapper = marketMapper;
    this.collectTaskMapper = collectTaskMapper;
    this.stockConfigMapper = stockConfigMapper;
    this.objectMapper = objectMapper;
    this.httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();
  }

  @Override
  public MarketQuoteRealtime getLatestQuote(String stockCode) {
    return marketMapper.findLatestQuote(stockCode);
  }

  @Override
  public List<MarketQuoteRealtime> getLatestQuotes(List<String> codes) {
    return marketMapper.findLatestQuotes(codes == null ? List.of() : codes);
  }

  @Override
  public List<Map<String, Object>> getOverview(int limit) {
    if (limit <= 0 || limit > 200) limit = 50;
    return marketMapper.findMarketOverview(limit);
  }

  @Override
  public List<MarketKlineDay> getKlineDays(String stockCode, int limit) {
    if (limit <= 0 || limit > 500) limit = 120;
    return marketMapper.findKlineDays(stockCode, limit);
  }

  @Override
  public Map<String, Object> collectQuotes(List<String> codes) {
    List<String> targets = normalizeCodes(codes);
    CollectTask task = requireTask(TASK_QUOTE);
    CollectTaskRun run = startRun(task.getId(), String.join(",", targets));
    try {
      List<MarketQuoteRealtime> quotes = fetchQuotes(targets);
      for (MarketQuoteRealtime quote : quotes) {
        marketMapper.insertQuote(quote);
      }
      finishRun(run, quotes.isEmpty() ? "EMPTY" : "SUCCESS", quotes.size(), null);
      updateSource(quotes.isEmpty() ? "行情接口返回空结果" : null);
      return Map.of("requested", targets.size(), "saved", quotes.size(), "status", run.getStatus());
    } catch (Exception ex) {
      finishRun(run, "FAILED", 0, trimMessage(ex));
      updateSource(trimMessage(ex));
      throw new IllegalStateException("行情采集失败：" + trimMessage(ex), ex);
    }
  }

  @Override
  public Map<String, Object> collectKline(String stockCode, int limit) {
    String code = normalizeCode(stockCode);
    if (limit <= 0 || limit > 300) limit = 120;
    CollectTask task = requireTask(TASK_KLINE_DAY);
    CollectTaskRun run = startRun(task.getId(), code);
    try {
      List<MarketKlineDay> klines = fetchKline(code, limit);
      for (MarketKlineDay kline : klines) {
        marketMapper.upsertKlineDay(kline);
      }
      finishRun(run, klines.isEmpty() ? "EMPTY" : "SUCCESS", klines.size(), null);
      updateSource(klines.isEmpty() ? "日K接口返回空结果" : null);
      return Map.of("stockCode", code, "saved", klines.size(), "status", run.getStatus());
    } catch (Exception ex) {
      finishRun(run, "FAILED", 0, trimMessage(ex));
      updateSource(trimMessage(ex));
      throw new IllegalStateException("日K采集失败：" + trimMessage(ex), ex);
    }
  }

  @Override
  public List<String> getCodesWithKline() {
    return marketMapper.findCodesWithKline();
  }

  private List<String> normalizeCodes(List<String> codes) {
    return CollectTaskHelper.normalizeCodes(codes, () ->
        stockConfigMapper.findByIsMonitor(1).stream().map(StockConfig::getStockCode).toList());
  }

  private String normalizeCode(String code) {
    return code == null ? "" : code.trim();
  }

  private CollectTask requireTask(String taskType) {
    CollectTask task = collectTaskMapper.findByTaskType(taskType);
    if (task == null) {
      throw new IllegalStateException("采集任务未初始化：" + taskType + "，请先执行增量迁移脚本");
    }
    return task;
  }

  private CollectTaskRun startRun(Long taskId, String targetCode) {
    return CollectTaskHelper.startRun(collectTaskMapper, taskId, targetCode);
  }

  private void finishRun(CollectTaskRun run, String status, int successCount, String errorMessage) {
    CollectTaskHelper.finishRun(run, collectTaskMapper, status, successCount, errorMessage);
  }

  private void updateSource(String errorMessage) {
    if (errorMessage == null || errorMessage.isBlank()) {
      collectTaskMapper.upsertSourceSuccess(SOURCE);
    } else {
      collectTaskMapper.upsertSourceFailure(SOURCE, errorMessage);
    }
  }

  private List<MarketQuoteRealtime> fetchQuotes(List<String> codes) throws IOException, InterruptedException {
    if (codes.isEmpty()) return List.of();
    // 优先尝试东方财富 push2 API
    try {
      return fetchQuotesEastmoney(codes);
    } catch (IOException ex) {
      log.warn("[market-quote] push2 failed ({}), falling back to sina", ex.getMessage());
    }
    // 备用：新浪 hq.sinajs.cn
    return fetchQuotesSina(codes);
  }

  private List<MarketQuoteRealtime> fetchQuotesEastmoney(List<String> codes) throws IOException, InterruptedException {
    String secids = codes.stream().map(this::toSecid).collect(Collectors.joining(","));
    String fields = "f12,f14,f2,f3,f4,f5,f6,f8,f124";
    String url = "https://push2.eastmoney.com/api/qt/ulist.np/get?fltt=2&fields="
        + URLEncoder.encode(fields, StandardCharsets.UTF_8)
        + "&secids=" + URLEncoder.encode(secids, StandardCharsets.UTF_8);
    JsonNode diff = requestJson(url).path("data").path("diff");
    List<MarketQuoteRealtime> quotes = new ArrayList<>();
    if (!diff.isArray()) return quotes;
    for (JsonNode item : diff) {
      MarketQuoteRealtime quote = new MarketQuoteRealtime();
      quote.setStockCode(text(item, "f12"));
      quote.setStockName(text(item, "f14"));
      quote.setPrice(decimal(item, "f2"));
      quote.setChangePct(decimal(item, "f3"));
      quote.setChangeAmount(decimal(item, "f4"));
      quote.setVolume(longValue(item, "f5"));
      quote.setAmount(decimal(item, "f6"));
      quote.setTurnover(decimal(item, "f8"));
      quote.setQuoteTime(quoteTime(item.path("f124").asLong(0)));
      quote.setSourceType(SOURCE);
      if (quote.getStockCode() != null && !quote.getStockCode().isBlank()) {
        quotes.add(quote);
      }
    }
    return quotes;
  }

  private List<MarketQuoteRealtime> fetchQuotesSina(List<String> codes) throws IOException, InterruptedException {
    List<MarketQuoteRealtime> quotes = new ArrayList<>();
    for (String code : codes) {
      String symbol = (code.startsWith("6") || code.startsWith("9") ? "sh" : "sz") + code;
      String url = "https://hq.sinajs.cn/list=" + symbol;
      try {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(15))
            .header("User-Agent", QUOTE_USER_AGENTS[UA_RANDOM.nextInt(QUOTE_USER_AGENTS.length)])
            .header("Referer", "https://finance.sina.com.cn/")
            .GET()
            .build();
        HttpResponse<byte[]> response = httpClient.send(request,
            HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() >= 400) continue;
        String body = new String(response.body(), java.nio.charset.Charset.forName("GBK"));
        int firstQuote = body.indexOf('"');
        int lastQuote = body.lastIndexOf('"');
        if (firstQuote < 0 || lastQuote <= firstQuote) continue;
        String[] fields = body.substring(firstQuote + 1, lastQuote).split(",");
        if (fields.length < 32 || fields[0].isBlank()) continue;
        MarketQuoteRealtime quote = new MarketQuoteRealtime();
        quote.setStockCode(code);
        quote.setStockName(fields[0]);
        quote.setPrice(parseDecimal(fields[3]));
        quote.setChangePct(parseDecimal(fields[3] != null && fields[2] != null
            ? BigDecimal.valueOf((Double.parseDouble(fields[3]) - Double.parseDouble(fields[2]))
                / Double.parseDouble(fields[2]) * 100).setScale(2, java.math.RoundingMode.HALF_UP).toString()
            : null));
        quote.setChangeAmount(parseDecimal(fields[3] != null && fields[2] != null
            ? BigDecimal.valueOf(Double.parseDouble(fields[3]) - Double.parseDouble(fields[2]))
                .setScale(2, java.math.RoundingMode.HALF_UP).toString()
            : null));
        quote.setVolume(parseLong(fields[8]));
        quote.setAmount(parseDecimal(fields[9]));
        quote.setTurnover(null);
        quote.setQuoteTime(LocalDateTime.now());
        quote.setSourceType("SINA");
        quotes.add(quote);
      } catch (IOException | InterruptedException ex) {
        log.warn("[market-quote] sina fallback failed for {}: {}", code, ex.getMessage());
      }
    }
    return quotes;
  }

  private List<MarketKlineDay> fetchKline(String code, int limit) {
    // 1) 东方财富 push2his（主源，指数退避重试）
    try {
      List<MarketKlineDay> result = tryFetchKlineEastmoney(code, limit);
      if (!result.isEmpty()) return result;
    } catch (Exception ex) {
      log.warn("[market-kline] push2his failed for {}: {}", code, ex.getMessage());
    }
    // 2) 腾讯财经 qfqday
    try {
      List<MarketKlineDay> result = tryFetchKlineTencent(code, limit);
      if (!result.isEmpty()) return result;
    } catch (Exception ex) {
      log.warn("[market-kline] tencent failed for {}: {}", code, ex.getMessage());
    }
    // 3) 新浪日K JSON (scale=240)
    try {
      List<MarketKlineDay> result = tryFetchKlineSina(code, limit);
      if (!result.isEmpty()) return result;
    } catch (Exception ex) {
      log.warn("[market-kline] sina failed for {}: {}", code, ex.getMessage());
    }
    log.warn("[market-kline] all sources failed for {}", code);
    return List.of();
  }

  private List<MarketKlineDay> tryFetchKlineSina(String code, int limit) {
    String prefix = (code.startsWith("6") || code.startsWith("9")) ? "sh" : "sz";
    String url = "https://quotes.sina.cn/cn/api/json_v2.php/CN_MarketData.getKLineData?symbol="
        + prefix + code + "&scale=240&datalen=" + Math.min(Math.max(limit, 10), 800);
    try {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
          .timeout(Duration.ofSeconds(15))
          .header("User-Agent", QUOTE_USER_AGENTS[UA_RANDOM.nextInt(QUOTE_USER_AGENTS.length)])
          .header("Referer", "https://finance.sina.com.cn/")
          .GET()
          .build();
      HttpResponse<String> response = httpClient.send(request,
          HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (response.statusCode() >= 400) return List.of();
      JsonNode arr = objectMapper.readTree(response.body());
      if (!arr.isArray() || arr.size() == 0) return List.of();
      List<MarketKlineDay> result = new ArrayList<>();
      for (JsonNode item : arr) {
        String dayStr = item.path("day").asText("");
        if (dayStr.length() >= 10) dayStr = dayStr.substring(0, 10);
        if (dayStr.isBlank()) continue;
        String open = item.path("open").asText("");
        String close = item.path("close").asText("");
        String high = item.path("high").asText("");
        String low = item.path("low").asText("");
        String volume = item.path("volume").asText("");
        MarketKlineDay kline = new MarketKlineDay();
        kline.setStockCode(code);
        kline.setTradeDate(LocalDate.parse(dayStr, TRADE_DATE_FORMAT));
        kline.setOpen(parseDecimal(open));
        kline.setClose(parseDecimal(close));
        kline.setHigh(parseDecimal(high));
        kline.setLow(parseDecimal(low));
        long vol = 0;
        try { vol = Long.parseLong(volume); } catch (Exception ignored) {}
        kline.setVolume(vol);
        BigDecimal avgPrice = parseDecimal(close);
        if (avgPrice != null && vol > 0) {
          kline.setAmount(avgPrice.multiply(BigDecimal.valueOf(vol)));
        }
        result.add(kline);
      }
      return result;
    } catch (Exception ex) {
      log.warn("[market-kline] sina fallback failed for {}: {}", code, ex.getMessage());
      return List.of();
    }
  }

  private List<MarketKlineDay> tryFetchKlineTencent(String code, int limit) throws IOException, InterruptedException {
    String prefix = (code.startsWith("6") || code.startsWith("9")) ? "sh" : "sz";
    String url = "https://web.ifzq.gtimg.cn/appstock/app/fqkline/get?param=" + prefix + code
        + ",day,,," + Math.min(limit, 300) + ",qfq";
    try {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
          .timeout(Duration.ofSeconds(15))
          .header("User-Agent", QUOTE_USER_AGENTS[UA_RANDOM.nextInt(QUOTE_USER_AGENTS.length)])
          .header("Referer", "https://finance.qq.com/")
          .GET()
          .build();
      HttpResponse<String> response = httpClient.send(request,
          HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (response.statusCode() >= 400) return List.of();
      JsonNode root = objectMapper.readTree(response.body());
      JsonNode dayData = root.path("data").path(prefix + code).path("qfqday");
      if (!dayData.isArray() || dayData.size() == 0) {
        dayData = root.path("data").path(prefix + code).path("day");
      }
      if (!dayData.isArray() || dayData.size() == 0) return List.of();
      List<MarketKlineDay> result = new ArrayList<>();
      for (JsonNode item : dayData) {
        if (!item.isArray() || item.size() < 6) continue;
        String tradeDateStr = item.get(0).asText("");
        if (tradeDateStr.isBlank()) continue;
        String openStr = item.get(1).asText("");
        String closeStr = item.get(2).asText("");
        String highStr = item.get(3).asText("");
        String lowStr = item.get(4).asText("");
        String volStr = item.get(5).asText("");
        // volume in 手（百股）→ 转为股
        long volumeInShares = 0;
        try { volumeInShares = (long)(Double.parseDouble(volStr) * 100); } catch (Exception ignored) {}
        MarketKlineDay kline = new MarketKlineDay();
        kline.setStockCode(code);
        kline.setTradeDate(LocalDate.parse(tradeDateStr, TRADE_DATE_FORMAT));
        kline.setOpen(parseDecimal(openStr));
        kline.setClose(parseDecimal(closeStr));
        kline.setHigh(parseDecimal(highStr));
        kline.setLow(parseDecimal(lowStr));
        kline.setVolume(volumeInShares);
        // 计算近似成交额 = 均价 × 成交量
        BigDecimal avgPrice = parseDecimal(closeStr);
        if (avgPrice != null && volumeInShares > 0) {
          kline.setAmount(avgPrice.multiply(BigDecimal.valueOf(volumeInShares)));
        }
        result.add(kline);
      }
      return result;
    } catch (Exception ex) {
      log.warn("[market-kline] tencent fallback failed for {}: {}", code, ex.getMessage());
      return List.of();
    }
  }

  private List<MarketKlineDay> tryFetchKlineEastmoney(String code, int limit) throws IOException, InterruptedException {
    return tryFetchKlineEastmoney(code, limit, 1);
  }

  private List<MarketKlineDay> tryFetchKlineEastmoney(String code, int limit, int fqt) throws IOException, InterruptedException {
    String url = "https://push2his.eastmoney.com/api/qt/stock/kline/get?fields1=f1,f2,f3,f4,f5,f6&fields2=f51,f52,f53,f54,f55,f56,f57&klt=101&fqt="
        + fqt + "&end=20500101&lmt="
        + limit + "&secid=" + URLEncoder.encode(toSecid(code), StandardCharsets.UTF_8);
    JsonNode klines = requestJsonWithRetry(url, KLINE_MAX_RETRIES, 2000L).path("data").path("klines");
    List<MarketKlineDay> result = new ArrayList<>();
    if (!klines.isArray()) return result;
    for (JsonNode item : klines) {
      String[] parts = item.asText("").split(",");
      if (parts.length < 7) continue;
      MarketKlineDay kline = new MarketKlineDay();
      kline.setStockCode(code);
      kline.setTradeDate(LocalDate.parse(parts[0], TRADE_DATE_FORMAT));
      kline.setOpen(parseDecimal(parts[1]));
      kline.setClose(parseDecimal(parts[2]));
      kline.setHigh(parseDecimal(parts[3]));
      kline.setLow(parseDecimal(parts[4]));
      kline.setVolume(parseLong(parts[5]));
      kline.setAmount(parseDecimal(parts[6]));
      result.add(kline);
    }
    return result;
  }

  private static final int JSON_MAX_RETRIES = 2;
  private static final int KLINE_MAX_RETRIES = 2;

  private JsonNode requestJson(String url) throws IOException, InterruptedException {
    return requestJsonWithRetry(url, JSON_MAX_RETRIES, 1000L);
  }

  private JsonNode requestJsonWithRetry(String url, int maxRetries, long baseDelayMs) throws IOException, InterruptedException {
    IOException lastEx = null;
    for (int attempt = 0; attempt <= maxRetries; attempt++) {
      if (attempt > 0) {
        long delay = baseDelayMs * (1L << attempt); // exponential backoff: 1s, 2s, 4s, 8s...
        Thread.sleep(delay);
      }
      try {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(20))
            .header("User-Agent", QUOTE_USER_AGENTS[UA_RANDOM.nextInt(QUOTE_USER_AGENTS.length)])
            .header("Accept", "application/json, text/plain, */*")
            .header("Referer", "https://quote.eastmoney.com/")
            .GET()
            .build();
        HttpResponse<String> response = httpClient.send(request,
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() >= 400) {
          throw new IOException("HTTP " + response.statusCode());
        }
        return objectMapper.readTree(response.body());
      } catch (IOException ex) {
        lastEx = ex;
        log.warn("[market-json] attempt={}/{} url={} error={}",
            attempt + 1, maxRetries + 1,
            url.substring(0, Math.min(80, url.length())), ex.getMessage());
      }
    }
    throw lastEx;
  }

  private String toSecid(String code) {
    String normalized = normalizeCode(code);
    if (normalized.startsWith("6") || normalized.startsWith("9")) return "1." + normalized;
    return "0." + normalized;
  }

  private String text(JsonNode node, String field) {
    JsonNode value = node.path(field);
    return value.isMissingNode() || value.isNull() || "-".equals(value.asText()) ? null : value.asText();
  }

  private BigDecimal decimal(JsonNode node, String field) {
    return parseDecimal(node.path(field).asText(null));
  }

  private BigDecimal parseDecimal(String value) {
    if (value == null || value.isBlank() || "-".equals(value)) return null;
    try {
      return new BigDecimal(value.trim());
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private Long longValue(JsonNode node, String field) {
    return parseLong(node.path(field).asText(null));
  }

  private Long parseLong(String value) {
    if (value == null || value.isBlank() || "-".equals(value)) return null;
    try {
      return new BigDecimal(value.trim()).longValue();
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private LocalDateTime quoteTime(long epochSeconds) {
    if (epochSeconds > 0) {
      return LocalDateTime.ofEpochSecond(epochSeconds, 0, java.time.ZoneOffset.ofHours(8));
    }
    return LocalDateTime.parse(LocalDateTime.now().format(QUOTE_TIME_FORMAT), QUOTE_TIME_FORMAT);
  }

  private String trimMessage(Exception ex) {
    return CollectTaskHelper.trimMessage(ex, 900);
  }
}
