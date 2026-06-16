package com.stockbbs.model;

import java.time.LocalDateTime;

public class CollectTask {
  private Long id;
  private String taskName;
  private String sourceType;
  private String taskType;
  private Integer enabled;
  private String cronExpr;
  private String remark;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getTaskName() { return taskName; }
  public void setTaskName(String taskName) { this.taskName = taskName; }
  public String getSourceType() { return sourceType; }
  public void setSourceType(String sourceType) { this.sourceType = sourceType; }
  public String getTaskType() { return taskType; }
  public void setTaskType(String taskType) { this.taskType = taskType; }
  public Integer getEnabled() { return enabled; }
  public void setEnabled(Integer enabled) { this.enabled = enabled; }
  public String getCronExpr() { return cronExpr; }
  public void setCronExpr(String cronExpr) { this.cronExpr = cronExpr; }
  public String getRemark() { return remark; }
  public void setRemark(String remark) { this.remark = remark; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
