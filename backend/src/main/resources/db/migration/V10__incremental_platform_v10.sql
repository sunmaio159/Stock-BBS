-- Stock-BBS platform upgrade v10
-- Adds local production-enhancement MVPs for multi-source fallback, sectors, capital abnormal, events, factors, strategy, Agent, search/knowledge, and permissions.

CREATE TABLE IF NOT EXISTS `data_source_failover` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `business_type` varchar(40) NOT NULL COMMENT '业务类型',
  `primary_source` varchar(80) NOT NULL COMMENT '主源',
  `backup_source` varchar(80) NOT NULL COMMENT '备源',
  `fail_threshold` int DEFAULT 3 COMMENT '失败阈值',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_failover_rule` (`business_type`, `primary_source`, `backup_source`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='多源 fallback 策略表';

CREATE TABLE IF NOT EXISTS `sector_master` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `sector_code` varchar(80) NOT NULL COMMENT '板块编码',
  `sector_name` varchar(120) NOT NULL COMMENT '板块名称',
  `sector_type` varchar(40) NOT NULL COMMENT 'INDUSTRY/CONCEPT/INDEX',
  `description` varchar(500) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sector_code` (`sector_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='板块主表';

CREATE TABLE IF NOT EXISTS `sector_stock_mapping` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `sector_code` varchar(80) NOT NULL,
  `stock_code` varchar(20) NOT NULL,
  `stock_name` varchar(80) DEFAULT NULL,
  `role_type` varchar(40) DEFAULT 'MEMBER' COMMENT 'LEADER/FOLLOWER/MEMBER',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sector_stock` (`sector_code`, `stock_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='股票板块映射表';

CREATE TABLE IF NOT EXISTS `industry_chain_node` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `theme_code` varchar(80) NOT NULL,
  `node_code` varchar(80) NOT NULL,
  `node_name` varchar(120) NOT NULL,
  `node_level` varchar(40) DEFAULT 'MID' COMMENT 'UP/MID/DOWN',
  `description` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chain_node` (`theme_code`, `node_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='产业链节点表';

CREATE TABLE IF NOT EXISTS `sector_daily_metric` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `sector_code` varchar(80) NOT NULL,
  `trade_date` date NOT NULL,
  `change_pct` decimal(10,4) DEFAULT NULL,
  `amount` decimal(20,2) DEFAULT NULL,
  `hot_score` decimal(10,4) DEFAULT NULL,
  `capital_score` decimal(10,4) DEFAULT NULL,
  `leader_stock` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sector_metric_date` (`sector_code`, `trade_date`),
  KEY `idx_sector_metric_hot` (`trade_date`, `hot_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='板块每日指标表';

CREATE TABLE IF NOT EXISTS `theme_rotation_signal` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `theme_code` varchar(80) NOT NULL,
  `signal_date` date NOT NULL,
  `signal_level` varchar(20) DEFAULT 'INFO',
  `reason` varchar(500) DEFAULT NULL,
  `score` decimal(10,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_theme_rotation` (`theme_code`, `signal_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题材轮动信号表';

CREATE TABLE IF NOT EXISTS `capital_abnormal_signal` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `stock_name` varchar(80) DEFAULT NULL,
  `signal_type` varchar(40) NOT NULL COMMENT 'MAIN_INFLOW/LIMIT_UP/LHB',
  `signal_level` varchar(20) DEFAULT 'INFO',
  `amount` decimal(20,2) DEFAULT NULL,
  `reason` varchar(500) DEFAULT NULL,
  `signal_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_capital_abnormal_time` (`signal_time`, `signal_level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资金异动信号表';

CREATE TABLE IF NOT EXISTS `lhb_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `stock_name` varchar(80) DEFAULT NULL,
  `trade_date` date NOT NULL,
  `reason` varchar(300) DEFAULT NULL,
  `buy_amount` decimal(20,2) DEFAULT NULL,
  `sell_amount` decimal(20,2) DEFAULT NULL,
  `net_amount` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_lhb_stock_date` (`stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='龙虎榜日表';

CREATE TABLE IF NOT EXISTS `limit_up_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `stock_name` varchar(80) DEFAULT NULL,
  `trade_date` date NOT NULL,
  `seal_amount` decimal(20,2) DEFAULT NULL COMMENT '封单金额',
  `open_count` int DEFAULT 0 COMMENT '炸板次数',
  `reason` varchar(300) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_limit_up_stock_date` (`stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='涨停明细表';

CREATE TABLE IF NOT EXISTS `news_article` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `article_code` varchar(80) NOT NULL,
  `title` varchar(300) NOT NULL,
  `content` text,
  `source_name` varchar(80) DEFAULT NULL,
  `publish_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_news_article_code` (`article_code`),
  FULLTEXT KEY `ft_news_title_content` (`title`, `content`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='新闻原文表';

CREATE TABLE IF NOT EXISTS `event_extract_result` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `event_code` varchar(80) NOT NULL,
  `source_type` varchar(40) NOT NULL,
  `source_id` varchar(80) DEFAULT NULL,
  `event_type` varchar(40) NOT NULL,
  `stock_code` varchar(20) DEFAULT NULL,
  `event_title` varchar(300) NOT NULL,
  `impact_score` decimal(10,4) DEFAULT NULL,
  `summary` varchar(1000) DEFAULT NULL,
  `extract_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_extract_code` (`event_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事件抽取结果表';

CREATE TABLE IF NOT EXISTS `factor_rank_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `factor_code` varchar(80) NOT NULL,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `factor_value` decimal(20,6) DEFAULT NULL,
  `rank_no` int DEFAULT NULL,
  `percentile` decimal(10,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_rank` (`factor_code`, `stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='因子每日排名表';

CREATE TABLE IF NOT EXISTS `factor_ic_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `factor_code` varchar(80) NOT NULL,
  `trade_date` date NOT NULL,
  `ic_value` decimal(10,6) DEFAULT NULL,
  `rank_ic_value` decimal(10,6) DEFAULT NULL,
  `sample_count` int DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_ic` (`factor_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='因子 IC 评估表';

CREATE TABLE IF NOT EXISTS `strategy_definition` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `strategy_code` varchar(80) NOT NULL,
  `strategy_name` varchar(120) NOT NULL,
  `rule_json` text COMMENT '策略规则 JSON',
  `version_no` int DEFAULT 1,
  `status` varchar(20) DEFAULT 'ACTIVE',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_strategy_definition_code` (`strategy_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='策略定义增强表';

CREATE TABLE IF NOT EXISTS `backtest_equity_curve` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(80) NOT NULL,
  `trade_date` date NOT NULL,
  `equity` decimal(20,2) DEFAULT NULL,
  `drawdown` decimal(10,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_equity_curve` (`task_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测净值曲线表';

CREATE TABLE IF NOT EXISTS `agent_run_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(80) DEFAULT NULL,
  `run_status` varchar(20) DEFAULT 'SUCCESS',
  `context_summary` varchar(1000) DEFAULT NULL,
  `message` varchar(1000) DEFAULT NULL,
  `run_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_run_time` (`run_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 执行日志表';

CREATE TABLE IF NOT EXISTS `agent_report_asset` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_code` varchar(80) NOT NULL,
  `asset_type` varchar(40) NOT NULL COMMENT 'HTML/PNG/MD',
  `asset_path` varchar(500) DEFAULT NULL,
  `asset_status` varchar(20) DEFAULT 'GENERATED',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_asset_report` (`report_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 报告附件表';

CREATE TABLE IF NOT EXISTS `search_document` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `doc_code` varchar(120) NOT NULL,
  `doc_type` varchar(40) NOT NULL,
  `stock_code` varchar(20) DEFAULT NULL,
  `title` varchar(300) NOT NULL,
  `content` text,
  `source_table` varchar(120) DEFAULT NULL,
  `publish_time` datetime DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_search_doc_code` (`doc_code`),
  FULLTEXT KEY `ft_search_title_content` (`title`, `content`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='全文搜索文档表';

CREATE TABLE IF NOT EXISTS `search_keyword_trend` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `keyword` varchar(120) NOT NULL,
  `stat_date` date NOT NULL,
  `hit_count` int DEFAULT 0,
  `hot_score` decimal(10,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_keyword_trend` (`keyword`, `stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='搜索关键词趋势表';

CREATE TABLE IF NOT EXISTS `knowledge_chunk` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `chunk_code` varchar(120) NOT NULL,
  `doc_code` varchar(120) NOT NULL,
  `chunk_text` text,
  `chunk_order` int DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_knowledge_chunk` (`chunk_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库切片表';

CREATE TABLE IF NOT EXISTS `sys_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role_code` varchar(80) NOT NULL,
  `role_name` varchar(120) NOT NULL,
  `description` varchar(300) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统角色表';

CREATE TABLE IF NOT EXISTS `sys_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `permission_code` varchar(120) NOT NULL,
  `permission_name` varchar(120) NOT NULL,
  `permission_type` varchar(40) DEFAULT 'API',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_permission_code` (`permission_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统权限表';

CREATE TABLE IF NOT EXISTS `sys_login_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(80) DEFAULT NULL,
  `login_status` varchar(20) DEFAULT 'SUCCESS',
  `message` varchar(300) DEFAULT NULL,
  `login_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_login_user_time` (`username`, `login_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录日志表';

CREATE TABLE IF NOT EXISTS `secret_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `secret_key` varchar(120) NOT NULL,
  `masked_value` varchar(300) DEFAULT NULL,
  `secret_type` varchar(40) DEFAULT 'WEBHOOK',
  `status` varchar(20) DEFAULT 'MASKED',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_secret_key` (`secret_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='敏感配置表';

INSERT INTO data_source_failover (business_type, primary_source, backup_source, fail_threshold, enabled)
VALUES ('MARKET_QUOTE', 'eastmoney_guba', 'sina_quote', 3, 1)
ON DUPLICATE KEY UPDATE fail_threshold = VALUES(fail_threshold), enabled = VALUES(enabled);

INSERT INTO sector_master (sector_code, sector_name, sector_type, description)
VALUES ('BAIJIU', '白酒概念', 'CONCEPT', '消费板块核心概念样例')
ON DUPLICATE KEY UPDATE sector_name = VALUES(sector_name);

INSERT INTO sector_stock_mapping (sector_code, stock_code, stock_name, role_type)
VALUES ('BAIJIU', '600519', '贵州茅台', 'LEADER')
ON DUPLICATE KEY UPDATE role_type = VALUES(role_type);

INSERT INTO industry_chain_node (theme_code, node_code, node_name, node_level, description)
VALUES ('BAIJIU', 'BAIJIU_BRAND', '品牌酒企', 'MID', '白酒产业链核心品牌环节')
ON DUPLICATE KEY UPDATE description = VALUES(description);

INSERT INTO sector_daily_metric (sector_code, trade_date, change_pct, amount, hot_score, capital_score, leader_stock)
VALUES ('BAIJIU', CURDATE(), 1.2600, 9800000000.00, 72.5000, 68.0000, '600519')
ON DUPLICATE KEY UPDATE hot_score = VALUES(hot_score), capital_score = VALUES(capital_score);

INSERT INTO theme_rotation_signal (theme_code, signal_date, signal_level, reason, score)
VALUES ('BAIJIU', CURDATE(), 'INFO', '白酒概念热度稳定，龙头维持关注', 70.0000)
ON DUPLICATE KEY UPDATE reason = VALUES(reason), score = VALUES(score);

INSERT INTO capital_abnormal_signal (stock_code, stock_name, signal_type, signal_level, amount, reason)
VALUES ('600519', '贵州茅台', 'MAIN_INFLOW', 'INFO', 128000000.00, '主力资金净流入样例信号');

INSERT INTO lhb_daily (stock_code, stock_name, trade_date, reason, buy_amount, sell_amount, net_amount)
VALUES ('600519', '贵州茅台', CURDATE(), '本地 MVP 龙虎榜样例', 320000000.00, 210000000.00, 110000000.00)
ON DUPLICATE KEY UPDATE net_amount = VALUES(net_amount);

INSERT INTO limit_up_detail (stock_code, stock_name, trade_date, seal_amount, open_count, reason)
VALUES ('600519', '贵州茅台', CURDATE(), 0.00, 0, '非涨停样例记录')
ON DUPLICATE KEY UPDATE reason = VALUES(reason);

INSERT INTO news_article (article_code, title, content, source_name, publish_time)
VALUES ('NEWS_LOCAL_600519', '贵州茅台投研数据更新', '本地 MVP 新闻样例，用于搜索、事件抽取与 Agent 报告引用。', 'local-mvp', NOW())
ON DUPLICATE KEY UPDATE title = VALUES(title), content = VALUES(content);

INSERT INTO event_extract_result (event_code, source_type, source_id, event_type, stock_code, event_title, impact_score, summary)
VALUES ('EXTRACT_NEWS_LOCAL_600519', 'NEWS', 'NEWS_LOCAL_600519', 'FINANCE', '600519', '投研数据更新事件', 68.0000, '规则抽取的本地事件样例')
ON DUPLICATE KEY UPDATE impact_score = VALUES(impact_score), summary = VALUES(summary);

INSERT INTO factor_rank_daily (factor_code, stock_code, trade_date, factor_value, rank_no, percentile)
VALUES ('total_score', '600519', CURDATE(), 78.500000, 1, 0.9500)
ON DUPLICATE KEY UPDATE rank_no = VALUES(rank_no), percentile = VALUES(percentile);

INSERT INTO factor_ic_daily (factor_code, trade_date, ic_value, rank_ic_value, sample_count)
VALUES ('total_score', CURDATE(), 0.120000, 0.180000, 30)
ON DUPLICATE KEY UPDATE ic_value = VALUES(ic_value), rank_ic_value = VALUES(rank_ic_value);

INSERT INTO strategy_definition (strategy_code, strategy_name, rule_json, version_no, status)
VALUES ('HOT_TREND_V2', '热度趋势增强策略', '{"buy":["total_score>=65","flow_score>=60"],"sell":["risk_score>=80"],"fee":0.0003,"slippage":0.001}', 1, 'ACTIVE')
ON DUPLICATE KEY UPDATE rule_json = VALUES(rule_json), status = VALUES(status);

INSERT INTO backtest_equity_curve (task_code, trade_date, equity, drawdown)
VALUES ('BT_HOT_TREND_SAMPLE', CURDATE(), 108600.00, -0.0320)
ON DUPLICATE KEY UPDATE equity = VALUES(equity), drawdown = VALUES(drawdown);

INSERT INTO agent_run_log (task_code, run_status, context_summary, message)
VALUES ('AGENT_STOCK_DAILY_600519', 'SUCCESS', 'finance,capital,event,opinion,factor', '本地 Agent 生产增强样例执行成功');

INSERT INTO agent_report_asset (report_code, asset_type, asset_path, asset_status)
VALUES ('RPT_600519_DAILY_SAMPLE', 'HTML', './reports/RPT_600519_DAILY_SAMPLE.html', 'GENERATED');

INSERT INTO search_document (doc_code, doc_type, stock_code, title, content, source_table, publish_time)
VALUES ('DOC_NEWS_LOCAL_600519', 'NEWS', '600519', '贵州茅台投研数据更新', '本地 MVP 新闻样例，可用于全文搜索和知识库切片。', 'news_article', NOW())
ON DUPLICATE KEY UPDATE title = VALUES(title), content = VALUES(content);

INSERT INTO search_keyword_trend (keyword, stat_date, hit_count, hot_score)
VALUES ('贵州茅台', CURDATE(), 12, 70.0000)
ON DUPLICATE KEY UPDATE hit_count = VALUES(hit_count), hot_score = VALUES(hot_score);

INSERT INTO knowledge_chunk (chunk_code, doc_code, chunk_text, chunk_order)
VALUES ('CHUNK_NEWS_LOCAL_600519_1', 'DOC_NEWS_LOCAL_600519', '贵州茅台投研数据更新，可引用财务、资金和事件数据。', 1)
ON DUPLICATE KEY UPDATE chunk_text = VALUES(chunk_text);

INSERT INTO sys_role (role_code, role_name, description)
VALUES ('ADMIN', '管理员', '拥有本地全部管理权限'), ('RESEARCHER', '研究员', '可查看投研数据与运行分析任务'), ('READONLY', '只读用户', '仅查看数据')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name);

INSERT INTO sys_permission (permission_code, permission_name, permission_type)
VALUES ('api:research:read', '读取投研数据', 'API'), ('api:agent:run', '运行 Agent 任务', 'API'), ('api:admin:manage', '管理配置', 'API')
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name);

INSERT INTO sys_login_log (username, login_status, message)
VALUES ('admin', 'SUCCESS', '本地 MVP 登录日志样例');

INSERT INTO secret_config (secret_key, masked_value, secret_type, status)
VALUES ('WECHAT_WEBHOOK', '****', 'WEBHOOK', 'MASKED')
ON DUPLICATE KEY UPDATE masked_value = VALUES(masked_value), status = VALUES(status);
