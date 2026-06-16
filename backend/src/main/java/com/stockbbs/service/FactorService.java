package com.stockbbs.service;

import com.stockbbs.model.FactorDaily;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface FactorService {

  Map<String, Object> calculateDaily(List<String> codes);

  FactorDaily getLatestDaily(String stockCode);

  List<Map<String, Object>> getRank(String factor, LocalDate tradeDate, int limit);
}
