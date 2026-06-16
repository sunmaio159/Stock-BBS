-- Stock-BBS platform upgrade v17
-- Adds market, finance, and capital warehouse tables for durable research data.

CREATE TABLE IF NOT EXISTS `market_kline_minute` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `kline_time` datetime NOT NULL COMMENT 'K线时间',
  `period_type` varchar(10) NOT NULL COMMENT '周期：1m/5m/15m/30m/60m',
  `open` decimal(18,4) DEFAULT NULL,
  `close` decimal(18,4) DEFAULT NULL,
  `high` decimal(18,4) DEFAULT NULL,
  `low` decimal(18,4) DEFAULT NULL,
  `volume` bigint DEFAULT NULL,
  `amount` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_market_kline_minute` (`stock_code`, `kline_time`, `period_type`),
  KEY `idx_market_kline_minute_code_time` (`stock_code`, `kline_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分钟K线表';

CREATE TABLE IF NOT EXISTS `market_index_quote` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `index_code` varchar(20) NOT NULL,
  `index_name` varchar(80) DEFAULT NULL,
  `quote_time` datetime NOT NULL,
  `price` decimal(18,4) DEFAULT NULL,
  `change_pct` decimal(10,4) DEFAULT NULL,
  `amount` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_market_index_quote` (`index_code`, `quote_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='指数行情表';

CREATE TABLE IF NOT EXISTS `market_breadth_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `trade_date` date NOT NULL,
  `up_count` int DEFAULT 0,
  `down_count` int DEFAULT 0,
  `limit_up_count` int DEFAULT 0,
  `limit_down_count` int DEFAULT 0,
  `broken_limit_up_count` int DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_market_breadth_date` (`trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='市场宽度日表';

CREATE TABLE IF NOT EXISTS `stock_adjust_factor` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `forward_factor` decimal(18,8) DEFAULT NULL,
  `backward_factor` decimal(18,8) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stock_adjust_factor` (`stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='复权因子表';

CREATE TABLE IF NOT EXISTS `market_data_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `snapshot_code` varchar(80) NOT NULL,
  `snapshot_type` varchar(40) NOT NULL,
  `snapshot_json` json DEFAULT NULL,
  `snapshot_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_market_data_snapshot` (`snapshot_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='市场快照表';

CREATE TABLE IF NOT EXISTS `finance_balance_sheet` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `report_date` date NOT NULL,
  `total_assets` decimal(20,2) DEFAULT NULL,
  `total_liability` decimal(20,2) DEFAULT NULL,
  `shareholder_equity` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_finance_balance_sheet` (`stock_code`, `report_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资产负债表';

CREATE TABLE IF NOT EXISTS `finance_income_statement` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `report_date` date NOT NULL,
  `revenue` decimal(20,2) DEFAULT NULL,
  `operating_profit` decimal(20,2) DEFAULT NULL,
  `net_profit` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_finance_income_statement` (`stock_code`, `report_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='利润表';

CREATE TABLE IF NOT EXISTS `finance_cash_flow` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `report_date` date NOT NULL,
  `operating_cash_flow` decimal(20,2) DEFAULT NULL,
  `investing_cash_flow` decimal(20,2) DEFAULT NULL,
  `financing_cash_flow` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_finance_cash_flow` (`stock_code`, `report_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='现金流量表';

CREATE TABLE IF NOT EXISTS `finance_core_indicator` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `report_date` date NOT NULL,
  `roe` decimal(10,4) DEFAULT NULL,
  `roa` decimal(10,4) DEFAULT NULL,
  `gross_margin` decimal(10,4) DEFAULT NULL,
  `net_margin` decimal(10,4) DEFAULT NULL,
  `debt_ratio` decimal(10,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_finance_core_indicator` (`stock_code`, `report_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='核心财务指标表';

CREATE TABLE IF NOT EXISTS `finance_valuation_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `pe` decimal(10,4) DEFAULT NULL,
  `pb` decimal(10,4) DEFAULT NULL,
  `ps` decimal(10,4) DEFAULT NULL,
  `dividend_yield` decimal(10,4) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_finance_valuation_daily` (`stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='每日估值表';

CREATE TABLE IF NOT EXISTS `capital_flow_intraday` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `flow_time` datetime NOT NULL,
  `main_net_inflow` decimal(20,2) DEFAULT NULL,
  `super_large_net_inflow` decimal(20,2) DEFAULT NULL,
  `large_net_inflow` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_capital_flow_intraday` (`stock_code`, `flow_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='盘中资金流表';

CREATE TABLE IF NOT EXISTS `northbound_hold_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `hold_amount` decimal(20,2) DEFAULT NULL,
  `change_amount` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_northbound_hold_daily` (`stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='北向持仓日表';

CREATE TABLE IF NOT EXISTS `margin_trading_daily` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `margin_balance` decimal(20,2) DEFAULT NULL,
  `short_balance` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_margin_trading_daily` (`stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='融资融券日表';

CREATE TABLE IF NOT EXISTS `lhb_seat_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `stock_code` varchar(20) NOT NULL,
  `trade_date` date NOT NULL,
  `seat_name` varchar(200) NOT NULL,
  `buy_amount` decimal(20,2) DEFAULT NULL,
  `sell_amount` decimal(20,2) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_lhb_seat_code_date` (`stock_code`, `trade_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='龙虎榜席位明细表';

INSERT INTO `finance_balance_sheet` (`stock_code`, `report_date`, `total_assets`, `total_liability`, `shareholder_equity`)
VALUES ('600519', '2026-03-31', 310000000000.00, 64000000000.00, 246000000000.00)
ON DUPLICATE KEY UPDATE `total_assets` = VALUES(`total_assets`);

INSERT INTO `finance_income_statement` (`stock_code`, `report_date`, `revenue`, `operating_profit`, `net_profit`)
VALUES ('600519', '2026-03-31', 46485000000.00, 31200000000.00, 24065000000.00)
ON DUPLICATE KEY UPDATE `revenue` = VALUES(`revenue`), `net_profit` = VALUES(`net_profit`);

INSERT INTO `finance_cash_flow` (`stock_code`, `report_date`, `operating_cash_flow`, `investing_cash_flow`, `financing_cash_flow`)
VALUES ('600519', '2026-03-31', 22000000000.00, -1800000000.00, -5200000000.00)
ON DUPLICATE KEY UPDATE `operating_cash_flow` = VALUES(`operating_cash_flow`);

INSERT INTO `finance_core_indicator` (`stock_code`, `report_date`, `roe`, `roa`, `gross_margin`, `net_margin`, `debt_ratio`)
VALUES ('600519', '2026-03-31', 9.8200, 7.7500, 91.2400, 51.7700, 20.6500)
ON DUPLICATE KEY UPDATE `roe` = VALUES(`roe`), `gross_margin` = VALUES(`gross_margin`);

INSERT INTO `finance_valuation_daily` (`stock_code`, `trade_date`, `pe`, `pb`, `ps`, `dividend_yield`)
VALUES ('600519', CURDATE(), 24.8000, 8.9000, 12.3000, 2.1200)
ON DUPLICATE KEY UPDATE `pe` = VALUES(`pe`), `pb` = VALUES(`pb`);

INSERT INTO `northbound_hold_daily` (`stock_code`, `trade_date`, `hold_amount`, `change_amount`)
VALUES ('600519', CURDATE(), 18450000000.00, 120000000.00)
ON DUPLICATE KEY UPDATE `hold_amount` = VALUES(`hold_amount`), `change_amount` = VALUES(`change_amount`);

INSERT INTO `margin_trading_daily` (`stock_code`, `trade_date`, `margin_balance`, `short_balance`)
VALUES ('600519', CURDATE(), 9250000000.00, 82000000.00)
ON DUPLICATE KEY UPDATE `margin_balance` = VALUES(`margin_balance`);

INSERT INTO `market_breadth_daily` (`trade_date`, `up_count`, `down_count`, `limit_up_count`, `limit_down_count`, `broken_limit_up_count`)
VALUES (CURDATE(), 2850, 2050, 52, 8, 19)
ON DUPLICATE KEY UPDATE `up_count` = VALUES(`up_count`), `down_count` = VALUES(`down_count`);
