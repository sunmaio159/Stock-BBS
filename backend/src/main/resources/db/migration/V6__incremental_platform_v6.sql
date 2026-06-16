-- Stock-BBS platform upgrade v6
-- Adds alert traceability fields and notification log.

-- IF NOT EXISTS is omitted for MySQL compatibility.
-- The schema_migration_log ensures this script runs only once.
ALTER TABLE `alert_event`
  ADD COLUMN `rule_id` bigint DEFAULT NULL COMMENT '触发规则 ID' AFTER `alert_type`,
  ADD COLUMN `rule_code` varchar(80) DEFAULT NULL COMMENT '触发规则编码' AFTER `rule_id`,
  ADD COLUMN `metric_code` varchar(80) DEFAULT NULL COMMENT '触发指标编码' AFTER `message`,
  ADD COLUMN `metric_unit` varchar(20) DEFAULT NULL COMMENT '触发指标单位' AFTER `threshold_value`;

CREATE INDEX `idx_alert_event_rule_time` ON `alert_event` (`rule_code`, `last_trigger_time`);

CREATE TABLE IF NOT EXISTS `alert_notify_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `alert_id` bigint NOT NULL COMMENT '告警事件 ID',
  `rule_code` varchar(80) DEFAULT NULL COMMENT '规则编码',
  `notify_channel` varchar(40) NOT NULL DEFAULT 'LOCAL' COMMENT '通知渠道：LOCAL/WEBHOOK/EMAIL',
  `notify_status` varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '通知状态：PENDING/SUCCESS/FAILED/SKIPPED',
  `notify_target` varchar(200) DEFAULT NULL COMMENT '通知目标',
  `message` varchar(1000) DEFAULT NULL COMMENT '通知内容',
  `error_message` varchar(1000) DEFAULT NULL COMMENT '错误信息',
  `notify_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '通知时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_alert_notify_alert` (`alert_id`, `notify_time`),
  KEY `idx_alert_notify_rule_status` (`rule_code`, `notify_status`, `notify_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='告警通知记录表';
