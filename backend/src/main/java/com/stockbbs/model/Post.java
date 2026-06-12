package com.stockbbs.model;

import java.time.LocalDateTime;

public class Post {
  private Long id;
  private String fid;             // post_id / articleno
  private String stockCode;
  private String stockName;
  private String gubaName;
  private String title;
  private String content;
  private String author;
  private Integer readCount = 0;
  private Integer commentCount = 0;
  private Integer likeCount = 0;
  private Integer isTop = 0;
  private String postSource;
  private LocalDateTime collectTime = LocalDateTime.now();
  private LocalDateTime publishTime;
  private LocalDateTime updateTime = LocalDateTime.now();

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getFid() { return fid; }
  public void setFid(String fid) { this.fid = fid; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public String getStockName() { return stockName; }
  public void setStockName(String stockName) { this.stockName = stockName; }
  public String getGubaName() { return gubaName; }
  public void setGubaName(String gubaName) { this.gubaName = gubaName; }
  public String getTitle() { return title; }
  public void setTitle(String title) { this.title = title; }
  public String getContent() { return content; }
  public void setContent(String content) { this.content = content; }
  public String getAuthor() { return author; }
  public void setAuthor(String author) { this.author = author; }
  public Integer getReadCount() { return readCount; }
  public void setReadCount(Integer readCount) { this.readCount = readCount; }
  public Integer getCommentCount() { return commentCount; }
  public void setCommentCount(Integer commentCount) { this.commentCount = commentCount; }
  public Integer getLikeCount() { return likeCount; }
  public void setLikeCount(Integer likeCount) { this.likeCount = likeCount; }
  public Integer getIsTop() { return isTop; }
  public void setIsTop(Integer isTop) { this.isTop = isTop; }
  public String getPostSource() { return postSource; }
  public void setPostSource(String postSource) { this.postSource = postSource; }
  public LocalDateTime getCollectTime() { return collectTime; }
  public void setCollectTime(LocalDateTime collectTime) { this.collectTime = collectTime; }
  public LocalDateTime getPublishTime() { return publishTime; }
  public void setPublishTime(LocalDateTime publishTime) { this.publishTime = publishTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
