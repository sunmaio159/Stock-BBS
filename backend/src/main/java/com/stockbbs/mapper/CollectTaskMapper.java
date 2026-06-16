package com.stockbbs.mapper;

import com.stockbbs.model.CollectTask;
import com.stockbbs.model.CollectTaskRun;
import com.stockbbs.model.DataSourceStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface CollectTaskMapper {

  List<Map<String, Object>> findTaskSummaries();

  CollectTask findByTaskType(@Param("taskType") String taskType);

  CollectTask findById(@Param("id") Long id);

  List<CollectTaskRun> findRuns(@Param("taskId") Long taskId, @Param("limit") int limit);

  List<DataSourceStatus> findSources();

  int insertRun(CollectTaskRun run);

  int updateRun(CollectTaskRun run);

  int upsertSourceSuccess(@Param("sourceType") String sourceType);

  int upsertSourceFailure(@Param("sourceType") String sourceType, @Param("message") String message);

  int deleteRunsByTaskId(@Param("taskId") Long taskId);

  int deleteTaskById(@Param("id") Long id);
}
