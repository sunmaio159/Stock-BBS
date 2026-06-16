package com.stockbbs.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stockbbs.model.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

@RestController
@RequestMapping("/api/sector")
public class SectorController {
  private final HttpClient httpClient;
  private final ObjectMapper objectMapper;

  public SectorController(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
    this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
  }

  @GetMapping("/heatmap")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> heatmap(@RequestParam(defaultValue = "50") Integer limit) {
    try {
      JsonNode diff = fetchEastMoney("https://push2.eastmoney.com/api/qt/clist/get?pn=1&pz=" + limit
          + "&po=1&np=1&fltt=2&invt=2&fid=f62&fs=m:90+t:3&fields=f12,f14,f2,f3,f4,f62,f63,f64,f104,f105");
      List<Map<String, Object>> list = new ArrayList<>();
      if (diff != null && diff.isArray()) {
        for (JsonNode item : diff) {
          Map<String, Object> entry = new LinkedHashMap<>();
          entry.put("code", item.path("f12").asText(""));
          entry.put("name", item.path("f14").asText(""));
          entry.put("price", item.path("f2").asText("0"));
          entry.put("changePct", item.path("f3").asText("0"));
          entry.put("netInflow", item.path("f62").asText("0"));
          list.add(entry);
        }
      }
      return ResponseEntity.ok(ApiResponse.success(list));
    } catch (Exception e) {
      return ResponseEntity.ok(ApiResponse.success(List.of()));
    }
  }

  @GetMapping("/hot-themes")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> hotThemes(@RequestParam(defaultValue = "30") Integer limit) {
    try {
      JsonNode diff = fetchEastMoney("https://push2.eastmoney.com/api/qt/clist/get?pn=1&pz=" + limit
          + "&po=1&np=1&fltt=2&invt=2&fid=f3&fs=m:90+t:3&fields=f12,f14,f2,f3,f4,f104,f105,f136");
      List<Map<String, Object>> list = new ArrayList<>();
      if (diff != null && diff.isArray()) {
        for (JsonNode item : diff) {
          Map<String, Object> entry = new LinkedHashMap<>();
          entry.put("code", item.path("f12").asText(""));
          entry.put("name", item.path("f14").asText(""));
          entry.put("changePct", item.path("f3").asText("0"));
          entry.put("price", item.path("f2").asText("0"));
          entry.put("upCount", item.path("f104").asText("0"));
          entry.put("downCount", item.path("f105").asText("0"));
          list.add(entry);
        }
      }
      return ResponseEntity.ok(ApiResponse.success(list));
    } catch (Exception e) {
      return ResponseEntity.ok(ApiResponse.success(List.of()));
    }
  }

  @GetMapping("/market-index")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> marketIndex() {
    try {
      JsonNode diff = fetchEastMoney(
          "https://push2.eastmoney.com/api/qt/ulist.np/get?fltt=2&fields=f2,f3,f4,f12,f14&secids=1.000001,0.399001,0.399006,1.000688,1.000016");
      List<Map<String, Object>> list = new ArrayList<>();
      if (diff != null && diff.isArray()) {
        for (JsonNode item : diff) {
          Map<String, Object> entry = new LinkedHashMap<>();
          entry.put("code", item.path("f12").asText(""));
          entry.put("name", item.path("f14").asText(""));
          entry.put("price", item.path("f2").asText("0"));
          entry.put("changePct", item.path("f3").asText("0"));
          list.add(entry);
        }
      }
      return ResponseEntity.ok(ApiResponse.success(list));
    } catch (Exception e) {
      return ResponseEntity.ok(ApiResponse.success(List.of()));
    }
  }

  private JsonNode fetchEastMoney(String url) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(URI.create(url))
        .timeout(Duration.ofSeconds(15))
        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
        .header("Referer", "https://quote.eastmoney.com/")
        .GET().build();
    HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    return objectMapper.readTree(resp.body()).path("data").path("diff");
  }
}
