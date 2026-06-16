-- Stock-BBS platform upgrade v5
-- Adds configurable alert rules and rule conditions.

CREATE TABLE IF NOT EXISTS `alert_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `rule_code` varchar(80) NOT NULL COMMENT '规则编码',
  `rule_name` varchar(120) NOT NULL COMMENT '规则名称',
  `alert_type` varchar(60) NOT NULL COMMENT '告警类型',
  `severity` varchar(20) DEFAULT 'WARN' COMMENT '严重级别：INFO/WARN/CRITICAL',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `description` varchar(500) DEFAULT NULL COMMENT '规则说明',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alert_rule_code` (`rule_code`),
  KEY `idx_alert_rule_enabled` (`enabled`, `alert_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='告警规则表';

CREATE TABLE IF NOT EXISTS `alert_rule_condition` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `rule_id` bigint NOT NULL COMMENT '规则 ID',
  `metric_code` varchar(80) NOT NULL COMMENT '指标编码',
  `operator` varchar(20) NOT NULL DEFAULT '>=' COMMENT '比较操作符：>=/>/<=/</=',
  `threshold_value` double NOT NULL COMMENT '阈值',
  `unit` varchar(20) DEFAULT NULL COMMENT '单位',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alert_rule_condition` (`rule_id`, `metric_code`),
  KEY `idx_alert_rule_condition_metric` (`metric_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='告警规则条件表';

INSERT INTO `alert_rule` (`rule_code`, `rule_name`, `alert_type`, `severity`, `enabled`, `description`)
VALUES
  ('NEGATIVE_SENTIMENT_SPIKE', '负面情绪占比偏高', 'NEGATIVE_SENTIMENT_SPIKE', 'WARN', 1, '近24小时负面情绪占比达到阈值时触发'),
  ('HOT_POST_SPIKE', '帖子量异常放大', 'HOT_POST_SPIKE', 'WARN', 1, '近24小时帖子数达到7日均值倍数时触发'),
  ('COMMENT_SPIKE', '评论热度异常放大', 'COMMENT_SPIKE', 'WARN', 1, '近24小时评论数达到7日均值倍数时触发'),
  ('COLLECT_FAILURE', '采集任务持续失败', 'COLLECT_FAILURE', 'CRITICAL', 1, '近24小时采集任务全部失败时触发')
ON DUPLICATE KEY UPDATE
  `rule_name` = VALUES(`rule_name`),
  `alert_type` = VALUES(`alert_type`),
  `severity` = VALUES(`severity`),
  `description` = VALUES(`description`);

INSERT INTO `alert_rule_condition` (`rule_id`, `metric_code`, `operator`, `threshold_value`, `unit`)
SELECT r.id, 'negative_ratio', '>=', 0.4, 'ratio'
FROM alert_rule r WHERE r.rule_code = 'NEGATIVE_SENTIMENT_SPIKE'
ON DUPLICATE KEY UPDATE `operator` = VALUES(`operator`), `threshold_value` = VALUES(`threshold_value`), `unit` = VALUES(`unit`);

INSERT INTO `alert_rule_condition` (`rule_id`, `metric_code`, `operator`, `threshold_value`, `unit`)
SELECT r.id, 'post_spike_ratio', '>=', 2.0, 'ratio'
FROM alert_rule r WHERE r.rule_code = 'HOT_POST_SPIKE'
ON DUPLICATE KEY UPDATE `operator` = VALUES(`operator`), `threshold_value` = VALUES(`threshold_value`), `unit` = VALUES(`unit`);

INSERT INTO `alert_rule_condition` (`rule_id`, `metric_code`, `operator`, `threshold_value`, `unit`)
SELECT r.id, 'comment_spike_ratio', '>=', 2.0, 'ratio'
FROM alert_rule r WHERE r.rule_code = 'COMMENT_SPIKE'
ON DUPLICATE KEY UPDATE `operator` = VALUES(`operator`), `threshold_value` = VALUES(`threshold_value`), `unit` = VALUES(`unit`);

INSERT INTO `alert_rule_condition` (`rule_id`, `metric_code`, `operator`, `threshold_value`, `unit`)
SELECT r.id, 'failed_runs', '>=', 1.0, 'count'
FROM alert_rule r WHERE r.rule_code = 'COLLECT_FAILURE'
ON DUPLICATE KEY UPDATE `operator` = VALUES(`operator`), `threshold_value` = VALUES(`threshold_value`), `unit` = VALUES(`unit`);
