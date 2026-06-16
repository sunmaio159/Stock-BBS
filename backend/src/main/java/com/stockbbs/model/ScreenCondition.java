package com.stockbbs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ScreenCondition {
  private Long id;
  private Long strategyId;
  private String metricCode;
  private String operator;
  private Double thresholdValue;
  private BigDecimal weight;
  private LocalDateTime createTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public Long getStrategyId() { return strategyId; }
  public void setStrategyId(Long strategyId) { this.strategyId = strategyId; }
  public String getMetricCode() { return metricCode; }
  public void setMetricCode(String metricCode) { this.metricCode = metricCode; }
  public String getOperator() { return operator; }
  public void setOperator(String operator) { this.operator = operator; }
  public Double getThresholdValue() { return thresholdValue; }
  public void setThresholdValue(Double thresholdValue) { this.thresholdValue = thresholdValue; }
  public BigDecimal getWeight() { return weight; }
  public void setWeight(BigDecimal weight) { this.weight = weight; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
