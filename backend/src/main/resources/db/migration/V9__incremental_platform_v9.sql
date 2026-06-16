-- Stock-BBS platform upgrade v9
-- Adds plan-2 foundation modules: data sources, metadata, trade calendar, backfill/recalc/backup, and Agent templates.

CREATE TABLE IF NOT EXISTS `data_source_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `source_code` varchar(80) NOT NULL COMMENT '数据源编码',
  `source_name` varchar(120) NOT NULL COMMENT '数据源名称',
  `source_type` varchar(40) NOT NULL COMMENT '数据源类型：MARKET/SENTIMENT/FINANCE/CAPITAL/EVENT/SECTOR',
  `base_url` varchar(300) DEFAULT NULL COMMENT '基础 URL',
  `priority` int DEFAULT 100 COMMENT '优先级，越小越优先',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `fail_count` int DEFAULT 0 COMMENT '连续失败次数',
  `success_count` int DEFAULT 0 COMMENT '成功次数',
  `last_status` varchar(20) DEFAULT 'UNKNOWN' COMMENT '最近状态',
  `last_check_time` datetime DEFAULT NULL COMMENT '最近检查时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_data_source_code` (`source_code`),
  KEY `idx_data_source_type` (`source_type`, `enabled`, `priority`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据源配置表';

CREATE TABLE IF NOT EXISTS `source_api_call_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `source_code` varchar(80) NOT NULL COMMENT '数据源编码',
  `api_name` varchar(120) DEFAULT NULL COMMENT '接口名称',
  `status` varchar(20) NOT NULL COMMENT '状态：SUCCESS/FAILED/SKIPPED',
  `duration_ms` bigint DEFAULT NULL COMMENT '耗时',
  `message` varchar(1000) DEFAULT NULL COMMENT '信息',
  `call_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '调用时间',
  PRIMARY KEY (`id`),
  KEY `idx_source_call_time` (`source_code`, `call_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据源 API 调用日志表';

CREATE TABLE IF NOT EXISTS `metadata_table` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `table_name` varchar(120) NOT NULL COMMENT '表名',
  `table_comment` varchar(300) DEFAULT NULL COMMENT '表说明',
  `domain` varchar(80) DEFAULT NULL COMMENT '业务域',
  `source_code` varchar(80) DEFAULT NULL COMMENT '数据来源',
  `quality_level` varchar(20) DEFAULT 'B' COMMENT '质量等级',
  `update_frequency` varchar(40) DEFAULT 'DAILY' COMMENT '更新频率',
  `owner` varchar(80) DEFAULT 'local' COMMENT '负责人',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_metadata_table_name` (`table_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据表元信息';

CREATE TABLE IF NOT EXISTS `metadata_column` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `table_name` varchar(120) NOT NULL COMMENT '表名',
  `column_name` varchar(120) NOT NULL COMMENT '字段名',
  `column_comment` varchar(300) DEFAULT NULL COMMENT '字段说明',
  `data_type` varchar(80) DEFAULT NULL COMMENT '数据类型',
  `unit` varchar(40) DEFAULT NULL COMMENT '单位',
  `enum_code` varchar(80) DEFAULT NULL COMMENT '枚举编码',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_metadata_column` (`table_name`, `column_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字段元信息';

CREATE TABLE IF NOT EXISTS `metadata_indicator` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `indicator_code` varchar(80) NOT NULL COMMENT '指标编码',
  `indicator_name` varchar(120) NOT NULL COMMENT '指标名称',
  `domain` varchar(80) DEFAULT NULL COMMENT '业务域',
  `unit` varchar(40) DEFAULT NULL COMMENT '单位',
  `formula` varchar(1000) DEFAULT NULL COMMENT '计算公式',
  `description` varchar(1000) DEFAULT NULL COMMENT '说明',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_metadata_indicator_code` (`indicator_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='指标口径定义表';

CREATE TABLE IF NOT EXISTS `metadata_lineage` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `target_table` varchar(120) NOT NULL COMMENT '目标表',
  `source_table` varchar(120) NOT NULL COMMENT '来源表',
  `lineage_type` varchar(40) DEFAULT 'DERIVED' COMMENT '血缘类型',
  `description` varchar(500) DEFAULT NULL COMMENT '说明',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_metadata_lineage_target` (`target_table`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据血缘关系表';

CREATE TABLE IF NOT EXISTS `trade_calendar` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `trade_date` date NOT NULL COMMENT '日期',
  `market` varchar(20) DEFAULT 'A股' COMMENT '市场',
  `is_trade_day` tinyint NOT NULL DEFAULT 1 COMMENT '是否交易日',
  `prev_trade_date` date DEFAULT NULL COMMENT '上一交易日',
  `next_trade_date` date DEFAULT NULL COMMENT '下一交易日',
  `remark` varchar(200) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_trade_calendar_market_date` (`market`, `trade_date`),
  KEY `idx_trade_calendar_open` (`market`, `is_trade_day`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易日历表';

CREATE TABLE IF NOT EXISTS `market_session_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `market` varchar(20) NOT NULL COMMENT '市场',
  `session_name` varchar(40) NOT NULL COMMENT '时段名称',
  `start_time` varchar(20) NOT NULL COMMENT '开始时间',
  `end_time` varchar(20) NOT NULL COMMENT '结束时间',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_market_session` (`market`, `session_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='交易时段配置表';

CREATE TABLE IF NOT EXISTS `data_backfill_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_code` varchar(80) NOT NULL COMMENT '任务编码',
  `data_type` varchar(40) NOT NULL COMMENT '数据类型',
  `target_code` varchar(20) DEFAULT NULL COMMENT '目标代码',
  `start_date` date DEFAULT NULL COMMENT '开始日期',
  `end_date` date DEFAULT NULL COMMENT '结束日期',
  `status` varchar(20) DEFAULT 'PENDING' COMMENT '状态',
  `retry_count` int DEFAULT 0 COMMENT '重试次数',
  `error_message` varchar(1000) DEFAULT NULL COMMENT '错误信息',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_backfill_task_code` (`task_code`),
  KEY `idx_backfill_status` (`status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='历史补数任务表';

CREATE TABLE IF NOT EXISTS `data_recalc_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_code` varchar(80) NOT NULL COMMENT '任务编码',
  `factor_code` varchar(80) DEFAULT NULL COMMENT '指标/因子编码',
  `target_code` varchar(20) DEFAULT NULL COMMENT '目标代码',
  `status` varchar(20) DEFAULT 'PENDING' COMMENT '状态',
  `message` varchar(1000) DEFAULT NULL COMMENT '信息',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_recalc_task_code` (`task_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='指标重算任务表';

CREATE TABLE IF NOT EXISTS `data_backup_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `backup_code` varchar(80) NOT NULL COMMENT '备份编码',
  `backup_type` varchar(40) DEFAULT 'MYSQL' COMMENT '备份类型',
  `file_path` varchar(500) DEFAULT NULL COMMENT '文件路径',
  `status` varchar(20) DEFAULT 'RECORDED' COMMENT '状态',
  `message` varchar(1000) DEFAULT NULL COMMENT '说明',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_backup_code` (`backup_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据备份记录表';

CREATE TABLE IF NOT EXISTS `agent_prompt_template` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `template_code` varchar(80) NOT NULL COMMENT '模板编码',
  `template_name` varchar(120) NOT NULL COMMENT '模板名称',
  `template_type` varchar(40) NOT NULL COMMENT '模板类型',
  `prompt_text` text COMMENT '提示词',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_template_code` (`template_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 提示词模板表';

CREATE TABLE IF NOT EXISTS `agent_context_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `template_code` varchar(80) NOT NULL COMMENT '模板编码',
  `context_key` varchar(80) NOT NULL COMMENT '上下文键',
  `source_table` varchar(120) DEFAULT NULL COMMENT '来源表',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_context` (`template_code`, `context_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 上下文配置表';

INSERT INTO `data_source_config` (`source_code`, `source_name`, `source_type`, `base_url`, `priority`, `enabled`, `last_status`, `remark`)
VALUES
  ('eastmoney_guba', '东方财富股吧', 'SENTIMENT', 'https://guba.eastmoney.com', 10, 1, 'READY', '当前主舆情源'),
  ('sina_quote', '新浪实时行情', 'MARKET', 'https://hq.sinajs.cn', 20, 1, 'READY', '行情备用源'),
  ('eastmoney_finance', '东方财富财务', 'FINANCE', 'https://emweb.securities.eastmoney.com', 30, 0, 'PLANNED', '财务源预留')
ON DUPLICATE KEY UPDATE `source_name` = VALUES(`source_name`), `priority` = VALUES(`priority`), `enabled` = VALUES(`enabled`), `last_status` = VALUES(`last_status`);

INSERT INTO `source_api_call_log` (`source_code`, `api_name`, `status`, `duration_ms`, `message`)
VALUES ('eastmoney_guba', 'local-health-check', 'SUCCESS', 0, '本地 MVP 初始化数据源健康日志');

INSERT INTO `metadata_table` (`table_name`, `table_comment`, `domain`, `source_code`, `quality_level`, `update_frequency`)
VALUES
  ('stock_master', '股票主数据', 'STOCK', 'local', 'A', 'ON_DEMAND'),
  ('market_quote_realtime', '实时行情快照', 'MARKET', 'sina_quote', 'B', 'INTRADAY'),
  ('agent_report', 'Agent 自动报告', 'AGENT', 'local', 'B', 'ON_DEMAND')
ON DUPLICATE KEY UPDATE `table_comment` = VALUES(`table_comment`), `quality_level` = VALUES(`quality_level`);

INSERT INTO `metadata_column` (`table_name`, `column_name`, `column_comment`, `data_type`, `unit`)
VALUES
  ('stock_master', 'stock_code', '股票代码', 'varchar', NULL),
  ('market_quote_realtime', 'price', '最新价', 'decimal', '元'),
  ('agent_report', 'content_md', 'Markdown 报告正文', 'text', NULL)
ON DUPLICATE KEY UPDATE `column_comment` = VALUES(`column_comment`), `unit` = VALUES(`unit`);

INSERT INTO `metadata_indicator` (`indicator_code`, `indicator_name`, `domain`, `unit`, `formula`, `description`)
VALUES
  ('total_score', '综合评分', 'FACTOR', 'score', '趋势/热度/风险合成', '用于机会雷达排序'),
  ('flow_score', '资金评分', 'CAPITAL', 'score', '主力/北向/融资综合', '用于资金异动观察')
ON DUPLICATE KEY UPDATE `indicator_name` = VALUES(`indicator_name`), `description` = VALUES(`description`);

INSERT INTO `metadata_lineage` (`target_table`, `source_table`, `lineage_type`, `description`)
VALUES ('agent_report', 'finance_indicator_daily', 'REFERENCE', 'Agent 报告引用财务指标'),
       ('agent_report', 'capital_flow_daily', 'REFERENCE', 'Agent 报告引用资金流');

INSERT INTO `trade_calendar` (`trade_date`, `market`, `is_trade_day`, `prev_trade_date`, `next_trade_date`, `remark`)
VALUES
  (CURDATE(), 'A股', CASE WHEN DAYOFWEEK(CURDATE()) IN (1, 7) THEN 0 ELSE 1 END, DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_ADD(CURDATE(), INTERVAL 1 DAY), '本地 MVP 自动生成'),
  (DATE_SUB(CURDATE(), INTERVAL 1 DAY), 'A股', CASE WHEN DAYOFWEEK(DATE_SUB(CURDATE(), INTERVAL 1 DAY)) IN (1, 7) THEN 0 ELSE 1 END, DATE_SUB(CURDATE(), INTERVAL 2 DAY), CURDATE(), '本地 MVP 自动生成'),
  (DATE_ADD(CURDATE(), INTERVAL 1 DAY), 'A股', CASE WHEN DAYOFWEEK(DATE_ADD(CURDATE(), INTERVAL 1 DAY)) IN (1, 7) THEN 0 ELSE 1 END, CURDATE(), DATE_ADD(CURDATE(), INTERVAL 2 DAY), '本地 MVP 自动生成')
ON DUPLICATE KEY UPDATE `is_trade_day` = VALUES(`is_trade_day`), `remark` = VALUES(`remark`);

INSERT INTO `market_session_config` (`market`, `session_name`, `start_time`, `end_time`, `enabled`)
VALUES ('A股', '上午', '09:30', '11:30', 1), ('A股', '下午', '13:00', '15:00', 1)
ON DUPLICATE KEY UPDATE `start_time` = VALUES(`start_time`), `end_time` = VALUES(`end_time`);

INSERT INTO `data_backfill_task` (`task_code`, `data_type`, `target_code`, `start_date`, `end_date`, `status`)
VALUES ('BF_MARKET_600519_SAMPLE', 'MARKET_KLINE', '600519', DATE_SUB(CURDATE(), INTERVAL 30 DAY), CURDATE(), 'PENDING')
ON DUPLICATE KEY UPDATE `status` = VALUES(`status`);

INSERT INTO `data_backup_record` (`backup_code`, `backup_type`, `file_path`, `status`, `message`)
VALUES ('BK_LOCAL_SAMPLE', 'MYSQL', './backup/stock-bbs-sample.sql', 'RECORDED', '本地备份记录样例，真实备份命令需部署环境执行')
ON DUPLICATE KEY UPDATE `status` = VALUES(`status`), `message` = VALUES(`message`);

INSERT INTO `agent_prompt_template` (`template_code`, `template_name`, `template_type`, `prompt_text`, `enabled`)
VALUES ('STOCK_DAILY_DEFAULT', '个股日报默认模板', 'STOCK_DAILY', '请基于行情、资金、事件、舆情和因子生成结构化日报，必须列出引用来源。', 1)
ON DUPLICATE KEY UPDATE `prompt_text` = VALUES(`prompt_text`), `enabled` = VALUES(`enabled`);

INSERT INTO `agent_context_config` (`template_code`, `context_key`, `source_table`, `enabled`)
VALUES
  ('STOCK_DAILY_DEFAULT', 'finance', 'finance_indicator_daily', 1),
  ('STOCK_DAILY_DEFAULT', 'capital', 'capital_flow_daily', 1),
  ('STOCK_DAILY_DEFAULT', 'events', 'stock_event_timeline', 1),
  ('STOCK_DAILY_DEFAULT', 'opinion', 'opinion_topic', 1)
ON DUPLICATE KEY UPDATE `source_table` = VALUES(`source_table`), `enabled` = VALUES(`enabled`);
