package com.stockbbs.model;

import java.time.LocalDateTime;

public class AlertRuleCondition {
  private Long id;
  private Long ruleId;
  private String metricCode;
  private String operator;
  private Double thresholdValue;
  private String unit;
  private LocalDateTime createTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public Long getRuleId() { return ruleId; }
  public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
  public String getMetricCode() { return metricCode; }
  public void setMetricCode(String metricCode) { this.metricCode = metricCode; }
  public String getOperator() { return operator; }
  public void setOperator(String operator) { this.operator = operator; }
  public Double getThresholdValue() { return thresholdValue; }
  public void setThresholdValue(Double thresholdValue) { this.thresholdValue = thresholdValue; }
  public String getUnit() { return unit; }
  public void setUnit(String unit) { this.unit = unit; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
