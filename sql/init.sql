CREATE DATABASE IF NOT EXISTS `stock-bbs-db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `stock-bbs-db`;

INSERT IGNORE INTO sys_stock_config (stock_code, stock_name, guba_name, is_monitor, collect_interval)
VALUES
  ('600519', '贵州茅台', '贵州茅台吧', 1, 60),
  ('000858', '五粮液', '五粮液吧', 1, 60),
  ('601318', '中国平安', '中国平安吧', 1, 60);
