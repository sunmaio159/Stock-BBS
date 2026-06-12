package com.stockbbs.model;

import java.time.LocalDateTime;

public class Comment {
  private Long id;
  private String replyId;
  private String postFid;
  private String stockCode;
  private String author;
  private String userId;
  private String content;
  private String replyTime;
  private Integer likeCount = 0;
  private Integer isHot = 0;
  private Integer isAuthor = 0;
  private Integer replyFloor = 0;
  private String parentReplyId;
  private String replyToName;
  private LocalDateTime collectTime = LocalDateTime.now();
  private LocalDateTime updateTime = LocalDateTime.now();

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getReplyId() { return replyId; }
  public void setReplyId(String replyId) { this.replyId = replyId; }
  public String getPostFid() { return postFid; }
  public void setPostFid(String postFid) { this.postFid = postFid; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public String getAuthor() { return author; }
  public void setAuthor(String author) { this.author = author; }
  public String getUserId() { return userId; }
  public void setUserId(String userId) { this.userId = userId; }
  public String getContent() { return content; }
  public void setContent(String content) { this.content = content; }
  public String getReplyTime() { return replyTime; }
  public void setReplyTime(String replyTime) { this.replyTime = replyTime; }
  public Integer getLikeCount() { return likeCount; }
  public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
  public Integer getIsHot() { return isHot; }
  public void setIsHot(Integer isHot) { this.isHot = isHot; }
  public Integer getIsAuthor() { return isAuthor; }
  public void setIsAuthor(Integer isAuthor) { this.isAuthor = isAuthor; }
  public Integer getReplyFloor() { return replyFloor; }
  public void setReplyFloor(Integer replyFloor) { this.replyFloor = replyFloor; }
  public String getParentReplyId() { return parentReplyId; }
  public void setParentReplyId(String parentReplyId) { this.parentReplyId = parentReplyId; }
  public String getReplyToName() { return replyToName; }
  public void setReplyToName(String replyToName) { this.replyToName = replyToName; }
  public LocalDateTime getCollectTime() { return collectTime; }
  public void setCollectTime(LocalDateTime collectTime) { this.collectTime = collectTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
