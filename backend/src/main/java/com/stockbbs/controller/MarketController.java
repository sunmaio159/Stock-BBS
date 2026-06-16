package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.MarketKlineDay;
import com.stockbbs.model.MarketQuoteRealtime;
import com.stockbbs.service.MarketService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/market")
public class MarketController {
  private final MarketService marketService;

  public MarketController(MarketService marketService) {
    this.marketService = marketService;
  }

  @GetMapping("/quote/{code}")
  public ResponseEntity<ApiResponse<MarketQuoteRealtime>> quote(@PathVariable String code) {
    MarketQuoteRealtime quote = marketService.getLatestQuote(code);
    return quote == null
        ? ResponseEntity.status(404).body(ApiResponse.notFound("未找到股票行情：" + code))
        : ResponseEntity.ok(ApiResponse.success(quote));
  }

  @GetMapping("/quotes")
  public ResponseEntity<ApiResponse<List<MarketQuoteRealtime>>> quotes(@RequestParam(required = false) List<String> codes) {
    return ResponseEntity.ok(ApiResponse.success(marketService.getLatestQuotes(codes)));
  }

  @GetMapping("/kline/{code}")
  public ResponseEntity<ApiResponse<List<MarketKlineDay>>> kline(@PathVariable String code,
      @RequestParam(defaultValue = "120") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(marketService.getKlineDays(code, limit != null ? limit : 120)));
  }

  @GetMapping("/overview")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> overview(@RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(marketService.getOverview(limit != null ? limit : 50)));
  }

  @PostMapping("/collect")
  public ResponseEntity<ApiResponse<Map<String, Object>>> collectQuotes(@RequestBody(required = false) Map<String, List<String>> body) {
    List<String> codes = body == null ? List.of() : body.get("codes");
    if (codes.size() > 100) {
      return ResponseEntity.badRequest().body(ApiResponse.badRequest("单次最多采集 100 只股票"));
    }
    return ResponseEntity.ok(ApiResponse.success(marketService.collectQuotes(codes)));
  }

  @PostMapping("/kline/{code}/collect")
  public ResponseEntity<ApiResponse<Map<String, Object>>> collectKline(@PathVariable String code,
      @RequestParam(defaultValue = "120") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(marketService.collectKline(code, limit != null ? limit : 120)));
  }
}
