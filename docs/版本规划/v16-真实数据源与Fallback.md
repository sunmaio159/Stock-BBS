# v16 真实数据源与 Fallback

## 版本目标

把当前“数据源配置展示 + fallback 演练”升级成“真实主源调用 + 自动切备 + 调用审计”。

## 当前现状

### 已有基础

- 已有数据源管理接口 `backend/src/main/java/com/stockbbs/controller/DataSourceController.java`。
- 已有 fallback 相关接口 `backend/src/main/java/com/stockbbs/controller/EnhancementController.java`。
- 前端已有地基中心和增强中心，可展示源状态、健康、日志。
- 数据源调用日志、健康视图、源配置表相关能力已有骨架。

### 当前问题

- `EnhancementServiceImpl` 的 fallback 主要基于本地表状态路由，未真实发起外部行情调用。
- 真实主源、备源客户端未落地。
- 统一字段映射、超时、限流、失败分级、重试策略尚不完整。
- 当前健康页更像“本地数据表状态展示”，不是实际调用指标体系。

## 本版本需要完成的功能

### 1. 行情真实接入

- 接入实时行情主源。
- 接入实时行情备用源。
- 接入日 K / 历史 K 数据源。
- 支持统一返回平台字段。

### 2. Fallback 机制

- 主源超时/失败自动切换备用源。
- 记录切换原因、切换次数、恢复状态。
- 支持按业务类型配置不同 fallback 策略。

### 3. 数据源治理

- 记录每次调用耗时、状态码、错误信息。
- 数据源成功率/失败率/平均耗时统计。
- 限流配置。
- 失败告警和熔断阈值。

### 4. 前端配套

- 数据源健康页展示真实统计指标。
- 支持查看最近 fallback 事件。
- 支持按业务域查看主/备源配置。

## 建议新增/改造数据表

- `source_field_mapping`
- `source_health_metric`
- `source_failover_event`
- `source_rate_limit_config`
- 如缺失则补强 `source_api_call_log`

## 建议改动文件

### 后端

- `backend/src/main/java/com/stockbbs/service/FoundationService.java`
- `backend/src/main/java/com/stockbbs/service/MarketService.java`
- `backend/src/main/java/com/stockbbs/service/impl/MarketServiceImpl.java`
- `backend/src/main/java/com/stockbbs/service/impl/EnhancementServiceImpl.java`
- 新增 `backend/src/main/java/com/stockbbs/datasource/MarketDataClient.java`
- 新增 `backend/src/main/java/com/stockbbs/datasource/SinaMarketClient.java`
- 新增 `backend/src/main/java/com/stockbbs/datasource/EastmoneyMarketClient.java`
- 新增 `backend/src/main/java/com/stockbbs/datasource/DataSourceRouter.java`

### 前端

- `frontend/src/views/FoundationCenter.vue`
- `frontend/src/views/EnhancementCenter.vue`
- `frontend/src/api/foundation.js`
- `frontend/src/api/enhancement.js`

### SQL

- 新增 `incremental-platform-v16.sql`

## 验收标准

- 查询 `600519`、`000001` 可返回真实行情。
- 主源故障时自动走备用源，且写入 fallback 事件。
- 数据源健康页可展示成功率、失败率、平均耗时。
- 每次真实外部调用都写入调用日志。

## 风险与依赖

- 需确认免费源可用性、频率限制与字段稳定性。
- 本版完成前，后续财务/资金/事件分析仍会受真实数据不足影响。
