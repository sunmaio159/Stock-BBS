-- Stock-BBS platform upgrade v12
-- Adds research operation logs for backtest execution, agent task execution, and event search audit.

CREATE TABLE IF NOT EXISTS `backtest_run_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_code` varchar(80) NOT NULL COMMENT '回测任务编码',
  `strategy_code` varchar(80) DEFAULT NULL COMMENT '策略编码',
  `status` varchar(20) NOT NULL COMMENT '运行状态：RUNNING/FINISHED/FAILED',
  `total_return` decimal(12,6) DEFAULT NULL COMMENT '总收益率',
  `max_drawdown` decimal(12,6) DEFAULT NULL COMMENT '最大回撤',
  `win_rate` decimal(12,6) DEFAULT NULL COMMENT '胜率',
  `message` varchar(1000) DEFAULT NULL COMMENT '运行信息',
  `run_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '运行时间',
  PRIMARY KEY (`id`),
  KEY `idx_backtest_run_task` (`task_code`, `run_time`),
  KEY `idx_backtest_run_strategy` (`strategy_code`, `run_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测任务运行日志表';

CREATE TABLE IF NOT EXISTS `agent_task_run_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_code` varchar(80) NOT NULL COMMENT 'Agent任务编码',
  `status` varchar(20) NOT NULL COMMENT '运行状态：RUNNING/FINISHED/FAILED',
  `report_code` varchar(80) DEFAULT NULL COMMENT '生成报告编码',
  `message` varchar(1000) DEFAULT NULL COMMENT '运行信息',
  `run_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '运行时间',
  PRIMARY KEY (`id`),
  KEY `idx_agent_task_run` (`task_code`, `run_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent任务运行日志表';

CREATE TABLE IF NOT EXISTS `event_search_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `keyword` varchar(120) DEFAULT NULL COMMENT '搜索关键词',
  `result_count` int DEFAULT 0 COMMENT '结果数量',
  `message` varchar(500) DEFAULT NULL COMMENT '搜索说明',
  `search_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '搜索时间',
  PRIMARY KEY (`id`),
  KEY `idx_event_search_time` (`search_time`),
  KEY `idx_event_search_keyword` (`keyword`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事件/新闻搜索日志表';
