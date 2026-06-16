package com.stockbbs.service;

import com.stockbbs.model.OpportunitySignal;
import com.stockbbs.model.ScreenResult;
import com.stockbbs.model.ScreenStrategy;

import java.util.List;
import java.util.Map;

public interface ScreenerService {

  List<ScreenStrategy> listStrategies();

  Map<String, Object> runStrategy(Long strategyId);

  List<ScreenResult> recentResults(Long strategyId, int limit);

  List<OpportunitySignal> todaySignals(int limit);
}
