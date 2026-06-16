-- Stock-BBS platform upgrade v18
-- Adds factor analytics, unified event pool, and realistic backtest engine tables.

CREATE TABLE IF NOT EXISTS `factor_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category_code` varchar(80) NOT NULL,
  `category_name` varchar(120) NOT NULL,
  `description` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_category_code` (`category_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='因子分类表';

CREATE TABLE IF NOT EXISTS `factor_normalized_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `factor_code` varchar(80) NOT NULL,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `raw_value` decimal(20,6) DEFAULT NULL,
  `z_score` decimal(20,6) DEFAULT NULL,
  `percentile` decimal(10,4) DEFAULT NULL,
  `industry_neutral_value` decimal(20,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_normalized_daily` (`factor_code`, `stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='标准化因子日表';

CREATE TABLE IF NOT EXISTS `factor_layer_return` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `factor_code` varchar(80) NOT NULL,
  `trade_date` date NOT NULL,
  `layer_no` int NOT NULL,
  `sample_count` int DEFAULT 0,
  `avg_return` decimal(12,6) DEFAULT NULL,
  `turnover_rate` decimal(12,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_layer_return` (`factor_code`, `trade_date`, `layer_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='因子分层收益表';

CREATE TABLE IF NOT EXISTS `factor_portfolio_score` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `portfolio_code` varchar(80) NOT NULL,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `score` decimal(20,6) DEFAULT NULL,
  `weight_json` json DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_portfolio_score` (`portfolio_code`, `stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='因子组合评分表';

CREATE TABLE IF NOT EXISTS `event_source_raw` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `source_type` varchar(40) NOT NULL,
  `source_id` varchar(120) NOT NULL,
  `title` varchar(300) DEFAULT NULL,
  `content` text,
  `publish_time` datetime DEFAULT NULL,
  `ingest_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_source_raw` (`source_type`, `source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事件原文池';

CREATE TABLE IF NOT EXISTS `event_entity_mapping` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `event_code` varchar(120) NOT NULL,
  `entity_type` varchar(40) NOT NULL,
  `entity_code` varchar(80) NOT NULL,
  `entity_name` varchar(120) DEFAULT NULL,
  `confidence` decimal(10,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_event_entity_mapping` (`event_code`, `entity_type`, `entity_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事件实体映射表';

CREATE TABLE IF NOT EXISTS `event_impact_backtest` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `event_code` varchar(120) NOT NULL,
  `stock_code` varchar(20) NOT NULL,
  `event_date` date NOT NULL,
  `return_1d` decimal(12,6) DEFAULT NULL,
  `return_3d` decimal(12,6) DEFAULT NULL,
  `return_5d` decimal(12,6) DEFAULT NULL,
  `return_10d` decimal(12,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_impact_backtest` (`event_code`, `stock_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事件影响回测表';

CREATE TABLE IF NOT EXISTS `backtest_position_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(80) NOT NULL,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `quantity` int DEFAULT 0,
  `market_value` decimal(20,2) DEFAULT NULL,
  `cash` decimal(20,2) DEFAULT NULL,
  `weight` decimal(10,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_backtest_position_daily` (`task_code`, `stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测每日持仓表';

CREATE TABLE IF NOT EXISTS `backtest_order` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(80) NOT NULL,
  `stock_code` varchar(20) NOT NULL,
  `order_date` date NOT NULL,
  `side` varchar(10) NOT NULL,
  `price` decimal(18,4) DEFAULT NULL,
  `quantity` int DEFAULT 0,
  `amount` decimal(20,2) DEFAULT NULL,
  `fee` decimal(20,2) DEFAULT NULL,
  `slippage` decimal(20,2) DEFAULT NULL,
  `order_status` varchar(20) DEFAULT 'FILLED',
  PRIMARY KEY (`id`),
  KEY `idx_backtest_order_task` (`task_code`, `order_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测委托记录表';

CREATE TABLE IF NOT EXISTS `backtest_param_set` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(80) NOT NULL,
  `param_code` varchar(80) NOT NULL,
  `param_json` json DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_backtest_param_set` (`task_code`, `param_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测参数组表';

CREATE TABLE IF NOT EXISTS `backtest_benchmark` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(80) NOT NULL,
  `benchmark_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `benchmark_return` decimal(12,6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_backtest_benchmark` (`task_code`, `benchmark_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测基准表现表';

CREATE TABLE IF NOT EXISTS `backtest_risk_metric` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(80) NOT NULL,
  `sharpe_ratio` decimal(12,6) DEFAULT NULL,
  `max_drawdown` decimal(12,6) DEFAULT NULL,
  `win_rate` decimal(12,6) DEFAULT NULL,
  `profit_loss_ratio` decimal(12,6) DEFAULT NULL,
  `metric_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_backtest_risk_metric` (`task_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='回测风险指标表';

INSERT INTO `factor_category` (`category_code`, `category_name`, `description`)
VALUES
  ('TECH', '技术因子', '技术形态和趋势类因子'),
  ('VOLUME_PRICE', '量价因子', '成交量、换手和价格共振因子'),
  ('CAPITAL', '资金因子', '主力、北向和融资资金因子'),
  ('FINANCE', '财务因子', '盈利质量和估值因子'),
  ('SENTIMENT', '舆情因子', '股吧、新闻和情绪因子'),
  ('EVENT', '事件因子', '公告、政策和风险事件因子')
ON DUPLICATE KEY UPDATE `category_name` = VALUES(`category_name`), `description` = VALUES(`description`);

INSERT INTO `factor_normalized_daily` (`factor_code`, `stock_code`, `trade_date`, `raw_value`, `z_score`, `percentile`, `industry_neutral_value`)
VALUES ('total_score', '600519', CURDATE(), 78.500000, 1.120000, 0.9500, 0.860000)
ON DUPLICATE KEY UPDATE `z_score` = VALUES(`z_score`), `percentile` = VALUES(`percentile`);

INSERT INTO `factor_layer_return` (`factor_code`, `trade_date`, `layer_no`, `sample_count`, `avg_return`, `turnover_rate`)
VALUES ('total_score', CURDATE(), 1, 30, 0.018500, 0.120000)
ON DUPLICATE KEY UPDATE `avg_return` = VALUES(`avg_return`), `turnover_rate` = VALUES(`turnover_rate`);

INSERT INTO `factor_portfolio_score` (`portfolio_code`, `stock_code`, `trade_date`, `score`, `weight_json`)
VALUES ('CORE_MULTI_FACTOR', '600519', CURDATE(), 82.600000, JSON_OBJECT('finance',0.35,'capital',0.25,'sentiment',0.20,'event',0.20))
ON DUPLICATE KEY UPDATE `score` = VALUES(`score`), `weight_json` = VALUES(`weight_json`);

INSERT INTO `event_source_raw` (`source_type`, `source_id`, `title`, `content`, `publish_time`)
VALUES ('NEWS', 'NEWS_LOCAL_600519', '贵州茅台投研数据更新', '财务、资金和事件数据已进入统一事件池。', NOW())
ON DUPLICATE KEY UPDATE `title` = VALUES(`title`), `content` = VALUES(`content`);

INSERT INTO `event_entity_mapping` (`event_code`, `entity_type`, `entity_code`, `entity_name`, `confidence`)
VALUES ('EXTRACT_NEWS_LOCAL_600519', 'STOCK', '600519', '贵州茅台', 0.9800);

INSERT INTO `event_impact_backtest` (`event_code`, `stock_code`, `event_date`, `return_1d`, `return_3d`, `return_5d`, `return_10d`)
VALUES ('EXTRACT_NEWS_LOCAL_600519', '600519', CURDATE(), 0.003000, 0.008500, 0.012000, 0.021000)
ON DUPLICATE KEY UPDATE `return_5d` = VALUES(`return_5d`), `return_10d` = VALUES(`return_10d`);
