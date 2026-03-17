# 数据血缘系统 MVP

基于 `Spring Boot 2.7 + Vue 3 + Element Plus + G6` 的多 SQL Server 数据血缘平台原型，覆盖：

- 多服务器、多数据库资产管理
- 表级/字段级血缘图谱
- 清洗逻辑、调度频率、任务状态展示
- 表描述、字段解释、指标、主题、来源系统在线编辑
- 变更影响分析、异常中心、历史版本
- SMTP 邮件告警与订阅管理

## 目录结构

- `backend`：Spring Boot 后端 API
- `frontend`：Vue 3 前端页面

## 本地启动

### 1. 启动后端

```bash
cd backend
mvn spring-boot:run
```

默认端口：`8080`

如需接入真实 SMTP，可配置环境变量：

- `SMTP_HOST`
- `SMTP_PORT`
- `SMTP_USERNAME`
- `SMTP_PASSWORD`
- `SMTP_AUTH`
- `SMTP_STARTTLS`

### 2. 启动前端

```bash
cd frontend
npm install
npm run dev
```

默认端口：`5173`

## 当前实现说明

- 当前版本内置了一组 `SQL Server + DolphinScheduler` 演示资产和血缘数据。
- `sources` 与 `harvest` API 已完成接口和演示逻辑，可用于继续接入真实 SQL Server 元数据采集器与 DolphinScheduler 解析器。
- 若未配置 SMTP，邮件发送会自动降级为模拟发送，并保留发送记录。

## 关键页面

- `/dashboard`：资产管理首页
- `/lineage`：血缘探索与在线编辑
- `/changes`：变更中心
- `/history`：历史记录
- `/notifications`：通知订阅

## 已实现的核心 API

- `GET /api/dashboard/summary`
- `GET /api/catalog/servers`
- `GET /api/catalog/databases`
- `GET /api/catalog/tables`
- `POST /api/lineage/graph/table`
- `POST /api/lineage/graph/column`
- `PUT /api/metadata/tables/{tableId}/description`
- `PUT /api/metadata/columns/{columnId}/description`
- `PUT /api/metadata/tables/{tableId}/metrics`
- `GET /api/impact/change-events`
- `GET /api/notifications/messages`
- `POST /api/notifications/test-email`

## 下一步建议

- 用真实 `SQL Server` 采集器替换演示数据源，接入 `sys.tables / sys.columns / sys.sql_expression_dependencies`
- 接入真实 `DolphinScheduler` 元数据库或 OpenAPI
- 增加 `AD/LDAP` 登录与角色权限
- 把平台元数据与历史从内存迁移到 `SQL Server` 平台库
