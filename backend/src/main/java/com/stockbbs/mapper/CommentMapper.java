package com.stockbbs.mapper;

import com.stockbbs.model.Comment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface CommentMapper {

  List<Comment> findByPostFidOrderByReplyFloorAsc(@Param("postFid") String postFid);

  List<Comment> findByStockCodeOrderByCollectTimeDesc(@Param("stockCode") String stockCode);

  List<Comment> findPageByStockCode(@Param("stockCode") String stockCode,
      @Param("offset") int offset, @Param("limit") int limit);

  List<Comment> findRecentByStockCode(@Param("stockCode") String stockCode,
      @Param("since") LocalDateTime since);

  Comment findByReplyId(@Param("replyId") String replyId);

  int deleteByPostFid(@Param("postFid") String postFid);

  boolean existsByReplyId(@Param("replyId") String replyId);

  long countByPostFid(@Param("postFid") String postFid);

  long countByStockCode(@Param("stockCode") String stockCode);

  Map<String, Object> findStockCommentStats(@Param("stockCode") String stockCode,
      @Param("since24h") LocalDateTime since24h);

  int insert(Comment comment);

  int update(Comment comment);
}
