package com.stockbbs.model;

import java.time.LocalDateTime;

public class CollectLog {
  private Long id;
  private String stockCode;
  private Integer collectStatus;
  private String collectMessage;
  private Integer postCount = 0;
  private Integer commentCount = 0;
  private LocalDateTime collectTime = LocalDateTime.now();

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public Integer getCollectStatus() { return collectStatus; }
  public void setCollectStatus(Integer collectStatus) { this.collectStatus = collectStatus; }
  public String getCollectMessage() { return collectMessage; }
  public void setCollectMessage(String collectMessage) { this.collectMessage = collectMessage; }
  public Integer getPostCount() { return postCount; }
  public void setPostCount(Integer postCount) { this.postCount = postCount; }
  public Integer getCommentCount() { return commentCount; }
  public void setCommentCount(Integer commentCount) { this.commentCount = commentCount; }
  public LocalDateTime getCollectTime() { return collectTime; }
  public void setCollectTime(LocalDateTime collectTime) { this.collectTime = collectTime; }
}
