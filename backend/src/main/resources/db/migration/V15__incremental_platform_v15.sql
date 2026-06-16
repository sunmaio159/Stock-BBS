-- Stock-BBS platform upgrade v15
-- Adds real local auth credentials, sessions, permissions, unified operation audit, and security events.

CREATE TABLE IF NOT EXISTS `sys_user_credential` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(80) NOT NULL COMMENT '用户名',
  `password_hash` varchar(128) NOT NULL COMMENT '密码哈希',
  `password_salt` varchar(64) NOT NULL COMMENT '密码盐',
  `fail_count` int DEFAULT 0 COMMENT '失败次数',
  `locked_until` datetime DEFAULT NULL COMMENT '锁定截止时间',
  `last_login_time` datetime DEFAULT NULL COMMENT '最近登录时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_credential_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户凭证表';

CREATE TABLE IF NOT EXISTS `sys_user_session` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(80) NOT NULL COMMENT '用户名',
  `access_token` varchar(255) NOT NULL COMMENT '访问令牌',
  `refresh_token` varchar(255) NOT NULL COMMENT '刷新令牌',
  `expires_at` datetime NOT NULL COMMENT '访问令牌过期时间',
  `refresh_expires_at` datetime NOT NULL COMMENT '刷新令牌过期时间',
  `session_status` varchar(20) DEFAULT 'ACTIVE' COMMENT '会话状态',
  `client_ip` varchar(64) DEFAULT NULL COMMENT '登录 IP',
  `user_agent` varchar(255) DEFAULT NULL COMMENT '客户端 UA',
  `logout_time` datetime DEFAULT NULL COMMENT '退出时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_session_access_token` (`access_token`),
  UNIQUE KEY `uk_sys_user_session_refresh_token` (`refresh_token`),
  KEY `idx_sys_user_session_username` (`username`, `session_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户会话表';

CREATE TABLE IF NOT EXISTS `sys_menu_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_code` varchar(80) NOT NULL COMMENT '角色编码',
  `menu_code` varchar(80) NOT NULL COMMENT '菜单编码',
  `menu_name` varchar(120) NOT NULL COMMENT '菜单名称',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_menu_permission` (`role_code`, `menu_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='菜单权限表';

CREATE TABLE IF NOT EXISTS `sys_api_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_code` varchar(80) NOT NULL COMMENT '角色编码',
  `permission_code` varchar(120) NOT NULL COMMENT '权限编码',
  `enabled` tinyint DEFAULT 1 COMMENT '是否启用',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_api_permission` (`role_code`, `permission_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='接口权限表';

CREATE TABLE IF NOT EXISTS `sys_operation_audit` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(80) DEFAULT NULL COMMENT '用户名',
  `operation_type` varchar(80) NOT NULL COMMENT '操作类型',
  `target_type` varchar(80) DEFAULT NULL COMMENT '目标类型',
  `target_id` varchar(80) DEFAULT NULL COMMENT '目标 ID',
  `detail` varchar(1000) DEFAULT NULL COMMENT '详情',
  `result_status` varchar(20) DEFAULT 'SUCCESS' COMMENT '结果状态',
  `audit_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '审计时间',
  PRIMARY KEY (`id`),
  KEY `idx_sys_operation_audit_user_time` (`username`, `audit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统一操作审计表';

CREATE TABLE IF NOT EXISTS `sys_security_event` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(80) DEFAULT NULL COMMENT '用户名',
  `event_type` varchar(80) NOT NULL COMMENT '事件类型',
  `severity` varchar(20) DEFAULT 'INFO' COMMENT '严重级别',
  `message` varchar(1000) DEFAULT NULL COMMENT '事件信息',
  `ip_address` varchar(64) DEFAULT NULL COMMENT '来源 IP',
  `event_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '事件时间',
  PRIMARY KEY (`id`),
  KEY `idx_sys_security_event_time` (`event_time`),
  KEY `idx_sys_security_event_user` (`username`, `event_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='安全事件表';

INSERT INTO `sys_user` (`username`, `display_name`, `role_name`, `status`)
VALUES
  ('admin', '本地管理员', 'ADMIN', 'ACTIVE'),
  ('researcher', '本地研究员', 'RESEARCHER', 'ACTIVE'),
  ('viewer', '只读访客', 'READONLY', 'ACTIVE')
ON DUPLICATE KEY UPDATE `display_name` = VALUES(`display_name`), `role_name` = VALUES(`role_name`), `status` = VALUES(`status`);

INSERT INTO `sys_user_credential` (`username`, `password_hash`, `password_salt`, `fail_count`)
VALUES
  ('admin', SHA2(CONCAT('admin123', ':', 'stockbbs-admin-salt'), 256), 'stockbbs-admin-salt', 0),
  ('researcher', SHA2(CONCAT('research123', ':', 'stockbbs-research-salt'), 256), 'stockbbs-research-salt', 0),
  ('viewer', SHA2(CONCAT('viewer123', ':', 'stockbbs-viewer-salt'), 256), 'stockbbs-viewer-salt', 0)
ON DUPLICATE KEY UPDATE `password_hash` = VALUES(`password_hash`), `password_salt` = VALUES(`password_salt`), `fail_count` = 0, `locked_until` = NULL;

INSERT INTO `sys_menu_permission` (`role_code`, `menu_code`, `menu_name`, `enabled`)
VALUES
  ('ADMIN', 'dashboard', '监控总览', 1),
  ('ADMIN', 'foundation', '平台地基', 1),
  ('ADMIN', 'system', '系统运维', 1),
  ('ADMIN', 'agent', 'Agent 分析', 1),
  ('RESEARCHER', 'dashboard', '监控总览', 1),
  ('RESEARCHER', 'research', '投研中心', 1),
  ('RESEARCHER', 'agent', 'Agent 分析', 1),
  ('READONLY', 'dashboard', '监控总览', 1),
  ('READONLY', 'research', '投研中心', 1)
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`), `enabled` = VALUES(`enabled`);

INSERT INTO `sys_api_permission` (`role_code`, `permission_code`, `enabled`)
VALUES
  ('ADMIN', 'api:admin:manage', 1),
  ('ADMIN', 'api:foundation:manage', 1),
  ('ADMIN', 'api:system:manage', 1),
  ('ADMIN', 'api:agent:run', 1),
  ('RESEARCHER', 'api:research:read', 1),
  ('RESEARCHER', 'api:agent:run', 1),
  ('READONLY', 'api:research:read', 1)
ON DUPLICATE KEY UPDATE `enabled` = VALUES(`enabled`);

INSERT INTO `sys_security_event` (`username`, `event_type`, `severity`, `message`, `ip_address`)
VALUES ('system', 'SECURITY_BASELINE_INIT', 'INFO', 'v15 安全基线初始化完成', '127.0.0.1');
