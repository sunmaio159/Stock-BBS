CREATE DATABASE IF NOT EXISTS `stock-bbs-db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `stock-bbs-db`;

CREATE TABLE IF NOT EXISTS `sys_stock_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码，如600519',
  `stock_name` varchar(50) NOT NULL COMMENT '股票名称，如贵州茅台',
  `guba_name` varchar(100) NOT NULL COMMENT '股吧名称，如贵州茅台吧',
  `is_monitor` tinyint DEFAULT 1 COMMENT '是否监控：1是 0否',
  `collect_interval` int DEFAULT 60 COMMENT '采集间隔（分钟）',
  `last_collect_time` datetime DEFAULT NULL COMMENT '上次采集时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stock_code` (`stock_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='监控股票配置表';

CREATE TABLE IF NOT EXISTS `guba_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` varchar(50) NOT NULL COMMENT '东方财富用户ID',
  `user_name` varchar(100) DEFAULT NULL COMMENT '用户名',
  `avatar_url` varchar(255) DEFAULT NULL COMMENT '头像地址',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='股吧用户表';

CREATE TABLE IF NOT EXISTS `guba_post` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `post_id` varchar(50) NOT NULL COMMENT '东方财富帖子ID，唯一',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stock_name` varchar(50) NOT NULL COMMENT '股票名称',
  `guba_name` varchar(100) NOT NULL COMMENT '股吧名称',
  `title` varchar(255) NOT NULL COMMENT '帖子标题',
  `content` text COMMENT '帖子内容（清洗后）',
  `author_id` varchar(50) DEFAULT NULL COMMENT '作者ID',
  `author_name` varchar(100) DEFAULT NULL COMMENT '作者名称',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间',
  `read_count` int DEFAULT 0 COMMENT '阅读数',
  `comment_count` int DEFAULT 0 COMMENT '评论数',
  `like_count` int DEFAULT 0 COMMENT '点赞数',
  `is_top` tinyint DEFAULT 0 COMMENT '是否置顶：1是 0否',
  `post_source` varchar(50) DEFAULT 'LATEST_POST' COMMENT '帖子来源维度：LATEST_POST/LATEST_REPLY',
  `collect_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '采集时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_post_id` (`post_id`),
  KEY `idx_stock_collect` (`stock_code`,`collect_time`),
  KEY `idx_publish_time` (`publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='股吧帖子表';

CREATE TABLE IF NOT EXISTS `guba_comment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `comment_id` varchar(50) NOT NULL COMMENT '东方财富评论ID，唯一',
  `post_id` varchar(50) NOT NULL COMMENT '关联帖子ID',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `content` varchar(1000) NOT NULL COMMENT '评论内容（清洗后）',
  `author_id` varchar(50) DEFAULT NULL COMMENT '作者ID',
  `author_name` varchar(100) DEFAULT NULL COMMENT '作者名称',
  `publish_time` datetime DEFAULT NULL COMMENT '评论时间',
  `like_count` int DEFAULT 0 COMMENT '点赞数',
  `sentiment` tinyint DEFAULT 0 COMMENT '情感：1正面 0中性 -1负面',
  `collect_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '采集时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_comment_id` (`comment_id`),
  KEY `idx_post_id` (`post_id`),
  KEY `idx_stock_time` (`stock_code`,`publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='股吧评论表';

CREATE TABLE IF NOT EXISTS `hot_stat` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stat_date` date NOT NULL COMMENT '统计日期',
  `stat_type` tinyint NOT NULL COMMENT '统计类型：1小时级 2天级',
  `read_count_total` int DEFAULT 0 COMMENT '总阅读数',
  `comment_count_total` int DEFAULT 0 COMMENT '总评论数',
  `post_count_total` int DEFAULT 0 COMMENT '新增帖子数',
  `like_count_total` int DEFAULT 0 COMMENT '总点赞数',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_stock_date_type` (`stock_code`,`stat_date`,`stat_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='热度统计表';

CREATE TABLE IF NOT EXISTS `word_cloud` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `stat_date` date NOT NULL COMMENT '统计日期',
  `word` varchar(50) NOT NULL COMMENT '关键词',
  `weight` int NOT NULL COMMENT '词频权重',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_stock_date` (`stock_code`,`stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='词云数据表';

CREATE TABLE IF NOT EXISTS `sys_collect_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) DEFAULT NULL COMMENT '股票代码',
  `collect_status` tinyint NOT NULL COMMENT '采集状态：1成功 0失败',
  `collect_message` varchar(500) DEFAULT NULL COMMENT '失败信息',
  `post_count` int DEFAULT 0 COMMENT '采集帖子数',
  `comment_count` int DEFAULT 0 COMMENT '采集评论数',
  `collect_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '采集时间',
  PRIMARY KEY (`id`),
  KEY `idx_stock_time` (`stock_code`,`collect_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采集日志表';

-- ========================
-- Sentiments 表（情感分析结果）
-- ========================
CREATE TABLE IF NOT EXISTS `sentiments` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `stock_code` varchar(20) NOT NULL COMMENT '股票代码',
  `post_id` bigint NOT NULL COMMENT '关联帖子ID（guba_post.id）',
  `source` varchar(20) DEFAULT 'CONTENT' COMMENT '分析来源：TITLE/CONTENT',
  `label` varchar(20) DEFAULT 'NEUTRAL' COMMENT '情感标签：POSITIVE/NEUTRAL/NEGATIVE',
  `score` double DEFAULT 0 COMMENT '情感量化得分',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '分析时间',
  PRIMARY KEY (`id`),
  KEY `idx_post_id` (`post_id`),
  KEY `idx_stock_code` (`stock_code`),
UNIQUE KEY `uk_post_source` (`post_id`, `source`),
CONSTRAINT `fk_sentiment_post` FOREIGN KEY (`post_id`) REFERENCES `guba_post` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='情感分析结果表';
