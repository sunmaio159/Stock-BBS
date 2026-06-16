package com.stockbbs.mapper;

import com.stockbbs.model.FactorDaily;
import com.stockbbs.model.MarketKlineDay;
import com.stockbbs.model.StockScoreDaily;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface FactorMapper {

  List<String> findCodesWithKline();

  List<MarketKlineDay> findRecentKlines(@Param("stockCode") String stockCode, @Param("limit") int limit);

  Map<String, Object> findLatestQuoteMetrics(@Param("stockCode") String stockCode);

  FactorDaily findLatestFactor(@Param("stockCode") String stockCode);

  List<Map<String, Object>> findFactorRank(@Param("factor") String factor, @Param("tradeDate") LocalDate tradeDate, @Param("limit") int limit);

  LocalDate findLatestTradeDate();

  int upsertFactorDaily(FactorDaily factor);

  int upsertStockScore(StockScoreDaily score);

  int deleteFactorByStockCode(@Param("stockCode") String stockCode);

  int deleteScoreByStockCode(@Param("stockCode") String stockCode);
}
