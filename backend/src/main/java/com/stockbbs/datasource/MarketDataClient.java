package com.stockbbs.datasource;

import java.util.Map;

public interface MarketDataClient {

  String sourceCode();

  Map<String, Object> quote(String stockCode);
}
