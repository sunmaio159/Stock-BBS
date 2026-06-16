-- Stock-BBS platform upgrade v11
-- Adds execution log tables for backfill and backup foundation operations.

CREATE TABLE IF NOT EXISTS `data_backfill_run_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_code` varchar(80) NOT NULL COMMENT '补数任务编码',
  `status` varchar(20) NOT NULL COMMENT '运行状态：RUNNING/FINISHED/FAILED',
  `message` varchar(1000) DEFAULT NULL COMMENT '运行信息',
  `run_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '运行时间',
  PRIMARY KEY (`id`),
  KEY `idx_backfill_run_task` (`task_code`, `run_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='补数任务运行日志表';

CREATE TABLE IF NOT EXISTS `data_backup_execution_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `backup_code` varchar(80) NOT NULL COMMENT '备份编码',
  `command_text` varchar(1000) DEFAULT NULL COMMENT '实际适配后的备份命令',
  `status` varchar(20) NOT NULL COMMENT '执行状态：RECORDED/EXECUTED/FAILED',
  `message` varchar(1000) DEFAULT NULL COMMENT '执行信息',
  `run_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '执行时间',
  PRIMARY KEY (`id`),
  KEY `idx_backup_execution_code` (`backup_code`, `run_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='备份命令执行日志表';
