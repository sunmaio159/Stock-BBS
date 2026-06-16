package com.stockbbs.service;

import com.stockbbs.model.MarketKlineDay;
import com.stockbbs.model.MarketQuoteRealtime;

import java.util.List;
import java.util.Map;

public interface MarketService {

  MarketQuoteRealtime getLatestQuote(String stockCode);

  List<MarketQuoteRealtime> getLatestQuotes(List<String> codes);

  List<Map<String, Object>> getOverview(int limit);

  List<MarketKlineDay> getKlineDays(String stockCode, int limit);

  Map<String, Object> collectQuotes(List<String> codes);

  Map<String, Object> collectKline(String stockCode, int limit);

  /** 获取有 K 线数据的股票代码列表 */
  List<String> getCodesWithKline();
}
