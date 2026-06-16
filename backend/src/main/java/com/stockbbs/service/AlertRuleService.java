package com.stockbbs.service;

import com.stockbbs.model.AlertRule;
import com.stockbbs.model.AlertRuleCondition;

import java.util.List;

public interface AlertRuleService {

  List<AlertRule> listRules();

  AlertRule updateRule(AlertRule rule);

  AlertRule toggleRule(Long id, boolean enabled);

  void updateConditions(Long ruleId, List<AlertRuleCondition> conditions);
}
