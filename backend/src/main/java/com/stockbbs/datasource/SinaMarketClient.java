package com.stockbbs.datasource;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class SinaMarketClient implements MarketDataClient {

  private final RestTemplate restTemplate;

  public SinaMarketClient(RestTemplate restTemplate) {
    this.restTemplate = restTemplate;
  }

  @Override
  public String sourceCode() {
    return "sina_quote";
  }

  @Override
  public Map<String, Object> quote(String stockCode) {
    String normalized = normalize(stockCode);
    String symbol = (normalized.startsWith("6") ? "sh" : "sz") + normalized;
    String url = "https://hq.sinajs.cn/list=" + symbol;
    byte[] bytes = restTemplate.getForObject(url, byte[].class);
    String body = bytes == null ? "" : new String(bytes, Charset.forName("GBK"));
    int firstQuote = body.indexOf('"');
    int lastQuote = body.lastIndexOf('"');
    if (firstQuote < 0 || lastQuote <= firstQuote) {
      throw new IllegalStateException("新浪行情返回格式异常");
    }
    String[] fields = body.substring(firstQuote + 1, lastQuote).split(",");
    if (fields.length < 32 || fields[0].isBlank()) {
      throw new IllegalStateException("新浪行情无有效数据");
    }
    LinkedHashMap<String, Object> result = new LinkedHashMap<>();
    result.put("sourceCode", sourceCode());
    result.put("stockCode", normalized);
    result.put("stockName", fields[0]);
    result.put("open", decimal(fields[1]));
    result.put("prevClose", decimal(fields[2]));
    result.put("price", decimal(fields[3]));
    result.put("high", decimal(fields[4]));
    result.put("low", decimal(fields[5]));
    result.put("volume", longValue(fields[8]));
    result.put("amount", decimal(fields[9]));
    result.put("quoteTime", fields[30] + " " + fields[31]);
    result.put("fetchTime", LocalDateTime.now().toString());
    return result;
  }

  private String normalize(String code) {
    return code == null || code.isBlank() ? "600519" : code.trim();
  }

  private Double decimal(String value) {
    try {
      return value == null || value.isBlank() ? null : Double.parseDouble(value);
    } catch (Exception ex) {
      return null;
    }
  }

  private Long longValue(String value) {
    try {
      return value == null || value.isBlank() ? null : Long.parseLong(value);
    } catch (Exception ex) {
      return null;
    }
  }
}
