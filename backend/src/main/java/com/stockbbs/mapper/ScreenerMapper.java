package com.stockbbs.mapper;

import com.stockbbs.model.OpportunitySignal;
import com.stockbbs.model.ScreenCondition;
import com.stockbbs.model.ScreenResult;
import com.stockbbs.model.ScreenStrategy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface ScreenerMapper {

  List<ScreenStrategy> findStrategies();

  ScreenStrategy findStrategyById(@Param("id") Long id);

  List<ScreenCondition> findConditionsByStrategyIds(@Param("strategyIds") List<Long> strategyIds);

  List<Map<String, Object>> findLatestFactorRows();

  List<ScreenResult> findRecentResults(@Param("strategyId") Long strategyId, @Param("limit") int limit);

  List<OpportunitySignal> findTodaySignals(@Param("limit") int limit);

  int deleteTodaySignal(@Param("signalCode") String signalCode);

  int insertResult(ScreenResult result);

  int insertSignal(OpportunitySignal signal);
}
