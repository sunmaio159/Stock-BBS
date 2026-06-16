package com.stockbbs.mapper;

import com.stockbbs.model.StockMaster;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface StockMasterMapper {

  List<StockMaster> findByKeyword(@Param("keyword") String keyword, @Param("limit") int limit);

  StockMaster findByStockCode(@Param("stockCode") String stockCode);

  List<Map<String, Object>> findWatchlistGroups();

  int upsert(StockMaster stock);

  int addWatchlistItem(@Param("groupId") Long groupId, @Param("stockCode") String stockCode);

  int deleteWatchlistItem(@Param("groupId") Long groupId, @Param("stockCode") String stockCode);

  int deleteByStockCode(@Param("stockCode") String stockCode);

  int deleteWatchlistByStockCode(@Param("stockCode") String stockCode);
}
