# v19 Agent 生产链路与知识库增强

## 版本目标

把当前“本地写报告 + 推送日志占位”升级为可调度、可渲染、可推送、可检索、可引用的自动分析生产链路。

## 当前现状

### 已有基础

- 已有 `AgentReportController`、研究服务、增强服务中的 Agent 相关接口。
- `ResearchPlatformServiceImpl` 已可生成个股日报、自选复盘、任务运行、推送日志占位。
- 前端已有 `AgentCenter.vue` 和搜索/知识库展示入口。
- 当前系统已能展示报告列表、Markdown 内容、推送日志、搜索结果与知识片段。

### 当前问题

- Agent 任务虽可运行，但还不是调度式生产链路。
- 报告内容主要为本地模板拼装，未接入真实 LLM 和上下文快照。
- 推送只写本地日志，没有真实交付渠道。
- 搜索和知识库多为 LIKE/轻量检索，RAG 与引用链路尚未建立。
- 报告渲染只有简单 HTML 资产落库，缺少图片化、模板版本、失败重试、质量反馈。

## 本版本需要完成的功能

### 1. Agent 生产能力

- Agent 定时调度。
- Agent 上下文快照。
- Prompt 模板版本管理。
- LLM 调用日志。
- 报告质量评分。
- 失败重试与重跑入口。

### 2. 报告资产能力

- Markdown 生成。
- HTML 渲染。
- 截图生成图片。
- 报告资产路径管理。
- 按报告类型、股票、时间筛选。

### 3. 推送能力

- 微信/企微 webhook 推送。
- 推送失败原因记录。
- 手动重试。
- 推送渠道配置。

### 4. 搜索与知识库增强

- 文档统一入库。
- 文档去重与切片。
- 股票/行业/事件标签。
- 点击日志。
- 向量索引状态。
- RAG 查询日志与引用来源。

## 建议新增/改造数据表

- `agent_schedule`
- `agent_context_snapshot`
- `agent_llm_call_log`
- `agent_report_render_log`
- `agent_delivery_channel`
- `agent_delivery_log`
- `agent_report_feedback`
- `search_document_tag`
- `search_click_log`
- `knowledge_embedding`
- `rag_answer_log`
- `rag_citation`

## 建议改动文件

### 后端

- `backend/src/main/java/com/stockbbs/controller/AgentReportController.java`
- `backend/src/main/java/com/stockbbs/service/ResearchPlatformService.java`
- `backend/src/main/java/com/stockbbs/service/impl/ResearchPlatformServiceImpl.java`
- `backend/src/main/java/com/stockbbs/service/impl/EnhancementServiceImpl.java`
- 新增 `backend/src/main/java/com/stockbbs/service/AgentOrchestrationService.java`
- 新增 `backend/src/main/java/com/stockbbs/service/impl/AgentOrchestrationServiceImpl.java`
- 新增 `backend/src/main/java/com/stockbbs/service/ReportRenderService.java`
- 新增 `backend/src/main/java/com/stockbbs/service/PushDeliveryService.java`

### 前端

- `frontend/src/views/AgentCenter.vue`
- `frontend/src/views/EnhancementCenter.vue`
- `frontend/src/api/research.js`
- `frontend/src/api/enhancement.js`

### SQL

- 新增 `incremental-platform-v19.sql`

## 验收标准

- 可手动和定时运行一个个股日报 Agent。
- 可生成 Markdown、HTML、图片三种报告资产。
- 可推送到真实微信/企微渠道。
- 失败任务和失败推送均可查看原因并重试。
- 搜索结果可作为报告引用来源，保留引用记录。

## 风险与依赖

- 依赖 `v15` 的权限审计，否则 Agent 调度与推送缺少安全控制。
- 若 LLM 接入策略不明确，建议先完成“上下文、模板、渲染、推送”基础设施，再接模型。
