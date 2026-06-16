package com.stockbbs.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class FactorDaily {
  private Long id;
  private String stockCode;
  private LocalDate tradeDate;
  private BigDecimal closePrice;
  private BigDecimal changePct;
  private BigDecimal ma5;
  private BigDecimal ma10;
  private BigDecimal ma20;
  private BigDecimal volumeRatio;
  private BigDecimal turnover;
  private BigDecimal amount;
  private BigDecimal volatility20;
  private BigDecimal trendScore;
  private BigDecimal heatScore;
  private BigDecimal riskScore;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public LocalDate getTradeDate() { return tradeDate; }
  public void setTradeDate(LocalDate tradeDate) { this.tradeDate = tradeDate; }
  public BigDecimal getClosePrice() { return closePrice; }
  public void setClosePrice(BigDecimal closePrice) { this.closePrice = closePrice; }
  public BigDecimal getChangePct() { return changePct; }
  public void setChangePct(BigDecimal changePct) { this.changePct = changePct; }
  public BigDecimal getMa5() { return ma5; }
  public void setMa5(BigDecimal ma5) { this.ma5 = ma5; }
  public BigDecimal getMa10() { return ma10; }
  public void setMa10(BigDecimal ma10) { this.ma10 = ma10; }
  public BigDecimal getMa20() { return ma20; }
  public void setMa20(BigDecimal ma20) { this.ma20 = ma20; }
  public BigDecimal getVolumeRatio() { return volumeRatio; }
  public void setVolumeRatio(BigDecimal volumeRatio) { this.volumeRatio = volumeRatio; }
  public BigDecimal getTurnover() { return turnover; }
  public void setTurnover(BigDecimal turnover) { this.turnover = turnover; }
  public BigDecimal getAmount() { return amount; }
  public void setAmount(BigDecimal amount) { this.amount = amount; }
  public BigDecimal getVolatility20() { return volatility20; }
  public void setVolatility20(BigDecimal volatility20) { this.volatility20 = volatility20; }
  public BigDecimal getTrendScore() { return trendScore; }
  public void setTrendScore(BigDecimal trendScore) { this.trendScore = trendScore; }
  public BigDecimal getHeatScore() { return heatScore; }
  public void setHeatScore(BigDecimal heatScore) { this.heatScore = heatScore; }
  public BigDecimal getRiskScore() { return riskScore; }
  public void setRiskScore(BigDecimal riskScore) { this.riskScore = riskScore; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
