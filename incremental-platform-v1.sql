-- Stock-BBS platform upgrade v1
-- Adds SQL migration tracking and platform alert events.

CREATE TABLE IF NOT EXISTS `schema_migration_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `script_name` varchar(120) NOT NULL COMMENT '脚本名称',
  `checksum` varchar(64) NOT NULL COMMENT '脚本 SHA-256 校验值',
  `executed_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '执行时间',
  `success` tinyint DEFAULT 1 COMMENT '是否成功：1成功 0失败',
  `message` varchar(500) DEFAULT NULL COMMENT '执行信息',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_script_name` (`script_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据库增量脚本执行记录表';

CREATE TABLE IF NOT EXISTS `alert_event` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(50) DEFAULT NULL COMMENT '股票名称',
  `alert_type` varchar(50) NOT NULL COMMENT '告警类型',
  `severity` varchar(20) NOT NULL DEFAULT 'INFO' COMMENT '严重级别：INFO/WARN/CRITICAL',
  `title` varchar(200) NOT NULL COMMENT '告警标题',
  `message` varchar(1000) DEFAULT NULL COMMENT '告警说明',
  `metric_value` double DEFAULT NULL COMMENT '触发指标值',
  `threshold_value` double DEFAULT NULL COMMENT '阈值',
  `status` varchar(20) NOT NULL DEFAULT 'OPEN' COMMENT '状态：OPEN/CLOSED',
  `trigger_count` int DEFAULT 1 COMMENT '触发次数',
  `first_trigger_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '首次触发时间',
  `last_trigger_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '最近触发时间',
  `close_time` datetime DEFAULT NULL COMMENT '关闭时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alert_open_daily` (`stock_code`, `alert_type`, `status`, `first_trigger_time`),
  KEY `idx_alert_status_time` (`status`, `last_trigger_time`),
  KEY `idx_alert_stock_time` (`stock_code`, `last_trigger_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台告警事件表';

-- If your MySQL version does not support ADD COLUMN IF NOT EXISTS, run the ALTER manually only when the column is absent.
ALTER TABLE `guba_post`
  ADD COLUMN IF NOT EXISTS `post_source` varchar(50) DEFAULT 'LATEST_POST' COMMENT '帖子来源维度：LATEST_POST/LATEST_REPLY' AFTER `is_top`;

CREATE INDEX `idx_guba_post_stock_publish` ON `guba_post` (`stock_code`, `publish_time`);
CREATE INDEX `idx_guba_post_stock_collect` ON `guba_post` (`stock_code`, `collect_time`);
CREATE INDEX `idx_guba_comment_stock_publish` ON `guba_comment` (`stock_code`, `publish_time`);
CREATE INDEX `idx_sentiments_stock_update_label` ON `sentiments` (`stock_code`, `update_time`, `label`);
CREATE INDEX `idx_collect_log_stock_time_status` ON `sys_collect_log` (`stock_code`, `collect_time`, `collect_status`);
