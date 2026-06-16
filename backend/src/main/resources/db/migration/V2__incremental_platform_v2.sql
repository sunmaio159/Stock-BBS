-- Stock-BBS platform upgrade v2
-- Adds P0 stock master, watchlist, market data and collect task tables.

CREATE TABLE IF NOT EXISTS `stock_master` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(80) NOT NULL COMMENT '股票名称',
  `market` varchar(20) DEFAULT 'A_SHARE' COMMENT '市场：A_SHARE/HK/US',
  `exchange` varchar(20) DEFAULT NULL COMMENT '交易所：SH/SZ/BJ',
  `industry` varchar(80) DEFAULT NULL COMMENT '行业',
  `status` varchar(20) DEFAULT 'NORMAL' COMMENT '状态：NORMAL/SUSPENDED/DELISTED',
  `listed_date` date DEFAULT NULL COMMENT '上市日期',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stock_master_code` (`stock_code`),
  KEY `idx_stock_master_name` (`stock_name`),
  KEY `idx_stock_master_industry` (`industry`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='股票主数据表';

CREATE TABLE IF NOT EXISTS `stock_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `tag_name` varchar(80) NOT NULL COMMENT '标签名称',
  `tag_type` varchar(40) DEFAULT 'CUSTOM' COMMENT '标签类型',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stock_tag` (`stock_code`, `tag_name`, `tag_type`),
  KEY `idx_stock_tag_name` (`tag_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='股票标签表';

CREATE TABLE IF NOT EXISTS `watchlist_group` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `group_name` varchar(80) NOT NULL COMMENT '分组名称',
  `sort_order` int DEFAULT 0 COMMENT '排序',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_watchlist_group_name` (`group_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自选分组表';

CREATE TABLE IF NOT EXISTS `watchlist_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `group_id` bigint NOT NULL COMMENT '分组 ID',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `sort_order` int DEFAULT 0 COMMENT '排序',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_watchlist_item` (`group_id`, `stock_code`),
  KEY `idx_watchlist_item_code` (`stock_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自选明细表';

CREATE TABLE IF NOT EXISTS `market_quote_realtime` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(80) DEFAULT NULL COMMENT '股票名称',
  `price` decimal(18,4) DEFAULT NULL COMMENT '最新价',
  `change_amount` decimal(18,4) DEFAULT NULL COMMENT '涨跌额',
  `change_pct` decimal(10,4) DEFAULT NULL COMMENT '涨跌幅百分比',
  `turnover` decimal(10,4) DEFAULT NULL COMMENT '换手率百分比',
  `volume` bigint DEFAULT NULL COMMENT '成交量',
  `amount` decimal(20,2) DEFAULT NULL COMMENT '成交额',
  `quote_time` datetime NOT NULL COMMENT '行情时间',
  `source_type` varchar(40) DEFAULT 'EASTMONEY' COMMENT '数据源',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_market_quote_code_time` (`stock_code`, `quote_time`),
  KEY `idx_market_quote_time` (`quote_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实时行情快照表';

CREATE TABLE IF NOT EXISTS `market_kline_day` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `trade_date` date NOT NULL COMMENT '交易日期',
  `open` decimal(18,4) DEFAULT NULL COMMENT '开盘价',
  `high` decimal(18,4) DEFAULT NULL COMMENT '最高价',
  `low` decimal(18,4) DEFAULT NULL COMMENT '最低价',
  `close` decimal(18,4) DEFAULT NULL COMMENT '收盘价',
  `volume` bigint DEFAULT NULL COMMENT '成交量',
  `amount` decimal(20,2) DEFAULT NULL COMMENT '成交额',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_market_kline_day` (`stock_code`, `trade_date`),
  KEY `idx_market_kline_date` (`trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='日 K 行情表';

CREATE TABLE IF NOT EXISTS `collect_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_name` varchar(100) NOT NULL COMMENT '任务名称',
  `source_type` varchar(40) NOT NULL COMMENT '数据源类型',
  `task_type` varchar(40) NOT NULL COMMENT '任务类型',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `cron_expr` varchar(80) DEFAULT NULL COMMENT 'Cron 表达式',
  `remark` varchar(300) DEFAULT NULL COMMENT '说明',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_collect_task_name` (`task_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采集任务定义表';

CREATE TABLE IF NOT EXISTS `collect_task_run` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_id` bigint NOT NULL COMMENT '任务 ID',
  `status` varchar(20) NOT NULL COMMENT '状态：RUNNING/SUCCESS/FAILED/EMPTY',
  `target_code` varchar(20) DEFAULT NULL COMMENT '目标股票代码',
  `start_time` datetime NOT NULL COMMENT '开始时间',
  `end_time` datetime DEFAULT NULL COMMENT '结束时间',
  `duration_ms` bigint DEFAULT NULL COMMENT '耗时毫秒',
  `success_count` int DEFAULT 0 COMMENT '成功数量',
  `error_message` varchar(1000) DEFAULT NULL COMMENT '错误信息',
  PRIMARY KEY (`id`),
  KEY `idx_collect_task_run_task_time` (`task_id`, `start_time`),
  KEY `idx_collect_task_run_status` (`status`, `start_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采集任务运行记录表';

CREATE TABLE IF NOT EXISTS `data_source_status` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `source_type` varchar(40) NOT NULL COMMENT '数据源类型',
  `status` varchar(20) NOT NULL DEFAULT 'UNKNOWN' COMMENT '状态：UP/DOWN/UNKNOWN',
  `success_rate` decimal(8,4) DEFAULT NULL COMMENT '最近成功率',
  `last_success_time` datetime DEFAULT NULL COMMENT '最近成功时间',
  `last_error_time` datetime DEFAULT NULL COMMENT '最近失败时间',
  `last_error_message` varchar(1000) DEFAULT NULL COMMENT '最近失败原因',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_data_source_status` (`source_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据源健康状态表';

INSERT INTO `watchlist_group` (`group_name`, `sort_order`)
VALUES ('默认自选', 0)
ON DUPLICATE KEY UPDATE `sort_order` = VALUES(`sort_order`);

INSERT INTO `collect_task` (`task_name`, `source_type`, `task_type`, `enabled`, `cron_expr`, `remark`)
VALUES
  ('东方财富实时行情采集', 'EASTMONEY', 'MARKET_QUOTE', 1, NULL, '手动或定时采集 A 股实时行情快照'),
  ('东方财富日K采集', 'EASTMONEY', 'MARKET_KLINE_DAY', 1, NULL, '手动或定时采集 A 股日 K 数据')
ON DUPLICATE KEY UPDATE `source_type` = VALUES(`source_type`), `task_type` = VALUES(`task_type`), `enabled` = VALUES(`enabled`), `remark` = VALUES(`remark`);

INSERT INTO `data_source_status` (`source_type`, `status`)
VALUES ('EASTMONEY', 'UNKNOWN')
ON DUPLICATE KEY UPDATE `source_type` = VALUES(`source_type`);
