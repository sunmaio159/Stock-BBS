-- Stock-BBS platform upgrade v8
-- Adds local MVP data tables for finance, capital flow, events, NLP insights, backtest, agent reports and audit.

CREATE TABLE IF NOT EXISTS `finance_indicator_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(80) DEFAULT NULL COMMENT '股票名称',
  `report_date` date NOT NULL COMMENT '报告日期',
  `revenue` decimal(20,2) DEFAULT NULL COMMENT '营业收入',
  `net_profit` decimal(20,2) DEFAULT NULL COMMENT '净利润',
  `roe` decimal(10,4) DEFAULT NULL COMMENT 'ROE',
  `gross_margin` decimal(10,4) DEFAULT NULL COMMENT '毛利率',
  `pe` decimal(10,4) DEFAULT NULL COMMENT '市盈率',
  `pb` decimal(10,4) DEFAULT NULL COMMENT '市净率',
  `dividend_yield` decimal(10,4) DEFAULT NULL COMMENT '股息率',
  `summary` varchar(500) DEFAULT NULL COMMENT '财务摘要',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_finance_stock_date` (`stock_code`, `report_date`),
  KEY `idx_finance_stock` (`stock_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='财务指标日表';

CREATE TABLE IF NOT EXISTS `capital_flow_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(80) DEFAULT NULL COMMENT '股票名称',
  `trade_date` date NOT NULL COMMENT '交易日期',
  `main_net_inflow` decimal(20,2) DEFAULT NULL COMMENT '主力净流入',
  `super_large_net_inflow` decimal(20,2) DEFAULT NULL COMMENT '超大单净流入',
  `northbound_holding` decimal(20,2) DEFAULT NULL COMMENT '北向持仓',
  `margin_balance` decimal(20,2) DEFAULT NULL COMMENT '融资融券余额',
  `flow_score` decimal(10,4) DEFAULT NULL COMMENT '资金评分',
  `summary` varchar(500) DEFAULT NULL COMMENT '资金摘要',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_capital_stock_date` (`stock_code`, `trade_date`),
  KEY `idx_capital_date_score` (`trade_date`, `flow_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资金流日表';

CREATE TABLE IF NOT EXISTS `stock_event_timeline` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `event_code` varchar(80) NOT NULL COMMENT '事件编码',
  `stock_code` varchar(20) DEFAULT NULL COMMENT '股票代码',
  `stock_name` varchar(80) DEFAULT NULL COMMENT '股票名称',
  `event_type` varchar(40) NOT NULL COMMENT '事件类型',
  `event_title` varchar(200) NOT NULL COMMENT '事件标题',
  `event_summary` varchar(1000) DEFAULT NULL COMMENT '事件摘要',
  `impact_score` decimal(10,4) DEFAULT NULL COMMENT '影响评分',
  `source_name` varchar(80) DEFAULT NULL COMMENT '来源',
  `event_time` datetime NOT NULL COMMENT '事件时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stock_event_code` (`event_code`),
  KEY `idx_event_stock_time` (`stock_code`, `event_time`),
  KEY `idx_event_type_time` (`event_type`, `event_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='股票事件时间线表';

CREATE TABLE IF NOT EXISTS `opinion_topic` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `topic_name` varchar(120) NOT NULL COMMENT '主题名称',
  `sentiment_label` varchar(20) DEFAULT NULL COMMENT '情绪标签',
  `confidence` decimal(10,4) DEFAULT NULL COMMENT '置信度',
  `hot_score` decimal(10,4) DEFAULT NULL COMMENT '热度分',
  `bull_reason` varchar(500) DEFAULT NULL COMMENT '看多理由',
  `bear_reason` varchar(500) DEFAULT NULL COMMENT '看空理由',
  `sample_count` int DEFAULT 0 COMMENT '样本数',
  `analysis_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '分析时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_opinion_topic_stock` (`stock_code`, `topic_name`),
  KEY `idx_opinion_stock_score` (`stock_code`, `hot_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='舆情主题识别表';

CREATE TABLE IF NOT EXISTS `backtest_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_code` varchar(80) NOT NULL COMMENT '任务编码',
  `strategy_code` varchar(80) NOT NULL COMMENT '策略编码',
  `strategy_name` varchar(120) DEFAULT NULL COMMENT '策略名称',
  `start_date` date DEFAULT NULL COMMENT '开始日期',
  `end_date` date DEFAULT NULL COMMENT '结束日期',
  `initial_cash` decimal(20,2) DEFAULT 100000.00 COMMENT '初始资金',
  `status` varchar(20) DEFAULT 'FINISHED' COMMENT '状态',
  `total_return` decimal(10,4) DEFAULT NULL COMMENT '总收益率',
  `max_drawdown` decimal(10,4) DEFAULT NULL COMMENT '最大回撤',
  `win_rate` decimal(10,4) DEFAULT NULL COMMENT '胜率',
  `summary` varchar(500) DEFAULT NULL COMMENT '回测摘要',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_backtest_task_code` (`task_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测任务表';

CREATE TABLE IF NOT EXISTS `backtest_trade` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_id` bigint NOT NULL COMMENT '任务 ID',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(80) DEFAULT NULL COMMENT '股票名称',
  `trade_date` date NOT NULL COMMENT '交易日期',
  `side` varchar(10) NOT NULL COMMENT 'BUY/SELL',
  `price` decimal(16,4) DEFAULT NULL COMMENT '价格',
  `quantity` int DEFAULT NULL COMMENT '数量',
  `amount` decimal(20,2) DEFAULT NULL COMMENT '金额',
  `profit` decimal(20,2) DEFAULT NULL COMMENT '收益',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_backtest_trade_once` (`task_id`, `stock_code`, `trade_date`, `side`),
  KEY `idx_backtest_trade_task` (`task_id`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测交易明细表';

CREATE TABLE IF NOT EXISTS `agent_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_code` varchar(80) NOT NULL COMMENT '任务编码',
  `task_name` varchar(120) NOT NULL COMMENT '任务名称',
  `task_type` varchar(40) NOT NULL COMMENT '任务类型：STOCK_DAILY/WATCHLIST_REVIEW/MARKET_CLOSE',
  `target_code` varchar(20) DEFAULT NULL COMMENT '目标代码',
  `schedule_cron` varchar(80) DEFAULT NULL COMMENT '调度表达式',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `last_run_time` datetime DEFAULT NULL COMMENT '最近运行时间',
  `status` varchar(20) DEFAULT 'READY' COMMENT '状态',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_task_code` (`task_code`),
  KEY `idx_agent_task_type` (`task_type`, `enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 任务定义表';

CREATE TABLE IF NOT EXISTS `agent_report` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `report_code` varchar(80) NOT NULL COMMENT '报告编码',
  `report_type` varchar(40) NOT NULL COMMENT '报告类型',
  `target_code` varchar(20) DEFAULT NULL COMMENT '目标代码',
  `title` varchar(200) NOT NULL COMMENT '标题',
  `summary` varchar(1000) DEFAULT NULL COMMENT '摘要',
  `content_md` text COMMENT 'Markdown 内容',
  `source_refs` varchar(1000) DEFAULT NULL COMMENT '引用材料',
  `status` varchar(20) DEFAULT 'GENERATED' COMMENT '状态',
  `generate_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_report_code` (`report_code`),
  KEY `idx_agent_report_target` (`target_code`, `generate_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 自动报告表';

CREATE TABLE IF NOT EXISTS `agent_push_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `report_code` varchar(80) DEFAULT NULL COMMENT '报告编码',
  `channel` varchar(40) NOT NULL COMMENT '推送渠道',
  `target` varchar(120) DEFAULT NULL COMMENT '推送目标',
  `push_status` varchar(20) DEFAULT 'PENDING' COMMENT '推送状态',
  `message` varchar(500) DEFAULT NULL COMMENT '推送消息',
  `push_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '推送时间',
  PRIMARY KEY (`id`),
  KEY `idx_agent_push_report` (`report_code`),
  KEY `idx_agent_push_time` (`push_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 推送日志表';

CREATE TABLE IF NOT EXISTS `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(80) NOT NULL COMMENT '用户名',
  `display_name` varchar(120) DEFAULT NULL COMMENT '展示名',
  `role_name` varchar(80) DEFAULT 'ADMIN' COMMENT '角色',
  `status` varchar(20) DEFAULT 'ACTIVE' COMMENT '状态',
  `last_login_time` datetime DEFAULT NULL COMMENT '最近登录',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

CREATE TABLE IF NOT EXISTS `sys_operation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(80) DEFAULT NULL COMMENT '用户名',
  `operation_type` varchar(80) NOT NULL COMMENT '操作类型',
  `target_type` varchar(80) DEFAULT NULL COMMENT '目标类型',
  `target_id` varchar(80) DEFAULT NULL COMMENT '目标 ID',
  `detail` varchar(1000) DEFAULT NULL COMMENT '详情',
  `operation_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_sys_operation_time` (`operation_time`),
  KEY `idx_sys_operation_user` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统操作日志表';

INSERT INTO `finance_indicator_daily` (`stock_code`, `stock_name`, `report_date`, `revenue`, `net_profit`, `roe`, `gross_margin`, `pe`, `pb`, `dividend_yield`, `summary`)
VALUES ('600519', '贵州茅台', '2026-03-31', 46485000000.00, 24065000000.00, 9.8200, 91.2400, 24.8000, 8.9000, 2.1200, '营收和净利保持稳健，ROE 与毛利率处于高位')
ON DUPLICATE KEY UPDATE `stock_name` = VALUES(`stock_name`), `summary` = VALUES(`summary`);

INSERT INTO `capital_flow_daily` (`stock_code`, `stock_name`, `trade_date`, `main_net_inflow`, `super_large_net_inflow`, `northbound_holding`, `margin_balance`, `flow_score`, `summary`)
VALUES ('600519', '贵州茅台', CURDATE(), 128000000.00, 68000000.00, 18450000000.00, 9250000000.00, 78.5000, '主力资金小幅净流入，北向持仓稳定')
ON DUPLICATE KEY UPDATE `summary` = VALUES(`summary`), `flow_score` = VALUES(`flow_score`);

INSERT INTO `stock_event_timeline` (`event_code`, `stock_code`, `stock_name`, `event_type`, `event_title`, `event_summary`, `impact_score`, `source_name`, `event_time`)
VALUES ('EVT_600519_FINANCE_20260331', '600519', '贵州茅台', 'FINANCE', '一季报核心指标更新', '平台已沉淀财务指标，可用于画像与报告引用。', 72.0000, 'local-mvp', NOW())
ON DUPLICATE KEY UPDATE `event_summary` = VALUES(`event_summary`), `impact_score` = VALUES(`impact_score`);

INSERT INTO `opinion_topic` (`stock_code`, `topic_name`, `sentiment_label`, `confidence`, `hot_score`, `bull_reason`, `bear_reason`, `sample_count`)
VALUES ('600519', '业绩稳定', 'POSITIVE', 0.8200, 76.0000, '投资者关注高毛利和现金流稳定性', '估值弹性和增长速度存在分歧', 24)
ON DUPLICATE KEY UPDATE `hot_score` = VALUES(`hot_score`), `sample_count` = VALUES(`sample_count`);

INSERT INTO `backtest_task` (`task_code`, `strategy_code`, `strategy_name`, `start_date`, `end_date`, `initial_cash`, `status`, `total_return`, `max_drawdown`, `win_rate`, `summary`)
VALUES ('BT_HOT_TREND_SAMPLE', 'HOT_TREND', '热度趋势共振样例回测', DATE_SUB(CURDATE(), INTERVAL 60 DAY), CURDATE(), 100000.00, 'FINISHED', 0.0860, -0.0320, 0.6250, '基于已有机会信号的轻量样例回测，后续可接入真实交易规则')
ON DUPLICATE KEY UPDATE `status` = VALUES(`status`), `summary` = VALUES(`summary`);

INSERT INTO `backtest_trade` (`task_id`, `stock_code`, `stock_name`, `trade_date`, `side`, `price`, `quantity`, `amount`, `profit`)
SELECT t.id, '600519', '贵州茅台', DATE_SUB(CURDATE(), INTERVAL 10 DAY), 'BUY', 1560.0000, 100, 156000.00, NULL
FROM `backtest_task` t WHERE t.task_code = 'BT_HOT_TREND_SAMPLE'
ON DUPLICATE KEY UPDATE `price` = VALUES(`price`);

INSERT INTO `agent_task` (`task_code`, `task_name`, `task_type`, `target_code`, `schedule_cron`, `enabled`, `status`)
VALUES
  ('AGENT_STOCK_DAILY_600519', '贵州茅台个股日报', 'STOCK_DAILY', '600519', '0 30 16 * * ?', 1, 'READY'),
  ('AGENT_WATCHLIST_REVIEW', '自选股盘后复盘', 'WATCHLIST_REVIEW', NULL, '0 0 17 * * ?', 1, 'READY'),
  ('AGENT_MARKET_CLOSE', '收盘复盘摘要', 'MARKET_CLOSE', NULL, '0 30 15 * * ?', 1, 'READY')
ON DUPLICATE KEY UPDATE `task_name` = VALUES(`task_name`), `enabled` = VALUES(`enabled`), `status` = VALUES(`status`);

INSERT INTO `agent_report` (`report_code`, `report_type`, `target_code`, `title`, `summary`, `content_md`, `source_refs`, `status`)
VALUES ('RPT_600519_DAILY_SAMPLE', 'STOCK_DAILY', '600519', '贵州茅台本地样例日报', '综合财务、资金、事件与舆情主题生成的本地样例报告。', '## 结论\n- 财务质量稳定\n- 资金流温和\n- 舆情主题偏正向\n\n> 本报告为本地 MVP 样例，后续可接入自动生成任务。', 'finance_indicator_daily,capital_flow_daily,stock_event_timeline,opinion_topic', 'GENERATED')
ON DUPLICATE KEY UPDATE `summary` = VALUES(`summary`), `content_md` = VALUES(`content_md`);

INSERT INTO `agent_push_log` (`report_code`, `channel`, `target`, `push_status`, `message`)
VALUES ('RPT_600519_DAILY_SAMPLE', 'WECHAT', 'local-preview', 'PENDING', '微信推送为本地 MVP 占位，待配置真实 webhook') ;

INSERT INTO `sys_user` (`username`, `display_name`, `role_name`, `status`)
VALUES ('admin', '本地管理员', 'ADMIN', 'ACTIVE')
ON DUPLICATE KEY UPDATE `display_name` = VALUES(`display_name`), `status` = VALUES(`status`);

INSERT INTO `sys_operation_log` (`username`, `operation_type`, `target_type`, `target_id`, `detail`)
VALUES ('admin', 'PLATFORM_MVP_INIT', 'PLATFORM', 'v8', '初始化投研平台剩余模块 MVP 样例数据');
