package com.stockbbs.controller;

import com.stockbbs.mapper.FactorMapper;
import com.stockbbs.mapper.MarketMapper;
import com.stockbbs.mapper.StockMasterMapper;
import com.stockbbs.model.StockMaster;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stocks")
public class StockController {
  private final StockMasterMapper stockMasterMapper;
  private final MarketMapper marketMapper;
  private final FactorMapper factorMapper;

  public StockController(StockMasterMapper stockMasterMapper, MarketMapper marketMapper, FactorMapper factorMapper) {
    this.stockMasterMapper = stockMasterMapper;
    this.marketMapper = marketMapper;
    this.factorMapper = factorMapper;
  }

  @GetMapping
  public ResponseEntity<List<StockMaster>> search(
      @RequestParam(required = false) String keyword,
      @RequestParam(defaultValue = "50") Integer limit) {
    int safeLimit = limit == null || limit <= 0 || limit > 200 ? 50 : limit;
    return ResponseEntity.ok(stockMasterMapper.findByKeyword(keyword, safeLimit));
  }

  @GetMapping("/{code}")
  public ResponseEntity<StockMaster> detail(@PathVariable String code) {
    StockMaster stock = stockMasterMapper.findByStockCode(code);
    return stock == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(stock);
  }

  @PostMapping("/import")
  public ResponseEntity<Map<String, Object>> importStocks(@RequestBody List<StockMaster> stocks) {
    if (stocks != null && stocks.size() > 500) {
      return ResponseEntity.badRequest().body(Map.of("error", "单次最多导入 500 只股票"));
    }
    int saved = 0;
    if (stocks != null) {
      for (StockMaster stock : stocks) {
        if (stock.getStockCode() == null || stock.getStockCode().isBlank()) continue;
        if (stock.getStockName() == null || stock.getStockName().isBlank()) stock.setStockName(stock.getStockCode());
        if (stock.getMarket() == null || stock.getMarket().isBlank()) stock.setMarket("A_SHARE");
        if (stock.getStatus() == null || stock.getStatus().isBlank()) stock.setStatus("NORMAL");
        stockMasterMapper.upsert(stock);
        saved++;
      }
    }
    return ResponseEntity.ok(Map.of("saved", saved));
  }

  @GetMapping("/watchlists")
  public ResponseEntity<List<Map<String, Object>>> watchlists() {
    return ResponseEntity.ok(stockMasterMapper.findWatchlistGroups());
  }

  @PostMapping("/watchlists/{groupId}/items")
  public ResponseEntity<Map<String, Object>> addWatchlistItem(@PathVariable Long groupId, @RequestBody Map<String, String> body) {
    String stockCode = body.get("stockCode");
    if (stockCode == null || stockCode.isBlank()) {
      return ResponseEntity.badRequest().body(Map.of("error", "stockCode is required"));
    }
    stockMasterMapper.addWatchlistItem(groupId, stockCode);
    return ResponseEntity.ok(Map.of("added", stockCode));
  }

  @DeleteMapping("/watchlists/{groupId}/items/{code}")
  public ResponseEntity<Map<String, Object>> deleteWatchlistItem(@PathVariable Long groupId, @PathVariable String code) {
    stockMasterMapper.deleteWatchlistItem(groupId, code);
    return ResponseEntity.ok(Map.of("deleted", code));
  }

  @DeleteMapping("/{code}")
  @Transactional
  public ResponseEntity<Map<String, Object>> deleteStock(@PathVariable String code,
      @RequestParam(defaultValue = "false") boolean confirm) {
    if (!confirm) {
      return ResponseEntity.badRequest().body(Map.of("error", "请确认删除操作（confirm=true），此操作将级联删除该股票的所有相关数据（行情、K线、因子、评分、自选等）"));
    }
    // Clean up all related data regardless of whether stock_master record exists
    stockMasterMapper.deleteWatchlistByStockCode(code);
    marketMapper.deleteQuoteByStockCode(code);
    marketMapper.deleteKlineByStockCode(code);
    factorMapper.deleteFactorByStockCode(code);
    factorMapper.deleteScoreByStockCode(code);
    stockMasterMapper.deleteByStockCode(code);
    return ResponseEntity.ok(Map.of("deleted", code, "message", "已删除股票 " + code + " 及其所有关联数据"));
  }
}
