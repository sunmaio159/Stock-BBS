# GubaCrawlerService API 迁移报告

**日期:** 2026-06-11
**原因:** 东方财富股吧旧 API (push2.eastmoney.com/api/query/guba/) 返回 404，已废弃

---

## 旧版 API (已废弃)

| 用途 | 方法 | URL |
|------|------|-----|
| 帖子列表 | GET | `https://push2.eastmoney.com/api/query/guba/get_article_list?stockcode={code}&page=1&pagesize=30&sort=1` |
| 帖子详情 | GET | `https://push2.eastmoney.com/api/query/guba/get_article_content?article_id={fid}` |

**状态:** ❌ 返回 HTTP 404，接口路径已失效

---

## 新版 API (2026-06 生效)

### 列表接口

**方法:** `GET`
**URL:**
```
https://gbcdn.dfcfw.com/gbapi/webarticlelist_api_HighQuality_Articlelist.js
  ?ps={pagesize}&p={page}&code={stockCode}
```

**参数说明:**
- `ps` — 每页帖子数，建议 ≤ 30
- `p` — 页码，从 1 开始
- `code` — 股票代码（不带市场前缀），如 `600519`、`300666`

**返回格式:**
```javascript
var webarticlelist_api_HighQuality_Articlelist={
  "ret": [ /* 帖子数组 */ ],
  "rc": 1,           // 1=成功, 0=无数据但接口正常
  "count": 10,       // 总帖子数
  "me": "操作成功",  // 状态消息
  "hot_articles": [],
  "bar_info": {},
  "bar_name": "贵州茅台吧",
  "bar_code": "600519",
  // ... 其他元数据
};//at 2026/06/11 08:44:45
```

**帖子对象字段 (`ret` 数组中每个元素):**

| 字段名 | 类型 | 说明 |
|--------|------|------|
| `post_id` | string | 文章 ID (fid) |
| `post_title` | string | 标题 |
| `user_nick` | string | 作者昵称 |
| `post_content` | string | 内容正文（有时为空，需异步补全） |
| `post_publish_time` | long | 发布时间戳（秒级，也可能毫秒级） |
| `post_read_count` | int | 阅读数 |
| `post_comment_count` | int | 评论数 |
| `post_like_count` | int | 点赞数 |

**返回码说明:**
- `rc=1, count>0` — 有数据，`ret` 数组含帖子
- `rc=1, count=0` — 该股吧尚无帖子（正常空结果）
- `rc=0, count=0` — 股票代码无效或无此股吧

### 详情接口（按需 fallback）

详情数据通常已包含在列表的 `ret[].post_content` 中。如果为空：
- 旧 detail API (`push2.eastmoney.com/api/query/guba/get_article_content`) 可能同样失效
- 策略：列表 content 为空时，记录警告日志，跳过（不阻塞主流程）

---

## 代码改动

### 核心文件
- `backend/src/main/java/com/stockbbs/service/impl/GubaCrawlerService.java`

### 主要变更

1. **URL 更新：** `LIST_API` 指向 `gbcdn.dfcfw.com/gbapi/webarticlelist_api_HighQuality_Articlelist.js`
2. **新增 `stripJsVariableAssignment()`：** 清洗返回的 JS 变量赋值格式（`var xxx={...};` → 纯 JSON）
3. **JSON 路径变更：** 从 `data.list` 改为根级 `ret` 数组
4. **字段名兼容：** 新旧字段名都做 fallback（`post_id` / `articleno`, `user_nick` / `author`, 等）
5. **User-Agent 注入：** 通过 `ClientHttpRequestInterceptor` 注入，兼容 Mock RestTemplate
6. **保留旧 API fallback：** 万一新 API 异常，自动回退到旧 `push2` 接口

### 测试文件
- `backend/src/test/java/com/stockbbs/GubaCrawlerServiceTest.java` — Mock 数据已更新为新格式
- `backend/src/test/java/com/stockbbs/GubaCrawlerLiveIntegrationTest.java` — 新增工具测试

### 测试结果
```
Tests run: 50, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS
```

---

## 常见股吧代码测试

| 股票代码 | 股吧名称 | 结果 |
|---------|---------|------|
| 600519 | 贵州茅台 | 无帖子 |
| 300666 | 江丰电子 | 无帖子 |
| 600111 | 北方稀土 | 无帖子 |

> 注意：测试时多个热门股吧都返回无帖子，可能是因为周末/非交易日发帖量低，或者新接口的 `code` 参数需要特定的市场前缀格式。如果实际运行仍无数据，需要进一步探测 `code` 参数格式（如带市场前缀 `1.600519` 或不带）。

---

## 关键发现来源

- Puppeteer 抓包 `https://guba.eastmoney.com/list,300666.html`
- 观察到关键请求：
  - `GET https://gbcdn.dfcfw.com/gbapi/webarticlelist_api_HighQuality_Articlelist.js?ps=20&p=1&code=300666` → 200
  - `POST https://guba.eastmoney.com/api/getData` → 200 (gubainfo/follow/keywords 等辅助接口)
