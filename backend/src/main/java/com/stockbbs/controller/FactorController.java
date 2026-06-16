package com.stockbbs.controller;

import com.stockbbs.model.ApiResponse;
import com.stockbbs.model.FactorDaily;
import com.stockbbs.service.FactorService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/factors")
public class FactorController {
  private final FactorService factorService;

  public FactorController(FactorService factorService) {
    this.factorService = factorService;
  }

  @GetMapping("/{code}/daily")
  public ResponseEntity<ApiResponse<FactorDaily>> latestDaily(@PathVariable String code) {
    FactorDaily factor = factorService.getLatestDaily(code);
    return factor == null
        ? ResponseEntity.status(404).body(ApiResponse.notFound("未找到因子数据：" + code))
        : ResponseEntity.ok(ApiResponse.success(factor));
  }

  @GetMapping("/rank")
  public ResponseEntity<ApiResponse<List<Map<String, Object>>>> rank(
      @RequestParam(defaultValue = "total_score") String factor,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tradeDate,
      @RequestParam(defaultValue = "50") Integer limit) {
    return ResponseEntity.ok(ApiResponse.success(factorService.getRank(factor, tradeDate, limit != null ? limit : 50)));
  }

  @PostMapping("/calc/daily")
  public ResponseEntity<ApiResponse<Map<String, Object>>> calculateDaily(@RequestBody(required = false) Map<String, List<String>> body) {
    List<String> codes = body == null ? List.of() : body.getOrDefault("codes", List.of());
    if (codes.size() > 200) {
      return ResponseEntity.badRequest().body(ApiResponse.badRequest("单次最多计算 200 只股票因子"));
    }
    return ResponseEntity.ok(ApiResponse.success(factorService.calculateDaily(codes)));
  }
}
