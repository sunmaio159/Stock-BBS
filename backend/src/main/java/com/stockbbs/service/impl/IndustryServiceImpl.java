
package com.stockbbs.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockbbs.service.IndustryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@Service
public class IndustryServiceImpl implements IndustryService {
    private static final Logger log = LoggerFactory.getLogger(IndustryServiceImpl.class);
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public IndustryServiceImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    @Override
    public Map<String, Object> getIndustryChain(String industryCode) {
        Map<String, Object> result = new LinkedHashMap<>();
        // 1. 从东方财富获取产业链数据
        String url = "https://push2.eastmoney.com/api/qt/clist/get?pn=1&pz=50&po=1&np=1&fltt=2&invt=2&fid=f3&fs=b%3A" + industryCode + "&fields=f2,f3,f4,f12,f14,f15,f16,f17,f18,f20,f21";
        try {
            JsonNode data = requestJson(url);
            JsonNode diff = data.path("data").path("diff");
            List<Map<String, Object>> stocks = new ArrayList<>();
            if (diff.isArray()) {
                for (JsonNode item : diff) {
                    Map<String, Object> stock = new LinkedHashMap<>();
                    stock.put("code", item.path("f12").asText(""));
                    stock.put("name", item.path("f14").asText(""));
                    stock.put("price", item.path("f2").asText("0"));
                    stock.put("changePct", item.path("f3").asText("0"));
                    stock.put("volume", item.path("f17").asText("0"));
                    stock.put("amount", item.path("f18").asText("0"));
                    stock.put("turnover", item.path("f20").asText("0"));
                    stock.put("marketCap", item.path("f21").asText("0"));
                    stocks.add(stock);
                }
            }
            result.put("stocks", stocks);
            result.put("total", stocks.size());
        } catch (Exception e) {
            log.warn("[industry] fetch failed: {}", e.getMessage());
            result.put("stocks", List.of());
            result.put("total", 0);
            result.put("error", e.getMessage());
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getIndustryList() {
        String url = "https://push2.eastmoney.com/api/qt/clist/get?pn=1&pz=100&po=1&np=1&fltt=2&invt=2&fid=f3&fs=m:90+t:2&fields=f2,f3,f4,f12,f14,f104,f105,f136";
        try {
            JsonNode data = requestJson(url);
            JsonNode diff = data.path("data").path("diff");
            List<Map<String, Object>> list = new ArrayList<>();
            if (diff.isArray()) {
                for (JsonNode item : diff) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("code", item.path("f12").asText(""));
                    entry.put("name", item.path("f14").asText(""));
                    entry.put("changePct", item.path("f3").asText("0"));
                    list.add(entry);
                }
            }
            return list;
        } catch (Exception e) {
            log.warn("[industryList] fetch failed: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public Map<String, Object> getStockIndustry(String stockCode) {
        Map<String, Object> result = new LinkedHashMap<>();
        String prefix = stockCode.startsWith("6") || stockCode.startsWith("9") ? "1." : "0.";
        String url = "https://push2.eastmoney.com/api/qt/stock/get?secid=" + prefix + stockCode
            + "&fields=f57,f58,f116";
        try {
            JsonNode data = requestJson(url);
            JsonNode d = data.path("data");
            result.put("code", d.path("f57").asText(""));
            result.put("name", d.path("f58").asText(""));
            result.put("marketCap", d.path("f116").asText("0"));
        } catch (Exception e) {
            log.warn("[stockIndustry] fetch failed: {}", e.getMessage());
        }
        return result;
    }

    private JsonNode requestJson(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(15))
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Referer", "https://quote.eastmoney.com/")
            .GET()
            .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        return objectMapper.readTree(response.body());
    }
}
