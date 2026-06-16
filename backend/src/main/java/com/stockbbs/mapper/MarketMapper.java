package com.stockbbs.mapper;

import com.stockbbs.model.MarketKlineDay;
import com.stockbbs.model.MarketQuoteRealtime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface MarketMapper {

  MarketQuoteRealtime findLatestQuote(@Param("stockCode") String stockCode);

  List<MarketQuoteRealtime> findLatestQuotes(@Param("codes") List<String> codes);

  List<Map<String, Object>> findMarketOverview(@Param("limit") int limit);

  List<MarketKlineDay> findKlineDays(@Param("stockCode") String stockCode, @Param("limit") int limit);

  int insertQuote(MarketQuoteRealtime quote);

  int upsertKlineDay(MarketKlineDay kline);

  int deleteQuoteByStockCode(@Param("stockCode") String stockCode);

  int deleteKlineByStockCode(@Param("stockCode") String stockCode);

  /** 获取有 K 线数据的股票代码列表（用于定时因子计算） */
  List<String> findCodesWithKline();
}
