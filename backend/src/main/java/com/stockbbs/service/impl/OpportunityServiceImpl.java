package com.stockbbs.service.impl;

import com.stockbbs.model.OpportunitySignal;
import com.stockbbs.service.OpportunityService;
import com.stockbbs.service.ScreenerService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OpportunityServiceImpl implements OpportunityService {
    private final ScreenerService screenerService;

    public OpportunityServiceImpl(ScreenerService screenerService) {
        this.screenerService = screenerService;
    }

    @Override
    public List<Map<String, Object>> findOpportunities(int limit) {
        List<OpportunitySignal> signals = screenerService.todaySignals(limit);
        List<Map<String, Object>> result = new ArrayList<>();
        for (OpportunitySignal signal : signals) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("signalCode", signal.getSignalCode());
            entry.put("stockCode", signal.getStockCode());
            entry.put("stockName", signal.getStockName());
            entry.put("signalType", signal.getSignalType());
            entry.put("signalLevel", signal.getSignalLevel());
            entry.put("score", signal.getScore() != null ? signal.getScore() : BigDecimal.ZERO);
            entry.put("reason", signal.getReason());
            entry.put("signalTime", signal.getSignalTime() != null ? signal.getSignalTime().toString() : null);
            result.add(entry);
        }
        return result;
    }
}