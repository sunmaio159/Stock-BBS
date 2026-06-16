package com.stockbbs.datasource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class EastmoneyMarketClient implements MarketDataClient {

  private final RestTemplate restTemplate;
  private final ObjectMapper objectMapper;

  public EastmoneyMarketClient(RestTemplate restTemplate, ObjectMapper objectMapper) {
    this.restTemplate = restTemplate;
    this.objectMapper = objectMapper;
  }

  @Override
  public String sourceCode() {
    return "eastmoney_quote";
  }

  @Override
  public Map<String, Object> quote(String stockCode) {
    String normalized = stockCode == null || stockCode.isBlank() ? "600519" : stockCode.trim();
    String fields = "f12,f14,f2,f3,f4,f5,f6,f8,f124";
    String url = "https://push2.eastmoney.com/api/qt/ulist.np/get?fltt=2&fields="
        + URLEncoder.encode(fields, StandardCharsets.UTF_8)
        + "&secids=" + URLEncoder.encode(toSecid(normalized), StandardCharsets.UTF_8);
    String body = restTemplate.getForObject(url, String.class);
    try {
      JsonNode first = objectMapper.readTree(body).path("data").path("diff").path(0);
      if (first.isMissingNode() || first.isNull()) {
        throw new IllegalStateException("东方财富行情无有效数据");
      }
      LinkedHashMap<String, Object> result = new LinkedHashMap<>();
      result.put("sourceCode", sourceCode());
      result.put("stockCode", first.path("f12").asText(normalized));
      result.put("stockName", first.path("f14").asText(""));
      result.put("price", number(first.path("f2")));
      result.put("changePct", number(first.path("f3")));
      result.put("changeAmount", number(first.path("f4")));
      result.put("volume", first.path("f5").asLong(0));
      result.put("amount", number(first.path("f6")));
      result.put("turnover", number(first.path("f8")));
      result.put("quoteTime", first.path("f124").asLong(0));
      result.put("fetchTime", LocalDateTime.now().toString());
      return result;
    } catch (Exception ex) {
      throw new IllegalStateException("东方财富行情解析失败：" + ex.getMessage(), ex);
    }
  }

  private String toSecid(String code) {
    return (code.startsWith("6") || code.startsWith("9") ? "1." : "0.") + code;
  }

  private Double number(JsonNode node) {
    if (node == null || node.isMissingNode() || node.isNull() || "-".equals(node.asText())) return null;
    return node.asDouble();
  }
}
