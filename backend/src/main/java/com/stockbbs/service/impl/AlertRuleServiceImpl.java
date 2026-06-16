package com.stockbbs.service.impl;

import com.stockbbs.mapper.AlertRuleMapper;
import com.stockbbs.model.AlertRule;
import com.stockbbs.model.AlertRuleCondition;
import com.stockbbs.service.AlertRuleService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AlertRuleServiceImpl implements AlertRuleService {
  private final AlertRuleMapper alertRuleMapper;
  private final JdbcTemplate jdbcTemplate;

  public AlertRuleServiceImpl(AlertRuleMapper alertRuleMapper, JdbcTemplate jdbcTemplate) {
    this.alertRuleMapper = alertRuleMapper;
    this.jdbcTemplate = jdbcTemplate;
  }

  @Override
  public List<AlertRule> listRules() {
    List<AlertRule> rules = alertRuleMapper.findAll();
    attachConditions(rules);
    return rules;
  }

  @Override
  @Transactional
  public AlertRule updateRule(AlertRule rule) {
    AlertRule existing = alertRuleMapper.findById(rule.getId());
    if (existing == null) {
      throw new IllegalArgumentException("alert rule not found: " + rule.getId());
    }
    existing.setRuleName(rule.getRuleName() != null ? rule.getRuleName() : existing.getRuleName());
    existing.setSeverity(rule.getSeverity() != null ? rule.getSeverity() : existing.getSeverity());
    existing.setEnabled(rule.getEnabled() != null ? rule.getEnabled() : existing.getEnabled());
    existing.setDescription(rule.getDescription() != null ? rule.getDescription() : existing.getDescription());
    alertRuleMapper.updateRule(existing);
    if (rule.getConditions() != null) {
      for (AlertRuleCondition condition : rule.getConditions()) {
        if (condition.getId() != null) {
          alertRuleMapper.updateCondition(condition);
        }
      }
    }
    logOperation(rule.getId(), "UPDATE", existing.getEnabled(), "SUCCESS", "告警规则更新完成");
    return listRules().stream().filter(item -> item.getId().equals(rule.getId())).findFirst().orElse(existing);
  }

  @Override
  public AlertRule toggleRule(Long id, boolean enabled) {
    alertRuleMapper.toggle(id, enabled ? 1 : 0);
    logOperation(id, "TOGGLE", enabled ? 1 : 0, "SUCCESS", "告警规则启停完成");
    return listRules().stream().filter(item -> item.getId().equals(id)).findFirst().orElse(null);
  }

  @Override
  @Transactional
  public void updateConditions(Long ruleId, List<AlertRuleCondition> conditions) {
    if (conditions == null) return;
    // Delete existing conditions for this rule
    jdbcTemplate.update("DELETE FROM alert_rule_condition WHERE rule_id = ?", ruleId);
    // Insert new conditions
    for (AlertRuleCondition condition : conditions) {
      condition.setRuleId(ruleId);
      alertRuleMapper.insertCondition(condition);
    }
  }

  private void logOperation(Long ruleId, String operationType, Integer enabled, String status, String message) {
    try {
      jdbcTemplate.update("INSERT INTO alert_rule_operation_log (rule_id, operation_type, enabled, status, message) VALUES (?, ?, ?, ?, ?)",
          ruleId, operationType, enabled, status, message);
    } catch (Exception ignored) {
    }
  }

  private void attachConditions(List<AlertRule> rules) {
    if (rules.isEmpty()) return;
    List<AlertRuleCondition> conditions = alertRuleMapper.findConditionsByRuleIds(rules.stream().map(AlertRule::getId).toList());
    Map<Long, List<AlertRuleCondition>> grouped = conditions.stream().collect(Collectors.groupingBy(AlertRuleCondition::getRuleId));
    for (AlertRule rule : rules) {
      rule.setConditions(grouped.getOrDefault(rule.getId(), List.of()));
    }
  }
}
