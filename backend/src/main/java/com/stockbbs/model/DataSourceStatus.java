package com.stockbbs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class DataSourceStatus {
  private Long id;
  private String sourceType;
  private String status;
  private BigDecimal successRate;
  private LocalDateTime lastSuccessTime;
  private LocalDateTime lastErrorTime;
  private String lastErrorMessage;
  private LocalDateTime updateTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getSourceType() { return sourceType; }
  public void setSourceType(String sourceType) { this.sourceType = sourceType; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public BigDecimal getSuccessRate() { return successRate; }
  public void setSuccessRate(BigDecimal successRate) { this.successRate = successRate; }
  public LocalDateTime getLastSuccessTime() { return lastSuccessTime; }
  public void setLastSuccessTime(LocalDateTime lastSuccessTime) { this.lastSuccessTime = lastSuccessTime; }
  public LocalDateTime getLastErrorTime() { return lastErrorTime; }
  public void setLastErrorTime(LocalDateTime lastErrorTime) { this.lastErrorTime = lastErrorTime; }
  public String getLastErrorMessage() { return lastErrorMessage; }
  public void setLastErrorMessage(String lastErrorMessage) { this.lastErrorMessage = lastErrorMessage; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
