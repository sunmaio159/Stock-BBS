-- Stock-BBS platform upgrade v21
-- Adds unique constraint on market_quote_realtime for ON DUPLICATE KEY UPDATE.
-- Removes any pre-existing duplicates first (keeps the latest row per stock_code+quote_time).

-- Step 1: Remove duplicates, keeping the row with the highest id per (stock_code, quote_time)
DELETE t1 FROM market_quote_realtime t1
INNER JOIN market_quote_realtime t2
  ON t1.stock_code = t2.stock_code AND t1.quote_time = t2.quote_time AND t1.id < t2.id;

-- Step 2: Add unique constraint
ALTER TABLE `market_quote_realtime`
  ADD UNIQUE KEY `uk_market_quote_code_time` (`stock_code`, `quote_time`);
