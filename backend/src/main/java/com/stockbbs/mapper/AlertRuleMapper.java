package com.stockbbs.mapper;

import com.stockbbs.model.AlertRule;
import com.stockbbs.model.AlertRuleCondition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AlertRuleMapper {

  List<AlertRule> findAll();

  List<AlertRule> findEnabled();

  List<AlertRuleCondition> findConditionsByRuleIds(@Param("ruleIds") List<Long> ruleIds);

  AlertRule findById(@Param("id") Long id);

  int updateRule(AlertRule rule);

  int updateCondition(AlertRuleCondition condition);

  int insertCondition(AlertRuleCondition condition);

  int toggle(@Param("id") Long id, @Param("enabled") Integer enabled);
}
