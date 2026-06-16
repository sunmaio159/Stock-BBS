package com.stockbbs.mapper;

import com.stockbbs.model.DataQualityCheckResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface DataQualityMapper {

  List<Map<String, Object>> findEnabledRules();

  List<String> findMonitorCodes();

  int countQuotes(@Param("stockCode") String stockCode);

  int countKlines(@Param("stockCode") String stockCode);

  int countFactors(@Param("stockCode") String stockCode);

  List<Map<String, Object>> findLatestTaskRuns();

  List<DataQualityCheckResult> findRecentResults(@Param("status") String status, @Param("limit") int limit);

  List<Map<String, Object>> findSummary();

  int insertResult(DataQualityCheckResult result);
}
