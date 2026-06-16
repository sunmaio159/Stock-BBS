package com.stockbbs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class OpportunitySignal {
  private Long id;
  private String signalCode;
  private String stockCode;
  private String stockName;
  private String signalType;
  private String signalLevel;
  private BigDecimal score;
  private String reason;
  private LocalDateTime signalTime;
  private LocalDateTime createTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getSignalCode() { return signalCode; }
  public void setSignalCode(String signalCode) { this.signalCode = signalCode; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public String getStockName() { return stockName; }
  public void setStockName(String stockName) { this.stockName = stockName; }
  public String getSignalType() { return signalType; }
  public void setSignalType(String signalType) { this.signalType = signalType; }
  public String getSignalLevel() { return signalLevel; }
  public void setSignalLevel(String signalLevel) { this.signalLevel = signalLevel; }
  public BigDecimal getScore() { return score; }
  public void setScore(BigDecimal score) { this.score = score; }
  public String getReason() { return reason; }
  public void setReason(String reason) { this.reason = reason; }
  public LocalDateTime getSignalTime() { return signalTime; }
  public void setSignalTime(LocalDateTime signalTime) { this.signalTime = signalTime; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
