package com.stockbbs.controller;

import com.stockbbs.service.FoundationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/calendar")
public class TradeCalendarController {
  private final FoundationService foundationService;

  public TradeCalendarController(FoundationService foundationService) {
    this.foundationService = foundationService;
  }

  @GetMapping("/today")
  public ResponseEntity<Map<String, Object>> today() {
    return ResponseEntity.ok(foundationService.todayCalendar());
  }

  @GetMapping("/trade-days")
  public ResponseEntity<List<Map<String, Object>>> tradeDays(@RequestParam(defaultValue = "30") Integer limit) {
    return ResponseEntity.ok(foundationService.tradeDays(limit != null ? limit : 30));
  }

  @GetMapping("/prev-trade-day")
  public ResponseEntity<Map<String, Object>> prev(@RequestParam(required = false) String date) {
    return ResponseEntity.ok(foundationService.prevTradeDay(date));
  }

  @GetMapping("/next-trade-day")
  public ResponseEntity<Map<String, Object>> next(@RequestParam(required = false) String date) {
    return ResponseEntity.ok(foundationService.nextTradeDay(date));
  }

  @PostMapping("/sync")
  public ResponseEntity<Map<String, Object>> sync() {
    return ResponseEntity.ok(foundationService.syncCalendar());
  }
}
