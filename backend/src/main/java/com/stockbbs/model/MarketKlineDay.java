package com.stockbbs.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class MarketKlineDay {
  private Long id;
  private String stockCode;
  private LocalDate tradeDate;
  private BigDecimal open;
  private BigDecimal high;
  private BigDecimal low;
  private BigDecimal close;
  private Long volume;
  private BigDecimal amount;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public LocalDate getTradeDate() { return tradeDate; }
  public void setTradeDate(LocalDate tradeDate) { this.tradeDate = tradeDate; }
  public BigDecimal getOpen() { return open; }
  public void setOpen(BigDecimal open) { this.open = open; }
  public BigDecimal getHigh() { return high; }
  public void setHigh(BigDecimal high) { this.high = high; }
  public BigDecimal getLow() { return low; }
  public void setLow(BigDecimal low) { this.low = low; }
  public BigDecimal getClose() { return close; }
  public void setClose(BigDecimal close) { this.close = close; }
  public Long getVolume() { return volume; }
  public void setVolume(Long volume) { this.volume = volume; }
  public BigDecimal getAmount() { return amount; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
  public void setAmount(BigDecimal amount) { this.amount = amount; }
}
