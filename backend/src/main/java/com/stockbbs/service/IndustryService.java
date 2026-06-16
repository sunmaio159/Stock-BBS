package com.stockbbs.service;

import java.util.List;
import java.util.Map;

public interface IndustryService {
  Map<String, Object> getIndustryChain(String industryCode);
  List<Map<String, Object>> getIndustryList();
  Map<String, Object> getStockIndustry(String stockCode);
}
