# Stock-BBS 项目完善建议

## 一、总体判断

Stock-BBS 已经具备本地股票投研平台雏形，技术栈为 Spring Boot 3.3、Vue 3、MySQL、Redis，包含股吧采集、舆情分析、行情数据、资金流、财务、回测、Agent 报告、系统运维等模块。

当前项目的问题不是功能太少，而是模块扩展较快，工程基线、安全边界、部署规范和数据可靠性需要先补强。建议先稳定底座，再继续扩展股票分析和 Agent 自动化能力。

## 二、当前项目现状

### 1. 技术栈

- 后端：Spring Boot 3.3.0、Java 17、MyBatis、PageHelper、Redis、MySQL。
- 前端：Vue 3、Vite、Element Plus、ECharts、Axios。
- 部署：Docker Compose、Nginx、MySQL、Redis。
- 测试：已有后端单元测试和前端构建记录。

### 2. 工程规模

- 后端源码约 112 个 Java 文件。
- 前端约 19 个 Vue 页面。
- 后端测试约 15 个 Java 测试类。
- 已有测试报告显示后端 97 个测试通过，前端 Vite 构建通过。

### 3. 当前工作区状态

当前项目存在大量未提交新增和修改文件，说明项目处于快速迭代状态。建议先建立稳定基线，避免后续改动难以回滚和排查。

## 三、优先完善 TOP5

### 1. 安全体系优先加固

当前登录和 token 体系已有骨架，但仍有明显可加强点：

- `AuthController` 中登录参数存在默认兜底值 `admin/admin123`。
- `SecurityServiceImpl` 使用 SHA-256 + salt 保存密码，建议升级为 BCrypt 或 Argon2。
- 当前 token 是 Base64 会话串，并非真正 JWT，但 OpenAPI 配置中标注了 `bearerFormat = JWT`，容易误导。
- 前端 token 存在 localStorage，适合本地 MVP，但如果暴露公网需要改为更安全方案。

建议：

- 移除登录默认账号兜底，必须显式输入用户名和密码。
- 密码哈希改为 BCryptPasswordEncoder。
- token 体系明确为“数据库会话 token”，或真正升级为 JWT + 签名 + 过期校验。
- 登录失败、锁定、刷新 token、退出登录继续保留审计日志。

涉及位置：

- `backend/src/main/java/com/stockbbs/controller/AuthController.java`
- `backend/src/main/java/com/stockbbs/service/impl/SecurityServiceImpl.java`
- `backend/src/main/java/com/stockbbs/config/AppConfig.java`

### 2. API 权限边界收紧

当前 `LocalAuthInterceptor` 只保护部分接口前缀，例如：

- `/api/admin`
- `/api/backup`
- `/api/agent/templates`
- `/api/foundation`
- `/api/system`

问题是大量接口默认未保护，例如采集、回测、Agent 报告、资金流、数据质量等接口如果部署到局域网或公网，存在误操作风险。

建议：

- 默认保护 `/api/**`。
- 明确放行少量公开接口，例如登录、健康检查、只读行情查询。
- 按角色划分权限：`ADMIN`、`RESEARCHER`、`READONLY`。
- 对写操作、采集操作、推送操作、备份恢复操作强制要求 ADMIN。

涉及位置：

- `backend/src/main/java/com/stockbbs/config/LocalAuthInterceptor.java`
- `frontend/src/router/index.js`
- `frontend/src/utils/request.js`

### 3. 数据库迁移机制标准化

当前项目使用 `SqlMigrationRunner` 自动执行 `incremental-platform-v1.sql` 到 `v20.sql`，优点是简单直接，但存在几个问题：

- 自研 SQL 分割器对复杂 SQL、存储过程、触发器支持弱。
- 失败回滚能力有限。
- 迁移记录以脚本名为主，脚本内容变化后的处理不够严格。
- 启动时自动迁移在生产环境存在风险。

建议：

- 引入 Flyway 或 Liquibase。
- 将 `incremental-platform-v*.sql` 迁移到标准 `db/migration/Vxxx__desc.sql` 格式。
- 本地开发允许自动迁移，生产环境改为手动确认。
- 增加迁移前备份脚本和迁移失败恢复文档。

涉及位置：

- `backend/src/main/java/com/stockbbs/config/SqlMigrationRunner.java`
- `backend/src/main/resources/application.properties`
- `incremental-platform-v*.sql`
- `scripts/apply-migrations.sh`

### 4. 工程化验证补齐

当前已有测试，但缺少统一工程化入口。建议补齐：

- 一键验证脚本：后端测试、前端构建、基础静态检查。
- GitHub Actions 或本地 CI 脚本。
- 后端测试覆盖率，例如 JaCoCo。
- 前端 ESLint、Prettier。
- 后端格式化，例如 Spotless 或 Checkstyle。

建议新增命令：

```bash
bash scripts/verify.sh
```

建议验证内容：

```bash
cd backend && mvn test
cd frontend && npm ci && npm run build
```

可进一步补充：

- 后端依赖漏洞扫描。
- 前端依赖审计。
- Docker 镜像构建验证。
- SQL 迁移 dry-run 检查。

### 5. 部署配置安全化

当前 `.env.example` 和 `docker-compose.yml` 默认使用 root/root，MySQL 和 Redis 暴露宿主端口，适合本地调试，但不适合长期运行。

建议：

- 默认数据库账号不要使用 root。
- `.env.example` 中密码改为占位符，不给真实弱口令。
- Redis 开启密码。
- Docker Compose 中 MySQL、Redis 默认不暴露到宿主机，只供后端容器访问。
- Nginx 增加基础安全头。
- 增加生产环境 `.env.prod.example`。

涉及位置：

- `.env.example`
- `docker-compose.yml`
- `nginx.default.conf`
- `docs/本地部署指南.md`

## 四、股票投研能力增强建议

### 1. 个股综合分析页

建议将分散能力聚合为一个个股工作台：

- 实时行情。
- K 线和技术指标。
- 股吧舆情趋势。
- 主力资金和北向资金。
- 财务估值摘要。
- 事件新闻。
- Agent 自动结论。

目标是输入一个股票代码，即可得到完整分析卡片。

### 2. 自选股监控

建议增加自选股监控中心：

- 自选股分组。
- 价格异动提醒。
- 舆情突变提醒。
- 成交量异常提醒。
- 资金流异常提醒。
- 每日收盘复盘。

### 3. Agent 报告自动化

当前已有 Agent 报告中心雏形，建议继续补强：

- 个股日报。
- 自选股日报。
- 板块日报。
- 异动解释。
- 微信/企业微信推送。
- 本地大模型/Ollama 接入。

### 4. 数据源 fallback

建议行情和资讯数据源都做多源路由：

- 新浪行情作为稳定兜底。
- 东方财富作为主数据源或备用数据源。
- 数据源调用统一记录耗时、成功率、错误原因。
- 前端展示数据源健康状态。

### 5. 数据质量评分

建议增加数据质量分：

- 行情延迟。
- 缺失字段。
- 接口失败率。
- 最近同步时间。
- 数据源可用率。

## 五、前端体验优化建议

### 1. 页面信息层级优化

当前功能多，建议首页改为工作台：

- 今日市场概览。
- 自选股异动。
- 舆情热点。
- 数据源健康。
- Agent 最新报告。
- 系统任务状态。

### 2. 大包体积优化

前端构建报告中出现 Element Plus 和 ECharts chunk 较大告警。建议：

- ECharts 按需引入。
- Element Plus 按需导入。
- 路由页面继续保持懒加载。
- 对低频页面拆包，例如系统运维、Agent 中心、回测中心。

### 3. 统一错误体验

建议前端增加：

- 401 自动刷新 token。
- 403 显示无权限说明。
- 接口失败重试按钮。
- 数据为空的占位说明。
- 后端异常 requestId 展示，方便排查。

## 六、后端架构优化建议

### 1. Controller 层瘦身

保持 Controller 只做参数接收、权限检查、结果返回。业务逻辑继续下沉到 Service。

### 2. 统一响应结构

建议所有接口统一返回：

```json
{
  "code": 0,
  "message": "success",
  "data": {},
  "requestId": ""
}
```

这样前端错误处理、日志追踪、Agent 调用都会更稳定。

### 3. 统一异常码

建议增加业务错误码：

- `AUTH_REQUIRED`
- `FORBIDDEN`
- `DATA_SOURCE_FAILED`
- `VALIDATION_ERROR`
- `TASK_RUNNING`
- `EXTERNAL_API_LIMITED`

### 4. 定时任务可观测

建议所有定时任务记录：

- 开始时间。
- 结束时间。
- 耗时。
- 成功/失败。
- 处理条数。
- 错误堆栈摘要。

前端系统运维页可以直接展示。

## 七、建议执行路线

### P0：先稳定项目基线

- 提交或归档当前大量未提交文件。
- 确认当前后端测试、前端构建可重复通过。
- 新增 `scripts/verify.sh`。
- 明确当前版本号和变更记录。

### P1：安全和权限加固

- 移除默认登录兜底。
- 密码哈希升级为 BCrypt。
- 默认保护 `/api/**`。
- 写操作接口强制 ADMIN。
- 修正 OpenAPI token 描述。

### P2：部署和迁移规范化

- `.env.example` 去弱口令。
- Docker Compose 收紧端口暴露。
- 引入 Flyway 或 Liquibase。
- 补充备份恢复流程。

### P3：股票分析产品化

- 做个股综合分析页。
- 做自选股监控和预警。
- 做 Agent 自动日报。
- 接入多数据源 fallback。

### P4：可观测和运营

- 数据源健康页增强。
- 定时任务运行日志增强。
- 异常告警推送到微信/企业微信。
- 增加性能指标和慢接口统计。

## 八、推荐近期任务清单

1. 新建 `scripts/verify.sh`，统一验证后端测试和前端构建。
2. 修改登录逻辑，禁止空请求自动使用 `admin/admin123`。
3. 将密码哈希升级为 BCrypt。
4. 调整 `LocalAuthInterceptor`，默认保护 `/api/**`。
5. 修改 `.env.example` 和 `docker-compose.yml`，去掉弱口令和不必要端口暴露。
6. 增加 `docs/安全部署指南.md`。
7. 梳理 `incremental-platform-v*.sql`，准备迁移到 Flyway。
8. 将 Agent 报告中心接入真实本地模型或可配置接口。
9. 增加个股综合分析页。
10. 增加自选股每日复盘推送。

## 九、一句话结论

Stock-BBS 已经具备本地股票投研平台基础，下一步不要盲目堆功能，应该先把安全、权限、迁移、CI、部署配置打牢，再扩展 Agent 自动报告和股票分析能力。
