package com.stockbbs.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class ScreenResult {
  private Long id;
  private Long strategyId;
  private String strategyCode;
  private String stockCode;
  private String stockName;
  private LocalDate tradeDate;
  private BigDecimal matchScore;
  private String matchedConditions;
  private LocalDateTime runTime;
  private LocalDateTime createTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public Long getStrategyId() { return strategyId; }
  public void setStrategyId(Long strategyId) { this.strategyId = strategyId; }
  public String getStrategyCode() { return strategyCode; }
  public void setStrategyCode(String strategyCode) { this.strategyCode = strategyCode; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public String getStockName() { return stockName; }
  public void setStockName(String stockName) { this.stockName = stockName; }
  public LocalDate getTradeDate() { return tradeDate; }
  public void setTradeDate(LocalDate tradeDate) { this.tradeDate = tradeDate; }
  public BigDecimal getMatchScore() { return matchScore; }
  public void setMatchScore(BigDecimal matchScore) { this.matchScore = matchScore; }
  public String getMatchedConditions() { return matchedConditions; }
  public void setMatchedConditions(String matchedConditions) { this.matchedConditions = matchedConditions; }
  public LocalDateTime getRunTime() { return runTime; }
  public void setRunTime(LocalDateTime runTime) { this.runTime = runTime; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
