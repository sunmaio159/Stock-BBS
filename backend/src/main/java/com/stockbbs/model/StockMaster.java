package com.stockbbs.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class StockMaster {
  private Long id;
  private String stockCode;
  private String stockName;
  private String market;
  private String exchange;
  private String industry;
  private String status;
  private LocalDate listedDate;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public String getStockName() { return stockName; }
  public void setStockName(String stockName) { this.stockName = stockName; }
  public String getMarket() { return market; }
  public void setMarket(String market) { this.market = market; }
  public String getExchange() { return exchange; }
  public void setExchange(String exchange) { this.exchange = exchange; }
  public String getIndustry() { return industry; }
  public void setIndustry(String industry) { this.industry = industry; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public LocalDate getListedDate() { return listedDate; }
  public void setListedDate(LocalDate listedDate) { this.listedDate = listedDate; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
