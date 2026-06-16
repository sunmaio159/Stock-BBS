-- V23: 自选股监控中心
-- 用户自选股表
CREATE TABLE IF NOT EXISTS `user_watchlist` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(100) DEFAULT NULL COMMENT '股票名称',
  `group_name` varchar(50) DEFAULT '默认' COMMENT '分组名称',
  `sort_order` int DEFAULT 0 COMMENT '排序序号',
  `price_alert_high` decimal(10,2) DEFAULT NULL COMMENT '价格上限提醒',
  `price_alert_low` decimal(10,2) DEFAULT NULL COMMENT '价格下限提醒',
  `sentiment_alert` tinyint DEFAULT 1 COMMENT '是否开启舆情异动提醒：1开启 0关闭',
  `sentiment_threshold` decimal(5,2) DEFAULT 20.00 COMMENT '舆情变动阈值（百分比）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_stock` (`user_id`, `stock_code`),
  KEY `idx_user_group` (`user_id`, `group_name`),
  KEY `idx_stock_code` (`stock_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户自选股表';

-- 自选股价格快照表（用于异动检测）
CREATE TABLE IF NOT EXISTS `watchlist_price_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `current_price` decimal(10,2) DEFAULT NULL COMMENT '当前价格',
  `change_pct` decimal(8,4) DEFAULT NULL COMMENT '涨跌幅（%）',
  `volume` bigint DEFAULT NULL COMMENT '成交量',
  `amount` decimal(18,2) DEFAULT NULL COMMENT '成交额',
  `snapshot_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '快照时间',
  PRIMARY KEY (`id`),
  KEY `idx_stock_time` (`stock_code`, `snapshot_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自选股价格快照表';

-- 自选股提醒日志表
CREATE TABLE IF NOT EXISTS `watchlist_alert_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `alert_type` varchar(50) NOT NULL COMMENT '提醒类型：PRICE_HIGH/PRICE_LOW/SENTIMENT_CHANGE',
  `alert_message` varchar(500) DEFAULT NULL COMMENT '提醒内容',
  `is_read` tinyint DEFAULT 0 COMMENT '是否已读：0未读 1已读',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`, `is_read`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自选股提醒日志表';
