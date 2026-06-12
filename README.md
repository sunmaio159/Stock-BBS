# 东方财富股吧监控看板

一个基于 **Spring Boot 3.3 + Vue 3** 的股票论坛舆情监控系统，自动采集东方财富股吧帖子，进行情感分析，以可视化看板呈现。

---

## 技术栈

### 后端
| 组件 | 技术/版本 |
|------|-----------|
| 框架 | Spring Boot 3.3.0 |
| 语言 | Java 17 |
| ORM | MyBatis Spring Boot Starter 3.0.3 + PageHelper 2.1.0 |
| HTTP 客户端 | Jsoup 1.18.1 |
| 缓存 | Spring Data Redis |
| 数据库 | MySQL 8.x |
| 构建 | Maven |

### 前端
| 组件 | 技术/版本 |
|------|------|
| 框架 | Vue 3.4 (Composition API) |
| UI 组件库 | Element Plus 2.4 |
| 图表 | ECharts 5.5 |
| HTTP 客户端 | Axios 1.6 |
| 构建 | Vite 5.2 |

---

## 系统架构

```
backend/ # Spring Boot 后端 (端口 8081)
├── src/main/java/com/stockbbs/
│   ├── StockBbsApplication.java
│   ├── controller/
│   │   ├── PostController.java       # REST API 入口
│   │   ├── StockConfigController.java # 股票配置 CRUD
│   │   └── CommentController.java    # 评论查询/爬取
│   ├── model/
│   │   ├── Post.java                 # 帖子实体 @Table("guba_post")
│   │   ├── Sentiment.java            # 情感结果实体
│   │   ├── StockConfig.java          # 股票监控配置
│   │   ├── CollectLog.java           # 采集日志
│   │   ├── Comment.java              # 评论实体
│   │   └── Stock.java                # 股票DTO
│   ├── crawler/
│   │   ├── CrawlRateLimiter.java     # 速率限制 + 熔断器
│   │   ├── GubaCrawlerService.java   # 股吧列表爬虫
│   │   ├── CommentCrawler.java       # 评论爬虫
│   │   ├── CookieFetcher.java        # Cookie 注入（Puppeteer/Playwright）
│   │   └── CookieManager.java        # Cookie 缓存 + 文件持久化
│   ├── mapper/
│   │   ├── PostMapper.java           # 帖子 MyBatis Mapper
│   │   ├── SentimentMapper.java      # 情感结果 Mapper
│   │   ├── StockConfigMapper.java    # 股票配置 Mapper
│   │   ├── CommentMapper.java        # 评论 Mapper
│   │   └── CollectLogMapper.java     # 采集日志 Mapper
│   ├── service/
│   │   ├── PostService.java
│   │   ├── CrawlerService.java
│   │   ├── SentimentService.java
│   │   ├── CommentService.java
│   │   └── impl/
│   │       ├── PostServiceImpl.java      # 爬取+去重+缓存+情感批处理
│   │       ├── GubaCrawlerService.java   # Jsoup 爬虫实现
│   │       ├── LocalSentimentService.java # 关键词规则引擎
│   │       └── CommentServiceImpl.java
│   ├── config/
│   │   ├── AppConfig.java             # 应用配置（异步线程池 + RestTemplate）
│   │   └── CacheConfig.java           # Redis 缓存配置
│   └── exception/
│       └── GlobalExceptionHandler.java
│   ├── job/
│       ├── StockMonitorJob.java       # 定时采集任务 (@Scheduled)
│       └── CommentCrawlerJob.java     # 定时爬取评论 (@Scheduled)
├── src/main/resources/
│   └── application.properties
└── pom.xml

frontend/ # Vue 3 前端 (端口 5173)
├── src/
│   ├── main.js
│   ├── App.vue
│   ├── api/board.js
│   ├── utils/request.js
│   ├── router/index.js
│   └── views/
│       ├── Dashboard.vue
│       ├── Board.vue
│       └── Sentiment.vue

sql/
├── create_tables.sql
└── init.sql

start.bat # Windows 一键启动
start.sh  # Bash 一键启动
```

---

## 功能模块详解

### 模块一：数据采集（Crawler）

**职责**：定时抓取东方财富股吧列表页，自动持久化新帖并执行情感分析。

**定时任务**：`StockMonitorJob` 按 cron 表达式 `0 7/5 * * * ?`（每 5 分钟）自动触发

**核心流程**：

```
StockMonitorJob.run() # 每 5 分钟触发
└─ postService.refreshPosts()              # 动态获取到期股票
   ├─ crawlerService.crawlAll(stockCodes)  # 并行爬取
   │  └─ crawlPosts(code) [循环每只股票]
   │     ├─ 新 API: gbcdn.dfcfw.com 列表页 (2026-06)
   │     ├─ fetchListFromNewApi() → 解析 ret 数组
   │     ├─ buildPost() → 提取 title/author/time/fid
   │     └─ fetchDetailContent() → 详情 API fallback
   ├─ postMapper.findByFid()      # 按 fid 全局去重
   ├─ postMapper.insert()/update()  # 新帖入库 (upsert content/author/time)
   └─ analyzeBatch(saved)        # 情感分析 + 入库 sentiments (已去重)
```

**爬虫解析细节**：

| 字段 | 来源 | 兼容字段 |
|------|------|---------|
| fid | `post_id`, `articleno`, `article_id` | 多字段 fallback |
| title | `post_title`, `title`, `subject` | 多字段 fallback |
| author | `post_user.user_nickname` → `user_nick` | 嵌套对象优先 |
| content | `post_content` (详情 API fallback) | 列表为空时补抓 |
| time | 毫秒时间戳 / ISO 字符串 | 自动转换 |

**去重策略**：批次内 Set 防重复 + `findByFid()` 入库前二次校验 + 唯一索引 `(stock_code, post_id)` 兜底。

---

### 模块二：帖子查询与搜索（PostServiceImpl）

**职责**：提供分页查询、关键词搜索和股票总览数据。API 入口为 `PostController`。

**核心接口**：

```
GET  /api/posts/{code}          # 股票总览
POST  /api/posts/overview-batch # 批量总览（Dashboard 用）
GET  /api/posts                # 分页+搜索 (code/keyword/page/size)
POST  /api/posts/crawl         # 手动触发采集 { codes: [...] }
GET  /api/posts/{code}/sentiment/history # 情感历史趋势
DELETE /api/posts/{postFid}    # 删除帖子及关联情感
```

**查询能力**：

| 参数 | 类型 | 说明 |
|------|------|------|
| code | String | 股票代码，精确匹配 |
| keyword | String | 模糊搜索标题和内容（LIKE） |
| page | int | 页码（默认 0） |
| size | int | 每页条数（默认 10） |

**搜索实现**：MyBatis 动态 SQL（`<if>` 条件拼接），配合 PageHelper 分页插件。

**总览数据（`getOverview`）**：
- `total` — 该股票总帖数
- `latestPostTime` — 最新帖发布日期
- `sentimentSummary` — 最近 5 帖情感指数之和

**缓存策略**：
- 总览缓存键：`overview:{stockCode}` — 按股票代码缓存
- 列表缓存键：`postList:{code}:{keyword}:{page}:{size}` — 组合键
- 手动采集时 `@CacheEvict` 清空全部总览缓存

---

### 模块三：情感分析（LocalSentimentService）

**职责**：对帖子文本进行情感倾向判断，输出正/中/负三分类标签和量化得分。

**实现**：本地关键词规则引擎，零外部依赖，开箱即用。支持否定词反转 + 程度副词加权。

**词库与权重**：

| 类别 | 关键词 | 基础分值 | 最大匹配 |
|------|--------|---------|---------|
| 正向 | 涨停、利好、预增、回购、分红 | +2 | 2 次 |
| 负向 | 跳水、下跌、利空、下调、减持 | -2 | 2 次 |

**否定词**：不、没、无、别、勿、莫、并非、并不、难以、未能（6 字符窗口内反转）

**程度副词**：

| 类型 | 词 | 倍率 |
|------|------|------|
| 加强 | 非常、极其、格外 | 1.8 |
| 加强 | 特别 | 1.6 |
| 加强 | 相当 | 1.5 |
| 加强 | 很、太 | 1.3 |
| 减弱 | 有点、稍微 | 0.5 |
| 减弱 | 略微 | 0.5 |
| 减弱 | 略 | 0.4 |
| 减弱 | 相对 | 0.6 |
| 减弱 | 稍微有点 | 0.3 |

**判定规则**：

```
score > 0 → POSITIVE（正面）
score < 0 → NEGATIVE（负面）
score = 0 → NEUTRAL（中性）
```

**Sentiment 数据模型**：

| 字段 | 类型 | 说明 |
|------|------|------|
| id | Long | 自增主键 |
| stockCode | String | 股票代码 |
| post | Post | 关联帖子（MyBatis resultMap 嵌套） |
| source | Enum | 分析来源（TITLE / CONTENT） |
| label | Enum | 情感标签（POSITIVE / NEUTRAL / NEGATIVE） |
| score | Double | 情感量化得分 |
| updateTime | LocalDateTime | 分析时间 |

**唯一约束**：`UNIQUE KEY uk_post_source (post_id, source)` — 同一帖同来源不重复分析。

---

### 模块四：定时任务（StockMonitorJob + CommentCrawlerJob）

**StockMonitorJob** — 帖子采集

| 配置项 | 值 | 说明 |
|--------|----|------|
| cron 表达式 | `0 7/5 * * * ?` | 每 5 分钟（从 :07 起） |
| 监控股票 | — | 动态读取 `sys_stock_config` 表 |
| 调度逻辑 | `getDueMonitorCodes()` | 按 `collect_interval` 判断是否到期 |
| 异常处理 | try-catch | 吞掉异常，防止调度器因单次失败停止 |

**CommentCrawlerJob** — 评论采集

| 配置项 | 值 | 说明 |
|--------|----|------|
| cron 表达式 | `0 0,30 * * * ?` | 每 30 分钟 |
| Cookie | 动态 | 40 分钟 TTL，Puppeteer/Playwright 刷新 |

**调度时间点（每小时）**：
帖子：`:07, :12, :17, :22, :27, :32, :37, :42, :47, :52, :57`
评论：`:00, :30`

---

### 模块五：前端看板（Vue 3 + Element Plus）

**技术栈**：Vue 3.4 Composition API + Element Plus 2.4 + Axios 1.6

#### 应用结构

```
App.vue # 根组件：侧边栏(200px, 深蓝) + 主内容区
├── el-menu (侧边导航)
│   ├── 监控总览 → /dashboard
│   ├── 采集看板 → /board
│   └── 情感分析 → /sentiment
└── router-view # 动态页面渲染
    ├── Dashboard.vue  # 监控总览 — 多股票卡片
    ├── Board.vue      # 帖子搜索 + 手动采集
    └── Sentiment.vue  # 情感分析说明 + 路线图
```

#### Dashboard（监控总览）

```
onMounted → getOverviewBatch(monitorCodes)  # 并行批量查询
└─ 渲染 el-card 卡片 (el-col :span=8, 一行三列)
   ├── 帖子总数
   ├── 最新发帖时间
   ├── 最近情感（5 帖情感指数）
   └── "重新采集" 按钮 → POST /api/posts/crawl
```

#### Board（采集看板）

```
搜索表单: 股票代码 + 关键词 + [查询]
表格展示: el-table (title / author / publishTime / pageable)
  └─ getPosts({ code, keyword, page, size })
```

---

## 核心设计决策

### 1. 定时采集策略

使用 Spring `@Scheduled` 实现，cron 表达式 `0 7/5 * * * ?` 每小时触发 11 次（每 5 分钟）。
监控股票通过 `getDueMonitorCodes()` 动态读取 `sys_stock_config` 表，按每只股票的 `collect_interval` 判断是否到期。
无需修改代码，通过数据库即可增减监控股票。

### 2. 情感分析选型

当前使用关键词规则引擎（零外部依赖、快速可解释、无需训练），已通过 `SentimentService` 接口做好抽象隔离。
升级路径清晰：

```
LocalSentimentService (当前) → BertSentimentService (BERT 微调) → LlmSentimentService (LLM API 调用)
```

仅需新增实现类并修改 Spring Bean 注入，上层 `PostServiceImpl.analyzeBatch()` 无需改动。

### 3. 缓存降级

Redis 不可用时 Spring Data Redis 仅输出 WARN 日志，查询直接穿透到数据库，保证服务可用性。
`@CacheEvict` 在采集前清空缓存，确保数据新鲜度。

### 4. 爬虫韧性

- **New API（2026-06）**：`gbcdn.dfcfw.com/gbapi/webarticlelist_api_HighQuality_Articlelist.js` — JS 变量包裹，需 `stripJsVariableAssignment()` 清洗后 JSON 解析
- **详情 API Fallback**：列表页内容为空时，调用 `push2.eastmoney.com/api/query/guba/get_article_content` 补抓正文
- **评论爬虫**：需 Cookie（Playwright/Puppeteer 注入），无 Cookie 时收到推荐股列表则跳过
- **速率限制 + 熔断**：`CrawlRateLimiter` 令牌桶 + 半开恢复，403/429 触发指数退避
- **定时任务内部 try-catch** 吞掉异常，不中断调度循环

### 5. 熔断器半开恢复

`CrawlRateLimiter` 采用经典的三态熔断器：
- **CLOSED**：正常放行，连续失败计数
- **OPEN**：熔断打开，所有 `acquire()` 立即抛异常
- **HALF_OPEN**：超时后半开，放行 1 个探测请求
  - 探测成功 → `recordSuccess()` → 全开（CLOSED）
  - 探测失败 → `recordProbeFailure()` → 重新计时（OPEN）

令牌桶上限已从 `permitsPerSecond * 2L` 提升到 `permitsPerSecond * 10L`，
支持更大的突发 burst 而不被秒级刷新卡顿。

### 6. 去重 + 分析一致性

- `refreshPosts` 中按 `fid` 去重入库
- `analyzeBatch` 前用 `findBatchScores()` 批量查已存在的 `(postId, CONTENT)` 组合
- 已分析过的帖子跳过，避免 `uk_post_source` 唯一索引冲突导致异常

---

## 开发规范

### 后端代码规范

| 规范 | 说明 |
|------|------|
| 分层 | `Controller → Service(接口) → ServiceImpl(实现) → Mapper` |
| 接口分离 | 接口与实现分离，便于单元测试和未来热插拔 |
| 动态查询 | MyBatis 动态 SQL + PageHelper 分页，避免手拼 SQL |
| 缓存 | 读 `@Cacheable`，写后清 `@CacheEvict` |
| 异常 | `@RestControllerAdvice` 统一处理校验和运行时异常 |
| 事务 | `@Transactional` 标注写操作方法 |

### 前端代码规范

| 规范 | 说明 |
|------|------|
| 语法 | Composition API + `<script setup>` |
| API | 统一封装 `api/` 目录，通过 `utils/request.js` 的 Axios 实例 |
| 路由 | Element Plus 菜单 `index` 与路由路径一一对应 |
| 样式 | scoped 样式优先，避免全局污染 |

---

## 扩展建议

### 近期可做

- **内容补全**：扩展爬虫抓取帖子详情页，获取正文和评论列表（解析详情 URL 后递归抓取）
- **动态监控**：前端页面管理 `sys_stock_config` 表，实现增删改查和启用/禁用切换
- **采集日志**：`StockMonitorJob` 中写入 `sys_collect_log`，记录每次采集结果便于排查
- **情感模型升级**：引入 BERT 微调金融情感分类或调用 LLM API，替换关键词规则
- **热度与词云**：接入 `hot_stat` 和 `word_cloud` 表，Dashboard 增加热度趋势图和词云

### 远期规划

- **多数据源**：扩展支持雪球、同花顺等论坛（新增 `CrawlerService` 实现类）
- **用户系统**：支持多用户登录、关注股票列表、个性化看板
- **实时推送**：WebSocket 推送新帖/评论到前端，替代轮询刷新
- **数据可视化增强**：ECharts 绘制情感趋势曲线、热度排行、词云图
- **告警机制**：情感突变或帖子量异常时触发邮件/企业微信告警
- **Docker 部署**：提供 `docker-compose.yml` 一键部署前后端 + MySQL + Redis

---

## 目录说明

| 路径 | 说明 |
|------|------|
| `sql/create_tables.sql` | 生产级 DDL，7 张表的完整定义 |
| `sql/init.sql` | 项目初始化脚本 |
| `start.bat` | Windows 一键启动脚本 |
| `start.sh` | Bash 一键启动脚本 |
| `test-document.md` | 自动化测试文档（基于 optimization-report 编写） |

---

## 已知限制

- 评论爬取需要有效 Cookie，Cookie 无效时返回推荐股列表，系统自动跳过
- 综合讨论热榜、搜索热榜入口尚未接入
- `GubaCrawlerLiveIntegrationTest` 依赖真实网络，需要配置代理或外网环境
- 监控股票通过 `sys_stock_config` 表动态管理，首次使用前需初始化数据
- 情感分析使用关键词规则引擎，对反讽、复杂句式的判别能力有限
