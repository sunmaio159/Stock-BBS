-- Stock-BBS platform upgrade v14
-- Adds audit tables for data quality runs, alert rule operations, and search index rebuilds.

CREATE TABLE IF NOT EXISTS `data_quality_run_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `run_id` bigint DEFAULT NULL COMMENT '采集运行ID',
  `status` varchar(20) NOT NULL COMMENT '运行状态：SUCCESS/EMPTY/FAILED',
  `checked_count` int DEFAULT 0 COMMENT '检查项数量',
  `pass_count` int DEFAULT 0 COMMENT '通过数量',
  `warn_count` int DEFAULT 0 COMMENT '警告数量',
  `fail_count` int DEFAULT 0 COMMENT '失败数量',
  `message` varchar(1000) DEFAULT NULL COMMENT '运行说明',
  `audit_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '审计时间',
  PRIMARY KEY (`id`),
  KEY `idx_dq_run_audit_time` (`audit_time`),
  KEY `idx_dq_run_audit_status` (`status`, `audit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据质量运行审计表';

CREATE TABLE IF NOT EXISTS `alert_rule_operation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `rule_id` bigint DEFAULT NULL COMMENT '规则ID',
  `operation_type` varchar(40) NOT NULL COMMENT '操作类型：UPDATE/TOGGLE',
  `enabled` tinyint DEFAULT NULL COMMENT '启用状态',
  `status` varchar(20) NOT NULL COMMENT '操作状态：SUCCESS/FAILED',
  `message` varchar(1000) DEFAULT NULL COMMENT '操作说明',
  `operation_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_alert_rule_op_rule_time` (`rule_id`, `operation_time`),
  KEY `idx_alert_rule_op_type_time` (`operation_type`, `operation_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='告警规则操作日志表';

CREATE TABLE IF NOT EXISTS `search_rebuild_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `doc_code` varchar(120) DEFAULT NULL COMMENT '重建文档编码',
  `inserted_count` int DEFAULT 0 COMMENT '写入数量',
  `status` varchar(20) NOT NULL COMMENT '重建状态：SUCCESS/FAILED',
  `message` varchar(1000) DEFAULT NULL COMMENT '重建说明',
  `rebuild_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '重建时间',
  PRIMARY KEY (`id`),
  KEY `idx_search_rebuild_time` (`rebuild_time`),
  KEY `idx_search_rebuild_status` (`status`, `rebuild_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='搜索索引重建日志表';
