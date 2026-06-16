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

  /**
   * 获取显示名称：优先使用配置的 stockName，否则返回股票代码
   */
  public String getDisplayName() {
    return (stockName != null && !stockName.isBlank()) ? stockName : stockCode;
  }

  /**
   * 获取股吧显示名称：优先使用配置的 gubaName，否则返回 "{显示名称}吧"
   */
  public String getDisplayGubaName() {
    if (gubaName != null && !gubaName.isBlank()) return gubaName;
    return getDisplayName() + "吧";
  }
}
