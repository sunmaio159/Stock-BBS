package com.stockbbs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class MarketQuoteRealtime {
  private Long id;
  private String stockCode;
  private String stockName;
  private BigDecimal price;
  private BigDecimal changeAmount;
  private BigDecimal changePct;
  private BigDecimal turnover;
  private Long volume;
  private BigDecimal amount;
  private LocalDateTime quoteTime;
  private String sourceType;
  private LocalDateTime createTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public String getStockName() { return stockName; }
  public void setStockName(String stockName) { this.stockName = stockName; }
  public BigDecimal getPrice() { return price; }
  public void setPrice(BigDecimal price) { this.price = price; }
  public BigDecimal getChangeAmount() { return changeAmount; }
  public void setChangeAmount(BigDecimal changeAmount) { this.changeAmount = changeAmount; }
  public BigDecimal getChangePct() { return changePct; }
  public void setChangePct(BigDecimal changePct) { this.changePct = changePct; }
  public BigDecimal getTurnover() { return turnover; }
  public void setTurnover(BigDecimal turnover) { this.turnover = turnover; }
  public Long getVolume() { return volume; }
  public void setVolume(Long volume) { this.volume = volume; }
  public BigDecimal getAmount() { return amount; }
  public void setAmount(BigDecimal amount) { this.amount = amount; }
  public LocalDateTime getQuoteTime() { return quoteTime; }
  public void setQuoteTime(LocalDateTime quoteTime) { this.quoteTime = quoteTime; }
  public String getSourceType() { return sourceType; }
  public void setSourceType(String sourceType) { this.sourceType = sourceType; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
