package com.stockbbs.model;

import java.time.LocalDateTime;

public class AlertEvent {
  private Long id;
  private String stockCode;
  private String stockName;
  private String alertType;
  private Long ruleId;
  private String ruleCode;
  private String severity;
  private String title;
  private String message;
  private String metricCode;
  private Double metricValue;
  private Double thresholdValue;
  private String metricUnit;
  private String status;
  private Integer triggerCount;
  private LocalDateTime firstTriggerTime;
  private LocalDateTime lastTriggerTime;
  private LocalDateTime closeTime;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStockCode() { return stockCode; }
  public void setStockCode(String stockCode) { this.stockCode = stockCode; }
  public String getStockName() { return stockName; }
  public void setStockName(String stockName) { this.stockName = stockName; }
  public String getAlertType() { return alertType; }
  public void setAlertType(String alertType) { this.alertType = alertType; }
  public Long getRuleId() { return ruleId; }
  public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
  public String getRuleCode() { return ruleCode; }
  public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
  public String getSeverity() { return severity; }
  public void setSeverity(String severity) { this.severity = severity; }
  public String getTitle() { return title; }
  public void setTitle(String title) { this.title = title; }
  public String getMessage() { return message; }
  public void setMessage(String message) { this.message = message; }
  public String getMetricCode() { return metricCode; }
  public void setMetricCode(String metricCode) { this.metricCode = metricCode; }
  public Double getMetricValue() { return metricValue; }
  public void setMetricValue(Double metricValue) { this.metricValue = metricValue; }
  public Double getThresholdValue() { return thresholdValue; }
  public void setThresholdValue(Double thresholdValue) { this.thresholdValue = thresholdValue; }
  public String getMetricUnit() { return metricUnit; }
  public void setMetricUnit(String metricUnit) { this.metricUnit = metricUnit; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public Integer getTriggerCount() { return triggerCount; }
  public void setTriggerCount(Integer triggerCount) { this.triggerCount = triggerCount; }
  public LocalDateTime getFirstTriggerTime() { return firstTriggerTime; }
  public void setFirstTriggerTime(LocalDateTime firstTriggerTime) { this.firstTriggerTime = firstTriggerTime; }
  public LocalDateTime getLastTriggerTime() { return lastTriggerTime; }
  public void setLastTriggerTime(LocalDateTime lastTriggerTime) { this.lastTriggerTime = lastTriggerTime; }
  public LocalDateTime getCloseTime() { return closeTime; }
  public void setCloseTime(LocalDateTime closeTime) { this.closeTime = closeTime; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
