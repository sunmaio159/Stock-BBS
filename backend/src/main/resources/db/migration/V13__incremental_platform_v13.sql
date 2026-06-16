-- Stock-BBS platform upgrade v13
-- Adds audit tables for factor evaluation, strategy save operations, and knowledge query usage.

CREATE TABLE IF NOT EXISTS `factor_evaluation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `factor_code` varchar(80) NOT NULL COMMENT '因子编码',
  `ic_value` decimal(12,6) DEFAULT NULL COMMENT 'IC值',
  `rank_ic_value` decimal(12,6) DEFAULT NULL COMMENT 'Rank IC值',
  `sample_count` int DEFAULT NULL COMMENT '样本数量',
  `status` varchar(20) NOT NULL COMMENT '评估状态：SUCCESS/FAILED',
  `message` varchar(1000) DEFAULT NULL COMMENT '评估信息',
  `evaluate_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '评估时间',
  PRIMARY KEY (`id`),
  KEY `idx_factor_eval_code_time` (`factor_code`, `evaluate_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='因子评估运行日志表';

CREATE TABLE IF NOT EXISTS `strategy_save_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `strategy_code` varchar(80) NOT NULL COMMENT '策略编码',
  `strategy_name` varchar(120) DEFAULT NULL COMMENT '策略名称',
  `version_no` int DEFAULT NULL COMMENT '版本号',
  `status` varchar(20) NOT NULL COMMENT '保存状态：ACTIVE/DRAFT/FAILED',
  `message` varchar(1000) DEFAULT NULL COMMENT '保存信息',
  `save_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '保存时间',
  PRIMARY KEY (`id`),
  KEY `idx_strategy_save_code_time` (`strategy_code`, `save_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='策略保存审计日志表';

CREATE TABLE IF NOT EXISTS `knowledge_query_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `keyword` varchar(120) DEFAULT NULL COMMENT '查询关键词',
  `result_count` int DEFAULT 0 COMMENT '命中数量',
  `message` varchar(500) DEFAULT NULL COMMENT '查询说明',
  `query_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '查询时间',
  PRIMARY KEY (`id`),
  KEY `idx_knowledge_query_time` (`query_time`),
  KEY `idx_knowledge_query_keyword` (`keyword`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库查询日志表';
