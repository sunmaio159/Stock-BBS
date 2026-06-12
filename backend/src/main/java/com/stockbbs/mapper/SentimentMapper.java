package com.stockbbs.mapper;

import com.stockbbs.model.Sentiment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface SentimentMapper {

  Sentiment findTopByPostIdAndSource(@Param("postId") Long postId,
      @Param("source") String source);

  List<Map<String, Object>> findBatchScores(@Param("postIds") List<Long> postIds,
      @Param("source") String source);

  List<Map<String, Object>> findDailySentimentHistory(@Param("stockCode") String stockCode,
      @Param("since") LocalDateTime since);

  Map<String, Object> findSentimentSummary(@Param("stockCode") String stockCode,
      @Param("since") LocalDateTime since);

  int insert(Sentiment sentiment);

  int insertBatch(List<Sentiment> sentiments);
}
