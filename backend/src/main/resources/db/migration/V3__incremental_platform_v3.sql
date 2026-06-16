-- Stock-BBS platform upgrade v3
-- Adds P1 factor definitions, daily factor values and stock score table.

CREATE TABLE IF NOT EXISTS `factor_definition` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `factor_code` varchar(60) NOT NULL COMMENT '因子编码',
  `factor_name` varchar(100) NOT NULL COMMENT '因子名称',
  `factor_group` varchar(40) DEFAULT 'TECHNICAL' COMMENT '因子分组',
  `unit` varchar(20) DEFAULT NULL COMMENT '单位',
  `period` varchar(20) DEFAULT 'DAILY' COMMENT '周期',
  `description` varchar(500) DEFAULT NULL COMMENT '说明',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_definition_code` (`factor_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='因子定义表';

CREATE TABLE IF NOT EXISTS `factor_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `trade_date` date NOT NULL COMMENT '交易日期',
  `close_price` decimal(18,4) DEFAULT NULL COMMENT '收盘价',
  `change_pct` decimal(10,4) DEFAULT NULL COMMENT '日涨跌幅',
  `ma5` decimal(18,4) DEFAULT NULL COMMENT '5日均线',
  `ma10` decimal(18,4) DEFAULT NULL COMMENT '10日均线',
  `ma20` decimal(18,4) DEFAULT NULL COMMENT '20日均线',
  `volume_ratio` decimal(12,4) DEFAULT NULL COMMENT '成交量相对20日均量',
  `turnover` decimal(10,4) DEFAULT NULL COMMENT '换手率',
  `amount` decimal(20,2) DEFAULT NULL COMMENT '成交额',
  `volatility20` decimal(12,4) DEFAULT NULL COMMENT '20日价格区间波动率',
  `trend_score` decimal(10,4) DEFAULT NULL COMMENT '趋势分',
  `heat_score` decimal(10,4) DEFAULT NULL COMMENT '热度分',
  `risk_score` decimal(10,4) DEFAULT NULL COMMENT '风险分',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_factor_daily` (`stock_code`, `trade_date`),
  KEY `idx_factor_daily_date_score` (`trade_date`, `trend_score`),
  KEY `idx_factor_daily_change` (`trade_date`, `change_pct`),
  KEY `idx_factor_daily_amount` (`trade_date`, `amount`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每日因子宽表';

CREATE TABLE IF NOT EXISTS `stock_score_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `trade_date` date NOT NULL COMMENT '交易日期',
  `trend_score` decimal(10,4) DEFAULT NULL COMMENT '趋势分',
  `heat_score` decimal(10,4) DEFAULT NULL COMMENT '热度分',
  `risk_score` decimal(10,4) DEFAULT NULL COMMENT '风险分',
  `total_score` decimal(10,4) DEFAULT NULL COMMENT '综合分',
  `score_reason` varchar(500) DEFAULT NULL COMMENT '评分原因',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stock_score_daily` (`stock_code`, `trade_date`),
  KEY `idx_stock_score_date_total` (`trade_date`, `total_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个股每日综合评分表';

INSERT INTO `factor_definition` (`factor_code`, `factor_name`, `factor_group`, `unit`, `period`, `description`)
VALUES
  ('change_pct', '日涨跌幅', 'MARKET', '%', 'DAILY', '日收盘价相对前一交易日收盘价涨跌幅'),
  ('ma5', 'MA5', 'TECHNICAL', 'price', 'DAILY', '5日收盘价均线'),
  ('ma10', 'MA10', 'TECHNICAL', 'price', 'DAILY', '10日收盘价均线'),
  ('ma20', 'MA20', 'TECHNICAL', 'price', 'DAILY', '20日收盘价均线'),
  ('volume_ratio', '量比', 'VOLUME', 'ratio', 'DAILY', '当日成交量相对20日均量'),
  ('volatility20', '20日波动率', 'RISK', '%', 'DAILY', '20日最高最低区间相对最新收盘价'),
  ('total_score', '综合评分', 'SCORE', 'score', 'DAILY', '趋势、热度、风险合成评分')
ON DUPLICATE KEY UPDATE
  `factor_name` = VALUES(`factor_name`),
  `factor_group` = VALUES(`factor_group`),
  `unit` = VALUES(`unit`),
  `period` = VALUES(`period`),
  `description` = VALUES(`description`);

INSERT INTO `collect_task` (`task_name`, `source_type`, `task_type`, `enabled`, `cron_expr`, `remark`)
VALUES ('每日技术因子计算', 'LOCAL', 'FACTOR_DAILY', 1, NULL, '基于日K和实时行情计算技术因子与综合评分')
ON DUPLICATE KEY UPDATE `source_type` = VALUES(`source_type`), `task_type` = VALUES(`task_type`), `enabled` = VALUES(`enabled`), `remark` = VALUES(`remark`);
