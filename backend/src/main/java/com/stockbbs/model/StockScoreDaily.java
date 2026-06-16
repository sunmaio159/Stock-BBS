package com.stockbbs.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class StockScoreDaily {
  private Long id;
  private String stockCode;
  private LocalDate tradeDate;
  private BigDecimal trendScore;
  private BigDecimal heatScore;
  private BigDecimal riskScore;
  private BigDecimal totalScore;
  private String scoreReason;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public LocalDate getTradeDate() { return tradeDate; }
  public void setTradeDate(LocalDate tradeDate) { this.tradeDate = tradeDate; }
  public BigDecimal getTrendScore() { return trendScore; }
  public void setTrendScore(BigDecimal trendScore) { this.trendScore = trendScore; }
  public BigDecimal getHeatScore() { return heatScore; }
  public void setHeatScore(BigDecimal heatScore) { this.heatScore = heatScore; }
  public BigDecimal getRiskScore() { return riskScore; }
  public void setRiskScore(BigDecimal riskScore) { this.riskScore = riskScore; }
  public BigDecimal getTotalScore() { return totalScore; }
  public void setTotalScore(BigDecimal totalScore) { this.totalScore = totalScore; }
  public String getScoreReason() { return scoreReason; }
  public void setScoreReason(String scoreReason) { this.scoreReason = scoreReason; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
