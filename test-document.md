# Stock-BBS 自动化测试文档

> 基于 [optimization-report.md](optimization-report.md) 撰写，为每一项优化点定义可执行的测试用例。
> 测试分类：单元测试（Mock） / 集成验证（运行中） / 回归测试（全量）。

---

## 测试运行指南

```bash
# 进入后端目录
cd backend

# 运行全部单元测试（Mock 模式，无需数据库/网络）
mvn test -Dtest="PostServiceTest,LocalSentimentServiceTest,PostControllerTest,GubaCrawlerServiceTest"

# 运行单个测试类
mvn test -Dtest=LocalSentimentServiceTest

# 跳过集成测试（需要真实网络）
mvn test -Dtest="!GubaCrawlerLiveIntegrationTest"
```

---

## 一、实体-表名一致性（P0）

### 背景
`Post.java` → `@Table(name = "guba_post")`  
`Sentiment.java` → `@Table(name = "sentiments")`  
DDL `sentiments.post_id` 为 `bigint`，实体关联 `@ManyToOne Post.id (Long)`。

### 测试目标
验证 JPA 实体字段类型与 DDL `bigint` 兼容，`@ManyToOne` 映射不出错。

### 测试用例

| TC | 名称 | 预期结果 |
|----|------|---------|
| 1.1 | `Sentiment.java` 的 `@JoinColumn(name = "post_id")` 正确映射 | 实体字段 `post_id` 与 DDL `bigint` 匹配，JPA 启动不报错 |
| 1.2 | `Post.java` 的 `id` 字段类型为 `Long` | DDL `guba_post.id bigint` 与 `Long` 兼容 |
| 1.3 | 唯一约束 `(post_id, source)` 定义正确 | `Sentiment` 表存在 `UNIQUE KEY uk_post_source (post_id, source)` |

### 验证方式
检查 `Post.java` 行 7 `@Table(name = "guba_post")` — 已正确 ← **无需修改，Mark PASS**  
检查 `Sentiment.java` 行 7 `@Table(name = "sentiments")` — 已正确 ← **无需修改，Mark PASS**  
检查 `Sentiment.java` 行 22 `@JoinColumn(name = "post_id")` — 匹配 DDL ← **Mark PASS**

**结论：P0 #1 已自然满足，无需代码修改。**

---

## 二、定时任务硬编码描述同步（P0）

### 背景
`StockMonitorJob.run()` 已改为动态 `getDueMonitorCodes()`，但 README 仍描述"硬编码 600519/000858/601318"。

### 测试目标
验证 `StockMonitorJob.run()` 不使用硬编码股票列表。

### 测试用例

| TC | 名称 | 预期结果 |
|----|------|---------|
| 2.1 | `StockMonitorJob.run()` 不在方法体内直接写 `List.of("600519", ...)` | `StockMonitorJob.java` 第 29 行应是 `List.of()` 或 `null`，随后调 `postService.getDueMonitorCodes()` |
| 2.2 | README 删除"硬编码"描述 | `README.md` 模块四不再出现"硬编码"字样 |

### 验证方式（代码审查 + 文本搜索）

```bash
# 验证 StockMonitorJob 中无硬编码股票代码
grep -n "600519\|000858\|601318" backend/src/main/java/com/stockbbs/service/job/StockMonitorJob.java
# 预期：只出现第 29 行 List.of()（空列表），之后是 getDueMonitorCodes()

# 验证 README 已更新
grep -n "硬编码" README.md
# 预期：0 行结果
```

**结论：P0 #2 已自然满足，不过 README 的 "默认监控股票（硬编码）" 段和 Known Issues 第 4 条仍需更新 → 见第九条。**

---

## 三、熔断器半开恢复（P1 — Circle Breaker Half-Open）

### 背景
`CrawlRateLimiter.isOpen()` 在 `circuitOpenUntil` 超时后直接 `circuitOpenUntil = 0` 全开，
无试探性恢复。如果上游仍限流，会立即再次熔断形成震荡。

### 修复目标
引入 `HALF_OPEN` 状态：
1. 超时后进入半开状态（放行 1 个探测请求）
2. 探测成功 → 全开（`circuitOpenUntil = 0`，重置计数）
3. 探测失败 → 重新计时（不重置计数，不增加计数，保持开启）

### 测试用例

| TC | 名称 | 输入 | 预期输出 |
|----|------|------|----------|
| 3.1 | 正常熔断周期 | 连续 3 次失败 → 熔断 60s → 超时 | `isOpen()` 最终返回 `false` |
| 3.2 | 半开探测成功 | 熔断 60s → 超时后第 1 次 `acquire()` | `acquire()` 成功放行，且 `recordSuccess()` 后全开 |
| 3.3 | 半开探测失败（重新熔断） | 熔断 60s → 超时 → 1 次失败 | `isOpen()` 重新为 `true`，`circuitOpenUntil` 更新 |
| 3.4 | `recordSuccess()` 在半开成功后调用 | 半开成功 → `recordSuccess()` | `circuitOpenUntil = 0` |
| 3.5 | 连续多次熔断 | 熔断→半开失败→熔断→... 循环 5 次 | 每次 `recordFailure()` after half-open 使电路保持打开 |
| 3.6 | `consecutiveFailures` 正确计数 | 2 次失败 | 未达阈值（3），不触发熔断 → `isOpen()` false |
| 3.7 | `resetFailureCount()` 手动重置 | 任意失败后调用 | 重置为 0，下一次 `isOpen()` 返回 false |

### 验证代码

```java
// --- TC 3.2/3.3 核心验证伪代码 ---
CrawlRateLimiter limiter = new CrawlRateLimiter(100, 3, 100L);
// 3 次失败触发熔断
limiter.recordFailure(); // count=1
limiter.recordFailure(); // count=2
limiter.recordFailure(); // count=3 ≥ threshold → circuitOpenUntil = now+100ms
assertTrue(limiter.isOpen());

// 等待 150ms 超时
Thread.sleep(150);
assertFalse(limiter.isOpen()); // 半开：允许 1 次 probe
// 半开期间可以 acquire（放行 1 次探测）
// 如果探测成功:
limiter.recordSuccess();
assertFalse(limiter.isOpen()); // 全开
// 如果探测失败:
limiter.recordFailure();
assertTrue(limiter.isOpen()); // 重新熔断
```

### 关联测试文件
`backend/src/test/java/com/stockbbs/CrawlRateLimiterTest.java`（新建）

---

## 四、N+1 情感查询（P1 — N+1 Query）

### 背景
`PostServiceImpl.getOverview()` 对每篇帖子调用 `sentimentRepository.findTopByPost_IdAndSource()`，
假设 5 篇帖子 = 5 次 SQL。应改用批量查询。

### 修复目标
1. 保留 `getOverview()` 的 N+1 调用（对外 API 不变）
2. 确认 `getOverviewBatch()` 已用 `findOverviewBatch` 一次性 JOIN 查询
3. 新增 `SentimentRepository.findBatchScores()` 备用批量接口

### 测试用例

| TC | 名称 | 输入 | 预期输出 |
|----|------|------|----------|
| 4.1 | `getOverview()` 返回正确数据 | stockCode="600519", 3 帖子各带情感分 | 返回包含 `total`, `latestPostTime`, `sentimentSummary` 的 Map |
| 4.2 | `getOverview()` 无帖子时返回默认值 | stockCode="999999" | `total=0`, `latestPostTime="无"`, `sentimentSummary="无数据"` |
| 4.3 | `getOverview()` 返回的情感分计算正确 | 3 帖子分别得 6, -2, 0 分 | `sentimentSummary` 包含 "4.00"（6+(-2)+0 = 4） |
| 4.4 | `getOverviewBatch()` 批量查询一次 JOIN | codes=["600519","000858"] | 执行 1 次 SQL（`findOverviewBatch` 原生查询） |
| 4.5 | `getOverviewBatch()` 无数据股票补默认值 | codes=["999999"] | 返回 1 条默认 entry（total=0, 无数据） |
| 4.6 | `sentimentRepository.findBatchScores()` 存在 | postIds=[1,2,3] | 返回 `Map<Long, Double>` | 1 次 SQL |

### 验证代码

```java
// --- TC 4.4 性能验证 ---
@Spy
private SentimentRepository sentimentRepository;

// 调用 getOverviewBatch
postService.getOverviewBatch(List.of("600519", "000858"));

// 验证只调一次 findOverviewBatch
verify(sentimentRepository, times(1)).findOverviewBatch(anyList());
// 验证没有对每个 post 调用 findTopByPost_IdAndSource
verify(sentimentRepository, never()).findTopByPost_IdAndSource(anyLong(), any());
```

### 关联测试文件
- 现有 [PostServiceTest.java](backend/src/test/java/com/stockbbs/PostServiceTest.java) 覆盖 TC 4.1/4.2 **已存在**
- 需新增 `findOverviewBatch` mock 验证（TC 4.4-4.6）

---

## 五、analyzeBatch 重复分析（P1 — Duplicate Analysis）

### 背景
`analyzeBatch` 前未检查已存在的 `(post_id, source)` 组合，同一批次可能有重复，
唯一索引（`uk_post_source`）会阻止写入但会抛异常而非静默跳过。

### 修复目标
在 `analyzeBatch` 中，先用 `sentimentRepository.findByPostIdInAndSource()` 查已存在的组合，
跳过已有的。

### 测试用例

| TC | 名称 | 输入 | 预期输出 |
|----|------|------|----------|
| 5.1 | 全新帖子都分析 | changedPosts=[PostA, PostB]，无已存在 Sentiment | `saveAll` 保存 2 条 Sentiment |
| 5.2 | 已分析的帖子跳过 | changedPosts=[PostA]，Sentiment 已存 | `saveAll` 仅保存新增的（调用前先查已存在） |
| 5.3 | 混合：新帖+已分析帖 | changedPosts=[PostA, PostB]，SentimentA 已存 | `saveAll` 仅保存 PostB 的 Sentiment，PostA 跳过 |
| 5.4 | 空列表直接返回 | changedPosts=[] | `sentimentRepository.saveAll` 不被调用 |

### 验证代码

```java
// --- TC 5.3 ---
Post postA = createPost("600519", "titleA", "contentA");
postA.setId(1L);
Post postB = createPost("600519", "titleB", "contentB");
postB.setId(2L);

// postId=1 已有情感分
Sentiment existing = new Sentiment();
existing.setPost(postA);
existing.setSource(Sentiment.Source.CONTENT);
existing.setScore(3.0);

when(sentimentRepository
    .findByPostIdInAndSource(eq(List.of(1L, 2L)), eq(Sentiment.Source.CONTENT)))
    .thenReturn(List.of(existing));

Map<String, Object> result = postService.refreshPosts(List.of("600519"));
// 验证 analyzeBatch 中 saveAll 只保存了 1 条（postB），postA 已跳过
verify(sentimentRepository, times(1)).saveAll(argThat(list -> ((List<?>)list).size() == 1));
```

### 关联测试文件
- 现有 `PostServiceTest.java` 补充分析组合测试

---

## 六、令牌桶上限（P1 — Token Bucket Upper Limit）

### 背景
`CrawlRateLimiter.refill()` 第 129 行：
```java
long newTokens = Math.min(current + tokensToAdd, permitsPerSecond * 2L);
```
上限为 `permitsPerSecond * 2L`，当 `crawlAll` 并行 3 个 CompletableFuture 同时 `acquire()`，
token 瞬间消耗耗尽，后续请求需等秒级刷新。

### 修复目标
将上限从 `permitsPerSecond * 2L` 改为 `permitsPerSecond * 10L`。

### 测试用例

| TC | 名称 | 输入 | 预期输出 |
|----|------|------|----------|
| 6.1 | 默认上限 `*2L` | `permitsPerSecond=3`，3 并发后立即第 4 次 acquire | 阻塞等待（因 `3*2=6` ceiling，3 并发后剩余 3 可用） |
| 6.2 | 修改后上限 `*10L` | `permitsPerSecond=3`，快速打满 30 次 | 最多阻塞 `30/3 * 1000ms ≈ 10s`，但不应立即拒绝 |
| 6.3 | refill 正确补充 token | 等待 1s 后，`availableTokens` 增加 `permitsPerSecond` | `availableTokens` 从 3 增加到 6（`*10L` 允许到 30） |
| 6.4 | 极端 burst | 瞬间 100 次 acquire，permitsPerSecond=10 | 不抛异常，按速率限流 |

### 验证代码

```java
@Test
void refill_upperLimit_shouldBeTenTimes() throws Exception {
    CrawlRateLimiter limiter = new CustomTestLimiter(10); // 自定义子类暴露上限
    // 打满 token 后再等 1s 看 refill
    for (int i = 0; i < 30; i++) limiter.acquire(); // 消耗 30
    Thread.sleep(1200);
    // 再次打 30 — 应该不再阻塞（上限 100）
    long start = System.currentTimeMillis();
    for (int i = 0; i < 30; i++) limiter.acquire();
    long elapsed = System.currentTimeMillis() - start;
    assertTrue(elapsed < 2000, "Should refill quickly with *10L limit, took " + elapsed + "ms");
}
```

### 关联测试文件
`backend/src/test/java/com/stockbbs/CrawlRateLimiterTest.java`（新建，含 TC 3.x 和 TC 6.x）

---

## 七、前端 Dashboard 股票管理页面（P2）

### 背景
`StockConfig` 实体 + DAO + Controller 已存在，前端缺失页面。

### 测试用例

| TC | 名称 | 预期结果 |
|----|------|----------|
| 7.1 | 路由 `/settings` 存在 | `router/index.js` 含 `{ path: '/settings', component: Settings }` |
| 7.2 | el-menu 含"股票管理"菜单项 | `App.vue` 侧边栏有对应菜单 |
| 7.3 | `Settings.vue` 能加载监控股票列表 | `mounted` 中调用 `getMonitoredStocks()`，表格渲染 |
| 7.4 | 新增股票配置 | 表单填写后提交 → `POST /api/config/stocks` → 列表刷新 |
| 7.5 | 启/禁用切换 | `PUT /api/config/stocks` → `isMonitor` 字段变化 → 表格更新 |
| 7.6 | 删除股票 | `DELETE /api/config/stocks/{code}` → 列表移除该行 |

### 验证方式
- 前端 E2E 测试（Playwright/Vitest）或手动 Smoke Test
- 后端 API 集成测试（`StockConfigControllerTest`）

**现状评估：** `Settings.vue` 已存在（见 `frontend/src/views/Settings.vue`），`StockConfigController` 已存在，
`App.vue` 侧边栏已包含设置菜单 → **大部分已完成，需做功能完整性验证。**

---

## 八、StockConfig REST API（P2）

### 背景
`StockConfigController` 已存在。测试其 CRUD 行为。

### 测试用例

| TC | 名称 | HTTP 方法 | 路径 | 预期结果 |
|------|------|-----------|------|----------|
| 8.1 | 列表查询 | GET | `/api/config/stocks` | 200 + JSON 数组 |
| 8.2 | 按 isMonitor 过滤 | GET | `/api/config/stocks?isMonitor=1` | 仅返回 isMonitor=1 的记录 |
| 8.3 | 代码映射 | GET | `/api/config/stocks/codes` | Map{code: name} |
| 8.4 | 新增股票 | POST | `/api/config/stocks` (body: [{stockCode, stockName}]) | 200 + saved count |
| 8.5 | 更新股票 | PUT | `/api/config/stocks` (body: {stockCode, isMonitor: 0}) | 200 + updated entity |
| 8.6 | 删除股票 | DELETE | `/api/config/stocks/600519` | 200 + {deleted: "600519"} |
| 8.7 | 删除不存在的股票 | DELETE | `/api/config/stocks/999999` | 404 Not Found |
| 8.8 | 空 codes 列表 | POST | `/api/config/stocks` (body: []) | 200 + {saved: 0} |

### 关联测试文件
`PostControllerTest.java` → 可补充 `StockConfigControllerTest`

---

## 九、README 更新（P2 — 文档修正）

### 背景
README Known Issues 第 1-4 条已解决但文档未更新。

### 需修改/删除的 Known Issues 条目

| Known Issues # | 原文问题 | 实际状态 | 操作 |
|----------------|---------|---------|------|
| 1 | `Post.java` 映射 `posts`，DDL 为 `guba_post` | ✅ 已修复（`@Table(name = "guba_post")`） | 删除 |
| 2 | `Sentiment.java` 映射 `sentiments` 表未定义 | ✅ 已修复（DDL 含 `sentiments` 表） | 删除 |
| 3 | 爬虫仅抓列表页，未获取详情 | ⚠️ 部分修复（有详情 API fallback，但 CommentCrawler 需 Cookie） | 完善描述 |
| 4 | 定时任务硬编码 | ✅ 已修复（动态 `getDueMonitorCodes()`） | 删除 |
| 5 | 热榜入口未接入 | 🔵 待做 | 保持 |

### 验证方式
```bash
grep -c "硬编码\|已定义\|guba_post.*guba_post" README.md
# 预期：0 — 所有已修复的描述已清除
```

### 模块四"默认监控股票"段修改
原文："监控股票 600519, 000858, 601318 — 硬编码"  
改为："监控股票 — 动态读取 `sys_stock_config` 表，通过前端也可管理"

---

## 十、Mock 测试补充（P2 — 离线测试覆盖）

### 背景
`GubaCrawlerLiveIntegrationTest` 依赖真实网络，本地离线无法运行。

### 修复目标
新增 `@MockBean RestTemplate` 的单元测试，覆盖爬虫 + 情感 + 定时任务。

### 测试用例

| TC | 名称 | 依赖 |
|----|------|------|
| 10.1 | `GubaCrawlerServiceTest.crawlPosts_validCode` | 已有 ✅ |
| 10.2 | `GubaCrawlerServiceTest.stripJsVariableAssignment` | 已有 ✅ |
| 10.3 | `GubaCrawlerServiceTest.crawlAll_nullSkip` | 已有 ✅ |
| 10.4 | `GubaCrawlerServiceTest.crawlPosts_detailFail_fallback` | 已有 ✅ |
| 10.5 | CircuitBreaker 触发后拒绝所有请求（403 场景） | 已有 ✅（Test 第 175 行） |
| 10.6 | 新建 `CrawlRateLimiterTest` | 见 TC 3.1-3.7, TC 6.1-6.4 |
| 10.7 | `StockMonitorJob` 调度逻辑 | 新建 `StockMonitorJobTest` |
| 10.8 | `SentimentService` + `PostService` 集成 | 已有 `PostServiceTest` ✅ |

### 关联测试文件
- 已有：`GubaCrawlerServiceTest.java`（8 tests）
- 已有：`LocalSentimentServiceTest.java`（17 tests）
- 已有：`PostServiceTest.java`（8 tests）
- 已有：`PostControllerTest.java`（6 tests）
- **需新建**：`CrawlRateLimiterTest.java`
- **建议新建**：`SentimentRepositoryTest.java`（mock batch score）

---

## 十一、docker-compose（P2 — 运维）

### 背景
缺少 `docker-compose.yml`。

### 输出文件要求

```yaml
services:
  mysql:
    image: mysql:8.0
    environment:
      MYSQL_ROOT_PASSWORD: root
      MYSQL_DATABASE: stock-bbs-db
    ports:
      - "3306:3306"
    volumes:
      - mysql-data:/var/lib/mysql
      - ./sql/create_tables.sql:/docker-entrypoint-initdb.d/01-schema.sql
      - ./sql/init.sql:/docker-entrypoint-initdb.d/02-init.sql

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"
    volumes:
      - redis-data:/data

  backend:
    build:
      context: ./backend
      dockerfile: Dockerfile
    ports:
      - "8081:8081"
    environment:
      DB_USERNAME: root
      DB_PASSWORD: root
      REDIS_HOST: redis
      REDIS_PORT: 6379
    depends_on:
      - mysql
      - redis

  frontend:
    build:
      context: ./frontend
      dockerfile: Dockerfile
    ports:
      - "5173:80"
    depends_on:
      - backend

volumes:
  mysql-data:
  redis-data:
```

**优先级低，暂缓。**

---

## 修复优先级总结

| 优先级 | 测试文档章节 | 对应优化报告章节 | 预计修复工时 | 状态 |
|--------|------------|-----------------|------------|------|
| P0 | 一、二 | 第1、2条 | 10 min | 仅需README更新 |
| P1 | 三、四、五、六 | 第3、4、5、6条 | 75 min | **需代码修改** |
| P2 | 七、八、九、十、十一 | 第7-11条 | 3.5h | 半完成/低优 |

### P1 详细修改清单

#### 修改 1：CrawlRateLimiter — 半开恢复 + 令牌上限
文件：`backend/src/main/java/com/stockbbs/crawler/CrawlRateLimiter.java`  
变更：
- 新增 `HALF_OPEN` 枚举 / `testProbe` 标志位
- `isOpen()` 超时后半开而不是全开
- `refill()` 上限改为 `permitsPerSecond * 10L`
- 新增 `acquireProbe()` / `recordProbeSuccess()` / `recordProbeFailure()` 方法

#### 修改 2：SentimentRepository — 新增批量查询接口
文件：`backend/src/main/java/com/stockbbs/repository/SentimentRepository.java`  
新增：
```java
@Query("SELECT s.post.id, s.score FROM Sentiment s WHERE s.post.id IN :postIds AND s.source = :source")
List<Object[]> findBatchScores(@Param("postIds") List<Long> postIds, @Param("source") Sentiment.Source source);
```

#### 修改 3：PostServiceImpl.analyzeBatch — 去重
文件：`backend/src/main/java/com/stockbbs/service/impl/PostServiceImpl.java`  
修改 `analyzeBatch` 方法：
```java
private void analyzeBatch(List<Post> posts) {
    if (posts.isEmpty()) { log.info("[sentiment] skip"); return; }
    
    // 查已存在的 (postId, CONTENT) 组合
    List<Long> postIds = posts.stream().map(Post::getId).toList();
    List<Object[]> existing = sentimentRepository
        .findBatchScores(postIds, Sentiment.Source.CONTENT);
    Set<Long> existingPostIds = existing.stream()
        .map(arr -> ((Number) arr[0]).longValue()).collect(Collectors.toSet());
    
    List<Sentiment> sentiments = new ArrayList<>();
    for (Post post : posts) {
        if (existingPostIds.contains(post.getId())) {
            log.debug("[sentiment] skip postId={} already analyzed", post.getId());
            continue;
        }
        String text = Optional.ofNullable(post.getTitle()).orElse("") + " "
                    + Optional.ofNullable(post.getContent()).orElse("");
        sentiments.add(sentimentService.predict(post, text));
    }
    if (!sentiments.isEmpty()) {
        sentimentRepository.saveAll(sentiments);
    }
    log.info("[sentiment] analyzed {} new posts (skipped {} existing)", 
             sentiments.size(), existingPostIds.size());
}
```

#### 修改 4：README.md — 更新 Known Issues + 模块四
文件：`README.md`  
- 删除/修正 Known Issues 第 1、2、4 条
- 更新模块四"默认监控股票"段为动态描述

---

## 验证 Command

```bash
# 1. 编译 + 单元测试
cd backend && mvn test

# 2. 手动验证 P0（代码审查）
grep -n "硬编码" README.md                          # 应返回 0 行
grep -n "@Table(name = \"guba_post\")" backend/src/main/java/com/stockbbs/model/Post.java  # 应找到 1 行

# 3. 手动验证 P1 熔断器
grep -n "HALF_OPEN\|testProbe\|halfOpen" backend/src/main/java/com/stockbbs/crawler/CrawlRateLimiter.java

# 4. 手动验证 P1 令牌上限
grep -n "permitsPerSecond \* 10L\|permitsPerSecond \\* 10" backend/src/main/java/com/stockbbs/crawler/CrawlRateLimiter.java

# 5. 手动验证 P1 分析去重
grep -n "findBatchScores\|existingPostIds" backend/src/main/java/com/stockbbs/service/impl/PostServiceImpl.java

# 6. 手动验证 README 更新（P0/P2）
grep -c "硬编码\|guba_post.*未定义\|Sentiments.*未定义" README.md
```
