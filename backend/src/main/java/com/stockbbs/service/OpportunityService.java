package com.stockbbs.service;

import java.util.List;
import java.util.Map;

public interface OpportunityService {
    /** 获取当天机会信号列表（转为 Map 供前端使用） */
    List<Map<String, Object>> findOpportunities(int limit);
}
