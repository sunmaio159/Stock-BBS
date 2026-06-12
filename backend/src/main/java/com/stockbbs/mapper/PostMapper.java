package com.stockbbs.mapper;

import com.stockbbs.model.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface PostMapper {

  Post findByFid(@Param("fid") String fid);

  List<Post> findTop5ByStockCodeAndPublishTimeNotNullOrderByPublishTimeDesc(
      @Param("stockCode") String stockCode);

  List<Post> findTop50ByStockCodeOrderByPublishTimeDesc(@Param("stockCode") String stockCode);

  long countByStockCode(@Param("stockCode") String stockCode);

  List<Map<String, Object>> findOverviewBatch(@Param("codes") List<String> codes);

  List<Post> findByCondition(@Param("stockCode") String stockCode,
      @Param("keyword") String keyword,
      @Param("postSource") String postSource);

  List<Post> findTopHotByStockCode(@Param("stockCode") String stockCode, @Param("limit") int limit);

  List<Map<String, Object>> findHotRank(@Param("since") LocalDateTime since, @Param("limit") int limit);

  Map<String, Object> findStockPostStats(@Param("stockCode") String stockCode,
      @Param("since24h") LocalDateTime since24h,
      @Param("since7d") LocalDateTime since7d);

  int insert(Post post);

  int update(Post post);

  int countByCondition(@Param("stockCode") String stockCode,
      @Param("keyword") String keyword,
      @Param("postSource") String postSource);
}
