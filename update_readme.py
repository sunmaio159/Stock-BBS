import re

with open('README.md', 'r', encoding='utf-8') as f:
    content = f.read()

# 1. Update line 117: default monitoring stocks description
content = content.replace(
    '**默认监控股票（硬编码）**：600519 贵州茅台、000858 五粮液、601318 中国平安。',
    '**默认监控股票**：动态读取 `sys_stock_config` 表，通过前端"股票管理"页面也可增删配置。'
)

# 2. Update module 4 table row
content = content.replace(
    '| 监控股票 | 600519, 000858, 601318 | 硬编码（可从 `sys_stock_config` 表动态获取） |',
    '| 监控股票 | — | 动态读取 `sys_stock_config` 表，前端可配置 |'
)

# 3. Update core design decision section
content = content.replace(
    '当前监控股票硬编码在 `StockMonitorJob` 中，后续可通过 `sys_stock_config` 表改为动态读取，无需修改代码。',
    '当前监控股票通过 `getDueMonitorCodes()` 动态读取 `sys_stock_config` 表，按 `collect_interval` 判断是否到期采集。'
)

# 4. Remove resolved Known Issues (1, 2, 4)
old_known = (
    '- `Post.java` 实体映射到 `posts` 表，但 SQL DDL 中对应的是 `guba_post` 表，需统一命名\n'
    '- `Sentiment.java` 实体映射到 `sentiments` 表，但 SQL DDL 中未定义该表（已有 `guba_comment.sentiment` 字段）\n'
    '- 爬虫仅抓取列表页信息，帖子详情（正文内容、评论）暂未获取\n'
    '- 定时任务监控股票硬编码，未读取 `sys_stock_config` 表\n'
    '- 综合讨论热榜、搜索热榜入口尚未接入'
)

new_known = (
    '- 爬虫列表页已集成详情 API fallback，评论爬取需 Cookie 配合\n'
    '- 综合讨论热榜、搜索热榜入口尚未接入'
)

content = content.replace(old_known, new_known)

with open('README.md', 'w', encoding='utf-8') as f:
    f.write(content)

print('README.md updated successfully')
with open('README.md', 'r', encoding='utf-8') as f:
    c = f.read()
print('硬编码 count:', c.count('硬编码'))
print('PS:', c.count('Post.java'))
print('SS:', c.count('Sentiment.java'))
