package com.stockbbs.model;

import java.time.LocalDateTime;

public class AlertNotifyLog {
  private Long id;
  private Long alertId;
  private String ruleCode;
  private String notifyChannel;
  private String notifyStatus;
  private String notifyTarget;
  private String message;
  private String errorMessage;
  private LocalDateTime notifyTime;
  private LocalDateTime createTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public Long getAlertId() { return alertId; }
  public void setAlertId(Long alertId) { this.alertId = alertId; }
  public String getRuleCode() { return ruleCode; }
  public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }
  public String getNotifyChannel() { return notifyChannel; }
  public void setNotifyChannel(String notifyChannel) { this.notifyChannel = notifyChannel; }
  public String getNotifyStatus() { return notifyStatus; }
  public void setNotifyStatus(String notifyStatus) { this.notifyStatus = notifyStatus; }
  public String getNotifyTarget() { return notifyTarget; }
  public void setNotifyTarget(String notifyTarget) { this.notifyTarget = notifyTarget; }
  public String getMessage() { return message; }
  public void setMessage(String message) { this.message = message; }
  public String getErrorMessage() { return errorMessage; }
  public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
  public LocalDateTime getNotifyTime() { return notifyTime; }
  public void setNotifyTime(LocalDateTime notifyTime) { this.notifyTime = notifyTime; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
