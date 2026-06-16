package com.stockbbs.model;

import java.time.LocalDateTime;

public class DataQualityCheckResult {
  private Long id;
  private String ruleCode;
  private String ruleName;
  private String ruleType;
  private String severity;
  private String targetType;
  private String targetCode;
  private String status;
  private String message;
  private LocalDateTime checkTime;
  private LocalDateTime createTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getRuleCode() { return ruleCode; }
  public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
  public String getRuleName() { return ruleName; }
  public void setRuleName(String ruleName) { this.ruleName = ruleName; }
  public String getRuleType() { return ruleType; }
  public void setRuleType(String ruleType) { this.ruleType = ruleType; }
  public String getSeverity() { return severity; }
  public void setSeverity(String severity) { this.severity = severity; }
  public String getTargetType() { return targetType; }
  public void setTargetType(String targetType) { this.targetType = targetType; }
  public String getTargetCode() { return targetCode; }
  public void setTargetCode(String targetCode) { this.targetCode = targetCode; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public String getMessage() { return message; }
  public void setMessage(String message) { this.message = message; }
  public LocalDateTime getCheckTime() { return checkTime; }
  public void setCheckTime(LocalDateTime checkTime) { this.checkTime = checkTime; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
