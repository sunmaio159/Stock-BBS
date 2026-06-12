package com.stockbbs.model;

import java.time.LocalDateTime;

public class Sentiment {
  public enum Label { POSITIVE, NEUTRAL, NEGATIVE }
  public enum Source { TITLE, CONTENT }

  private Long id;
  private String stockCode;
  private Long postId;       // replaces @ManyToOne Post post — use post_id FK directly
  private Source source = Source.CONTENT;
  private Label label;
  private Double score;
  private LocalDateTime updateTime = LocalDateTime.now();

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public Long getPostId() { return postId; }
  public void setPostId(Long postId) { this.postId = postId; }
  public Source getSource() { return source; }
  public void setSource(Source source) { this.source = source; }
  public Label getLabel() { return label; }
  public void setLabel(Label label) { this.label = label; }
  public Double getScore() { return score; }
  public void setScore(Double score) { this.score = score; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
