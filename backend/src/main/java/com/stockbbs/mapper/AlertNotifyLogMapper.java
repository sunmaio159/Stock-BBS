package com.stockbbs.mapper;

import com.stockbbs.model.AlertNotifyLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AlertNotifyLogMapper {

  List<AlertNotifyLog> findRecent(@Param("limit") int limit);

  int insert(AlertNotifyLog log);
}
