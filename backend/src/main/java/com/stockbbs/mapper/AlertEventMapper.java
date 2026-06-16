package com.stockbbs.mapper;

import com.stockbbs.model.AlertEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AlertEventMapper {

  List<AlertEvent> findRecent(@Param("status") String status, @Param("limit") int limit);

  List<AlertEvent> findOpenByStockCode(@Param("stockCode") String stockCode, @Param("limit") int limit);

  AlertEvent findOpenToday(@Param("stockCode") String stockCode,
      @Param("alertType") String alertType,
      @Param("startOfDay") LocalDateTime startOfDay);

  long countOpenByStockCode(@Param("stockCode") String stockCode);

  int insert(AlertEvent alertEvent);

  int bump(AlertEvent alertEvent);

  /** 关闭告警（设为 CLOSED 状态） */
  int close(@Param("id") Long id, @Param("closeTime") LocalDateTime closeTime);
}
