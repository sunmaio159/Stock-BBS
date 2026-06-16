package com.stockbbs.model;

import java.time.LocalDateTime;

public class CollectTaskRun {
  private Long id;
  private Long taskId;
  private String status;
  private String targetCode;
  private LocalDateTime startTime;
  private LocalDateTime endTime;
  private Long durationMs;
  private Integer successCount;
  private String errorMessage;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public Long getTaskId() { return taskId; }
  public void setTaskId(Long taskId) { this.taskId = taskId; }
  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }
  public String getTargetCode() { return targetCode; }
  public void setTargetCode(String targetCode) { this.targetCode = targetCode; }
  public LocalDateTime getStartTime() { return startTime; }
  public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
  public LocalDateTime getEndTime() { return endTime; }
  public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
  public Long getDurationMs() { return durationMs; }
  public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }
  public Integer getSuccessCount() { return successCount; }
  public void setSuccessCount(Integer successCount) { this.successCount = successCount; }
  public String getErrorMessage() { return errorMessage; }
  public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
