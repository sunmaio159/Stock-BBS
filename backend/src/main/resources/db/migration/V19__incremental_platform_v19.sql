-- Stock-BBS platform upgrade v19
-- Adds Agent production chain, delivery logs, report feedback, and knowledge/RAG audit tables.

CREATE TABLE IF NOT EXISTS `agent_schedule` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `task_code` varchar(80) NOT NULL,
  `schedule_cron` varchar(80) DEFAULT NULL,
  `enabled` tinyint DEFAULT 1,
  `next_run_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_schedule_task` (`task_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 调度配置表';

CREATE TABLE IF NOT EXISTS `agent_context_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `snapshot_code` varchar(120) NOT NULL,
  `task_code` varchar(80) DEFAULT NULL,
  `target_code` varchar(20) DEFAULT NULL,
  `context_json` json DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_context_snapshot` (`snapshot_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Agent 上下文快照表';

CREATE TABLE IF NOT EXISTS `agent_llm_call_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_code` varchar(120) DEFAULT NULL,
  `model_name` varchar(120) DEFAULT 'local-template',
  `prompt_tokens` int DEFAULT 0,
  `output_tokens` int DEFAULT 0,
  `call_status` varchar(20) DEFAULT 'SUCCESS',
  `message` varchar(1000) DEFAULT NULL,
  `call_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_llm_report` (`report_code`, `call_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='LLM 调用日志表';

CREATE TABLE IF NOT EXISTS `agent_report_render_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_code` varchar(120) NOT NULL,
  `render_type` varchar(40) NOT NULL,
  `asset_path` varchar(500) DEFAULT NULL,
  `render_status` varchar(20) DEFAULT 'SUCCESS',
  `message` varchar(1000) DEFAULT NULL,
  `render_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_render_report` (`report_code`, `render_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报告渲染日志表';

CREATE TABLE IF NOT EXISTS `agent_delivery_channel` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `channel_code` varchar(80) NOT NULL,
  `channel_name` varchar(120) NOT NULL,
  `channel_type` varchar(40) DEFAULT 'WEBHOOK',
  `enabled` tinyint DEFAULT 1,
  `config_masked` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_agent_delivery_channel` (`channel_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报告推送渠道配置表';

CREATE TABLE IF NOT EXISTS `agent_delivery_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_code` varchar(120) DEFAULT NULL,
  `channel_code` varchar(80) NOT NULL,
  `delivery_status` varchar(20) DEFAULT 'PENDING',
  `retry_count` int DEFAULT 0,
  `message` varchar(1000) DEFAULT NULL,
  `delivery_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_delivery_report` (`report_code`, `delivery_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报告推送执行日志表';

CREATE TABLE IF NOT EXISTS `agent_report_feedback` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `report_code` varchar(120) NOT NULL,
  `quality_score` decimal(10,4) DEFAULT NULL,
  `feedback_text` varchar(1000) DEFAULT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_agent_feedback_report` (`report_code`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报告质量反馈表';

CREATE TABLE IF NOT EXISTS `search_document_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `doc_code` varchar(120) NOT NULL,
  `tag_type` varchar(40) NOT NULL,
  `tag_value` varchar(120) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_search_document_tag` (`doc_code`, `tag_type`, `tag_value`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='搜索文档标签表';

CREATE TABLE IF NOT EXISTS `search_click_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `doc_code` varchar(120) NOT NULL,
  `keyword` varchar(120) DEFAULT NULL,
  `username` varchar(80) DEFAULT NULL,
  `click_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_search_click_doc` (`doc_code`, `click_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='搜索点击日志表';

CREATE TABLE IF NOT EXISTS `knowledge_embedding` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `chunk_code` varchar(120) NOT NULL,
  `embedding_status` varchar(20) DEFAULT 'PENDING',
  `vector_ref` varchar(300) DEFAULT NULL,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_knowledge_embedding` (`chunk_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库向量索引状态表';

CREATE TABLE IF NOT EXISTS `rag_answer_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `question` varchar(1000) NOT NULL,
  `answer_summary` varchar(1000) DEFAULT NULL,
  `result_count` int DEFAULT 0,
  `answer_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='RAG 回答日志表';

CREATE TABLE IF NOT EXISTS `rag_citation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `answer_id` bigint DEFAULT NULL,
  `doc_code` varchar(120) NOT NULL,
  `chunk_code` varchar(120) DEFAULT NULL,
  `citation_text` varchar(1000) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_rag_citation_answer` (`answer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='RAG 引用来源表';

INSERT INTO `agent_delivery_channel` (`channel_code`, `channel_name`, `channel_type`, `enabled`, `config_masked`)
VALUES ('WECHAT_LOCAL', '本地微信/企微 Webhook', 'WEBHOOK', 1, '****')
ON DUPLICATE KEY UPDATE `channel_name` = VALUES(`channel_name`), `enabled` = VALUES(`enabled`);

INSERT INTO `agent_schedule` (`task_code`, `schedule_cron`, `enabled`)
SELECT `task_code`, `schedule_cron`, `enabled` FROM `agent_task`
ON DUPLICATE KEY UPDATE `schedule_cron` = VALUES(`schedule_cron`), `enabled` = VALUES(`enabled`);

INSERT INTO `search_document_tag` (`doc_code`, `tag_type`, `tag_value`)
VALUES ('DOC_NEWS_LOCAL_600519', 'STOCK', '600519'), ('DOC_NEWS_LOCAL_600519', 'KEYWORD', '贵州茅台')
ON DUPLICATE KEY UPDATE `tag_value` = VALUES(`tag_value`);

INSERT INTO `knowledge_embedding` (`chunk_code`, `embedding_status`, `vector_ref`)
VALUES ('CHUNK_NEWS_LOCAL_600519_1', 'LOCAL_READY', 'mysql-fulltext-placeholder')
ON DUPLICATE KEY UPDATE `embedding_status` = VALUES(`embedding_status`), `vector_ref` = VALUES(`vector_ref`);
