-- Stock-BBS platform upgrade v4
-- Adds P1 data quality rules and check results.

CREATE TABLE IF NOT EXISTS `data_quality_rule` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `rule_code` varchar(80) NOT NULL COMMENT '规则编码',
  `rule_name` varchar(120) NOT NULL COMMENT '规则名称',
  `rule_type` varchar(40) NOT NULL COMMENT '规则类型：MARKET/COLLECT/FACTOR',
  `severity` varchar(20) DEFAULT 'WARN' COMMENT '严重级别：INFO/WARN/CRITICAL',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `description` varchar(500) DEFAULT NULL COMMENT '规则说明',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_data_quality_rule_code` (`rule_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据质量规则表';

CREATE TABLE IF NOT EXISTS `data_quality_check_result` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `rule_code` varchar(80) NOT NULL COMMENT '规则编码',
  `rule_name` varchar(120) NOT NULL COMMENT '规则名称',
  `rule_type` varchar(40) NOT NULL COMMENT '规则类型',
  `severity` varchar(20) DEFAULT 'WARN' COMMENT '严重级别',
  `target_type` varchar(40) NOT NULL COMMENT '检查对象类型：STOCK/TASK/SOURCE',
  `target_code` varchar(80) DEFAULT NULL COMMENT '检查对象编码',
  `status` varchar(20) NOT NULL COMMENT '结果：PASS/WARN/FAIL',
  `message` varchar(1000) DEFAULT NULL COMMENT '检查说明',
  `check_time` datetime NOT NULL COMMENT '检查时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_dq_result_time_status` (`check_time`, `status`),
  KEY `idx_dq_result_target` (`target_type`, `target_code`, `check_time`),
  KEY `idx_dq_result_rule` (`rule_code`, `check_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据质量检查结果表';

INSERT INTO `data_quality_rule` (`rule_code`, `rule_name`, `rule_type`, `severity`, `enabled`, `description`)
VALUES
  ('MARKET_QUOTE_MISSING', '实时行情缺失', 'MARKET', 'WARN', 1, '监控股票缺少实时行情快照'),
  ('MARKET_KLINE_INSUFFICIENT', '日K数据不足', 'MARKET', 'WARN', 1, '监控股票日K数量不足，影响指标计算'),
  ('FACTOR_DAILY_MISSING', '日频因子缺失', 'FACTOR', 'WARN', 1, '有日K但缺少最新因子结果'),
  ('COLLECT_TASK_FAILED', '采集任务失败', 'COLLECT', 'CRITICAL', 1, '最近一次任务运行失败'),
  ('COLLECT_TASK_EMPTY', '采集结果为空', 'COLLECT', 'WARN', 1, '最近一次任务运行结果为空')
ON DUPLICATE KEY UPDATE
  `rule_name` = VALUES(`rule_name`),
  `rule_type` = VALUES(`rule_type`),
  `severity` = VALUES(`severity`),
  `enabled` = VALUES(`enabled`),
  `description` = VALUES(`description`);

INSERT INTO `collect_task` (`task_name`, `source_type`, `task_type`, `enabled`, `cron_expr`, `remark`)
VALUES ('数据质量检查', 'LOCAL', 'DATA_QUALITY', 1, NULL, '检查行情、因子和采集任务质量异常')
ON DUPLICATE KEY UPDATE `source_type` = VALUES(`source_type`), `task_type` = VALUES(`task_type`), `enabled` = VALUES(`enabled`), `remark` = VALUES(`remark`);
