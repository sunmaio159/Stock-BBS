package com.stockbbs.model;

import java.time.LocalDateTime;

public class StockConfig {
  private Long id;
  private String stockCode;
  private String stockName;
  private String gubaName;
  private Integer isMonitor = 1;
  private Integer collectInterval = 60;
  private LocalDateTime lastCollectTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public String getStockName() { return stockName; }
  public void setStockName(String stockName) { this.stockName = stockName; }
  public String getGubaName() { return gubaName; }
  public void setGubaName(String gubaName) { this.gubaName = gubaName; }
  public Integer getIsMonitor() { return isMonitor; }
  public void setIsMonitor(Integer isMonitor) { this.isMonitor = isMonitor; }
  public Integer getCollectInterval() { return collectInterval; }
  public void setCollectInterval(Integer collectInterval) { this.collectInterval = collectInterval; }
  public LocalDateTime getLastCollectTime() { return lastCollectTime; }
  public void setLastCollectTime(LocalDateTime lastCollectTime) { this.lastCollectTime = lastCollectTime; }
}
