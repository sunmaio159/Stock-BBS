package com.stockbbs.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ScreenStrategy {
  private Long id;
  private String strategyCode;
  private String strategyName;
  private String description;
  private Integer enabled;
  private LocalDateTime createTime;
  private LocalDateTime updateTime;
  private List<ScreenCondition> conditions = new ArrayList<>();

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }
  public String getStrategyCode() { return strategyCode; }
  public void setStrategyCode(String strategyCode) { this.strategyCode = strategyCode; }
  public String getStrategyName() { return strategyName; }
  public void setStrategyName(String strategyName) { this.strategyName = strategyName; }
  public String getDescription() { return description; }
  public void setDescription(String description) { this.description = description; }
  public Integer getEnabled() { return enabled; }
  public void setEnabled(Integer enabled) { this.enabled = enabled; }
  public LocalDateTime getCreateTime() { return createTime; }
  public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
  public LocalDateTime getUpdateTime() { return updateTime; }
  public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
  public List<ScreenCondition> getConditions() { return conditions; }
  public void setConditions(List<ScreenCondition> conditions) { this.conditions = conditions; }
}
