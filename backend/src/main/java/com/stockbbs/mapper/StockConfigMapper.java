package com.stockbbs.mapper;

import com.stockbbs.model.StockConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface StockConfigMapper {

  List<StockConfig> findByIsMonitor(@Param("isMonitor") Integer isMonitor);

  StockConfig findByStockCode(@Param("stockCode") String stockCode);

  List<StockConfig> findByStockCodeIn(@Param("codes") List<String> codes);

  int insert(StockConfig config);

  int update(StockConfig config);

  int deleteByStockCode(@Param("stockCode") String stockCode);
}
