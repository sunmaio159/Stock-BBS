-- Stock-BBS platform upgrade v20
-- Adds UI navigation and operations capability registry for deploy/ops traceability.

CREATE TABLE IF NOT EXISTS `platform_ui_navigation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `domain_code` varchar(80) NOT NULL,
  `domain_name` varchar(120) NOT NULL,
  `route_path` varchar(160) NOT NULL,
  `route_name` varchar(120) NOT NULL,
  `role_codes` varchar(300) DEFAULT NULL,
  `sort_no` int DEFAULT 100,
  `enabled` tinyint DEFAULT 1,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_ui_navigation` (`route_path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='前端业务域导航配置表';

CREATE TABLE IF NOT EXISTS `platform_ops_capability` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `capability_code` varchar(80) NOT NULL,
  `capability_name` varchar(120) NOT NULL,
  `script_path` varchar(300) DEFAULT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `enabled` tinyint DEFAULT 1,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_ops_capability` (`capability_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台运维能力登记表';

INSERT INTO `platform_ui_navigation` (`domain_code`, `domain_name`, `route_path`, `route_name`, `role_codes`, `sort_no`)
VALUES
  ('DATA_CENTER', '数据中心', '/stocks', '股票池', 'ADMIN,RESEARCHER,READONLY', 10),
  ('DATA_CENTER', '数据中心', '/market', '行情总览', 'ADMIN,RESEARCHER,READONLY', 20),
  ('DATA_CENTER', '数据中心', '/foundation', '平台地基', 'ADMIN', 30),
  ('ANALYSIS_CENTER', '分析中心', '/research', '投研中心', 'ADMIN,RESEARCHER,READONLY', 40),
  ('ANALYSIS_CENTER', '分析中心', '/factors', '指标排行', 'ADMIN,RESEARCHER,READONLY', 50),
  ('STRATEGY_CENTER', '策略中心', '/screener', '选股器', 'ADMIN,RESEARCHER', 60),
  ('AGENT_CENTER', 'Agent中心', '/agent', 'Agent 分析', 'ADMIN,RESEARCHER', 70),
  ('SYSTEM_CENTER', '系统中心', '/system', '系统运维', 'ADMIN', 80),
  ('SYSTEM_CENTER', '系统中心', '/settings', '系统设置', 'ADMIN', 90)
ON DUPLICATE KEY UPDATE `domain_code` = VALUES(`domain_code`), `domain_name` = VALUES(`domain_name`), `role_codes` = VALUES(`role_codes`), `sort_no` = VALUES(`sort_no`), `enabled` = VALUES(`enabled`);

INSERT INTO `platform_ops_capability` (`capability_code`, `capability_name`, `script_path`, `description`)
VALUES
  ('INIT_DB', '初始化数据库', 'scripts/init-db.sh', '创建数据库并导入基础表和初始化数据'),
  ('APPLY_MIGRATIONS', '执行增量迁移', 'scripts/apply-migrations.sh', '启动后端执行配置的增量迁移脚本'),
  ('BACKUP_DB', '备份数据库', 'scripts/backup-db.sh', '导出 MySQL 备份到 backup 目录'),
  ('RESTORE_DB', '恢复数据库', 'scripts/restore-db.sh', '从指定 SQL 文件恢复数据库'),
  ('HEALTH_CHECK', '健康检查', 'scripts/health-check.sh', '检查前端和后端 HTTP 可用性')
ON DUPLICATE KEY UPDATE `script_path` = VALUES(`script_path`), `description` = VALUES(`description`), `enabled` = VALUES(`enabled`);
