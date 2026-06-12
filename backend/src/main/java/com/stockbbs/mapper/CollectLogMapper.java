package com.stockbbs.mapper;

import com.stockbbs.model.CollectLog;
import org.apache.ibatis.annotations.Mapper;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface CollectLogMapper {

  List<CollectLog> findTop10ByOrderByCollectTimeDesc();

  List<Map<String, Object>> findCollectHealth(@Param("limit") int limit);

  Map<String, Object> findRecentStatus(@Param("stockCode") String stockCode,
      @Param("since") LocalDateTime since);

  int insert(CollectLog log);
}
