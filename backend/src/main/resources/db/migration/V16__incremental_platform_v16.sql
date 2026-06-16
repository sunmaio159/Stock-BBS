-- Stock-BBS platform upgrade v16
-- Adds real data source routing, health metrics, field mapping, rate-limit config, and failover events.

CREATE TABLE IF NOT EXISTS `source_field_mapping` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `source_code` varchar(80) NOT NULL COMMENT '数据源编码',
  `business_type` varchar(60) NOT NULL COMMENT '业务类型',
  `external_field` varchar(120) NOT NULL COMMENT '外部字段',
  `standard_field` varchar(120) NOT NULL COMMENT '标准字段',
  `field_type` varchar(40) DEFAULT 'STRING' COMMENT '字段类型',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_field_mapping` (`source_code`, `business_type`, `external_field`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='外部字段标准映射表';

CREATE TABLE IF NOT EXISTS `source_health_metric` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `source_code` varchar(80) NOT NULL COMMENT '数据源编码',
  `metric_time` datetime NOT NULL COMMENT '统计时间',
  `success_count` int DEFAULT 0 COMMENT '成功次数',
  `fail_count` int DEFAULT 0 COMMENT '失败次数',
  `avg_duration_ms` bigint DEFAULT 0 COMMENT '平均耗时',
  `health_score` decimal(10,4) DEFAULT 100 COMMENT '健康评分',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_health_metric` (`source_code`, `metric_time`),
  KEY `idx_source_health_source_time` (`source_code`, `metric_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据源健康指标表';

CREATE TABLE IF NOT EXISTS `source_failover_event` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `business_type` varchar(60) NOT NULL COMMENT '业务类型',
  `primary_source` varchar(80) NOT NULL COMMENT '主源',
  `backup_source` varchar(80) NOT NULL COMMENT '备源',
  `target_code` varchar(40) DEFAULT NULL COMMENT '目标代码',
  `fail_reason` varchar(1000) DEFAULT NULL COMMENT '失败原因',
  `switch_status` varchar(20) DEFAULT 'SUCCESS' COMMENT '切换状态',
  `event_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '切换时间',
  PRIMARY KEY (`id`),
  KEY `idx_source_failover_time` (`business_type`, `event_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据源切换事件表';

CREATE TABLE IF NOT EXISTS `source_rate_limit_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `source_code` varchar(80) NOT NULL COMMENT '数据源编码',
  `qps_limit` int DEFAULT 3 COMMENT '每秒请求上限',
  `daily_limit` int DEFAULT 10000 COMMENT '每日请求上限',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_rate_limit` (`source_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据源限流配置表';

INSERT INTO `data_source_config` (`source_code`, `source_name`, `source_type`, `base_url`, `priority`, `enabled`, `last_status`, `remark`)
VALUES
  ('sina_quote', '新浪实时行情', 'MARKET', 'https://hq.sinajs.cn', 10, 1, 'READY', '实时行情主源'),
  ('eastmoney_quote', '东方财富 push2 行情', 'MARKET', 'https://push2.eastmoney.com', 20, 1, 'READY', '实时行情备用源')
ON DUPLICATE KEY UPDATE `source_name` = VALUES(`source_name`), `source_type` = VALUES(`source_type`), `priority` = VALUES(`priority`), `enabled` = VALUES(`enabled`), `last_status` = VALUES(`last_status`), `remark` = VALUES(`remark`);

INSERT INTO `data_source_failover` (`business_type`, `primary_source`, `backup_source`, `fail_threshold`, `enabled`)
VALUES ('MARKET_QUOTE', 'sina_quote', 'eastmoney_quote', 3, 1)
ON DUPLICATE KEY UPDATE `primary_source` = VALUES(`primary_source`), `backup_source` = VALUES(`backup_source`), `fail_threshold` = VALUES(`fail_threshold`), `enabled` = VALUES(`enabled`);

INSERT INTO `source_field_mapping` (`source_code`, `business_type`, `external_field`, `standard_field`, `field_type`)
VALUES
  ('sina_quote', 'MARKET_QUOTE', 'name', 'stockName', 'STRING'),
  ('sina_quote', 'MARKET_QUOTE', 'price', 'price', 'DECIMAL'),
  ('eastmoney_quote', 'MARKET_QUOTE', 'f12', 'stockCode', 'STRING'),
  ('eastmoney_quote', 'MARKET_QUOTE', 'f14', 'stockName', 'STRING'),
  ('eastmoney_quote', 'MARKET_QUOTE', 'f2', 'price', 'DECIMAL'),
  ('eastmoney_quote', 'MARKET_QUOTE', 'f3', 'changePct', 'DECIMAL')
ON DUPLICATE KEY UPDATE `standard_field` = VALUES(`standard_field`), `field_type` = VALUES(`field_type`), `enabled` = 1;

INSERT INTO `source_rate_limit_config` (`source_code`, `qps_limit`, `daily_limit`, `enabled`)
VALUES
  ('sina_quote', 3, 20000, 1),
  ('eastmoney_quote', 3, 20000, 1)
ON DUPLICATE KEY UPDATE `qps_limit` = VALUES(`qps_limit`), `daily_limit` = VALUES(`daily_limit`), `enabled` = VALUES(`enabled`);
