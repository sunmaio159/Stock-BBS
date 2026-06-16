package com.stockbbs.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AlertRule {
  private Long id;
  private String ruleCode;
  private String ruleName;
  private String alertType;
  private String severity;
  private Integer enabled;
  private String description;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;
  private List<AlertRuleCondition> conditions = new ArrayList<>();

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getRuleCode() { return ruleCode; }
  public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
  public String getRuleName() { return ruleName; }
  public void setRuleName(String ruleName) { this.ruleName = ruleName; }
  public String getAlertType() { return alertType; }
  public void setAlertType(String alertType) { this.alertType = alertType; }
  public String getSeverity() { return severity; }
  public void setSeverity(String severity) { this.severity = severity; }
  public Integer getEnabled() { return enabled; }
  public void setEnabled(Integer enabled) { this.enabled = enabled; }
  public String getDescription() { return description; }
  public void setDescription(String description) { this.description = description; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
  public List<AlertRuleCondition> getConditions() { return conditions; }
  public void setConditions(List<AlertRuleCondition> conditions) { this.conditions = conditions; }
}
