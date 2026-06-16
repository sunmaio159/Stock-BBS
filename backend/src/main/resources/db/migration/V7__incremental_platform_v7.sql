-- Stock-BBS platform upgrade v7
-- Adds screener strategies, conditions, results and opportunity signals.

CREATE TABLE IF NOT EXISTS `screen_strategy` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `strategy_code` varchar(80) NOT NULL COMMENT '策略编码',
  `strategy_name` varchar(120) NOT NULL COMMENT '策略名称',
  `description` varchar(500) DEFAULT NULL COMMENT '策略说明',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_screen_strategy_code` (`strategy_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='选股策略定义表';

CREATE TABLE IF NOT EXISTS `screen_condition` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `strategy_id` bigint NOT NULL COMMENT '策略 ID',
  `metric_code` varchar(80) NOT NULL COMMENT '指标编码',
  `operator` varchar(20) NOT NULL DEFAULT '>=' COMMENT '比较操作符',
  `threshold_value` double NOT NULL COMMENT '阈值',
  `weight` decimal(10,4) DEFAULT 1.0000 COMMENT '权重',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_screen_condition_metric` (`strategy_id`, `metric_code`),
  KEY `idx_screen_condition_strategy` (`strategy_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='选股条件表';

CREATE TABLE IF NOT EXISTS `screen_result` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `strategy_id` bigint NOT NULL COMMENT '策略 ID',
  `strategy_code` varchar(80) NOT NULL COMMENT '策略编码',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(80) DEFAULT NULL COMMENT '股票名称',
  `trade_date` date DEFAULT NULL COMMENT '交易日',
  `match_score` decimal(10,4) DEFAULT NULL COMMENT '匹配分',
  `matched_conditions` varchar(1000) DEFAULT NULL COMMENT '命中条件',
  `run_time` datetime NOT NULL COMMENT '运行时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_screen_result_strategy_time` (`strategy_id`, `run_time`),
  KEY `idx_screen_result_stock_time` (`stock_code`, `run_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='选股运行结果表';

CREATE TABLE IF NOT EXISTS `opportunity_signal` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `signal_code` varchar(80) NOT NULL COMMENT '信号编码',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(80) DEFAULT NULL COMMENT '股票名称',
  `signal_type` varchar(40) NOT NULL COMMENT '信号类型：TECHNICAL/HEAT/RISK',
  `signal_level` varchar(20) DEFAULT 'INFO' COMMENT '级别：INFO/WARN/STRONG',
  `score` decimal(10,4) DEFAULT NULL COMMENT '信号分',
  `reason` varchar(1000) DEFAULT NULL COMMENT '信号原因',
  `signal_time` datetime NOT NULL COMMENT '信号时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_opportunity_time_score` (`signal_time`, `score`),
  KEY `idx_opportunity_stock_time` (`stock_code`, `signal_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='机会信号表';

INSERT INTO `screen_strategy` (`strategy_code`, `strategy_name`, `description`, `enabled`)
VALUES
  ('HOT_TREND', '热度趋势共振', '综合评分高、趋势分强、热度分高的股票', 1),
  ('LOW_RISK_TREND', '低风险趋势', '趋势分较高且风险分较低的股票', 1)
ON DUPLICATE KEY UPDATE `strategy_name` = VALUES(`strategy_name`), `description` = VALUES(`description`), `enabled` = VALUES(`enabled`);

INSERT INTO `screen_condition` (`strategy_id`, `metric_code`, `operator`, `threshold_value`, `weight`)
SELECT s.id, 'total_score', '>=', 65, 1.0 FROM screen_strategy s WHERE s.strategy_code = 'HOT_TREND'
ON DUPLICATE KEY UPDATE `threshold_value` = VALUES(`threshold_value`);

INSERT INTO `screen_condition` (`strategy_id`, `metric_code`, `operator`, `threshold_value`, `weight`)
SELECT s.id, 'trend_score', '>=', 60, 1.0 FROM screen_strategy s WHERE s.strategy_code = 'HOT_TREND'
ON DUPLICATE KEY UPDATE `threshold_value` = VALUES(`threshold_value`);

INSERT INTO `screen_condition` (`strategy_id`, `metric_code`, `operator`, `threshold_value`, `weight`)
SELECT s.id, 'heat_score', '>=', 55, 1.0 FROM screen_strategy s WHERE s.strategy_code = 'HOT_TREND'
ON DUPLICATE KEY UPDATE `threshold_value` = VALUES(`threshold_value`);

INSERT INTO `screen_condition` (`strategy_id`, `metric_code`, `operator`, `threshold_value`, `weight`)
SELECT s.id, 'trend_score', '>=', 65, 1.0 FROM screen_strategy s WHERE s.strategy_code = 'LOW_RISK_TREND'
ON DUPLICATE KEY UPDATE `threshold_value` = VALUES(`threshold_value`);

INSERT INTO `screen_condition` (`strategy_id`, `metric_code`, `operator`, `threshold_value`, `weight`)
SELECT s.id, 'risk_score', '<=', 45, 1.0 FROM screen_strategy s WHERE s.strategy_code = 'LOW_RISK_TREND'
ON DUPLICATE KEY UPDATE `threshold_value` = VALUES(`threshold_value`);
