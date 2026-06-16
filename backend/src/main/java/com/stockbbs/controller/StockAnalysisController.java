package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.MarketKlineDay;
import com.stockbbs.model.MarketQuoteRealtime;
import com.stockbbs.service.MarketService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/stock-analysis")
public class StockAnalysisController {
  private final MarketService marketService;

  public StockAnalysisController(MarketService marketService) {
    this.marketService = marketService;
  }

  @GetMapping("/{code}")
  public ResponseEntity<ApiResponse<Map<String, Object>>> analyze(@PathVariable String code) {
    Map<String, Object> result = new LinkedHashMap<>();
    MarketQuoteRealtime quote = marketService.getLatestQuote(code);
    result.put("quote", quote != null ? quote : Map.of());
    List<MarketKlineDay> klines = marketService.getKlineDays(code, 60);
    result.put("klines", klines != null ? klines : List.of());
    return ResponseEntity.ok(ApiResponse.success(result));
  }
}
