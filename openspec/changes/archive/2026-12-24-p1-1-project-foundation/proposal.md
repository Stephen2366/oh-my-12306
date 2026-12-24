# Proposal

## Why

P1-2 账号和 P1-5 基础数据都需要可重复的数据库初始化、明确的模块边界和稳定的 HTTP 契约。当前仓库只有工程约定与参考脚本，P1-1 先提供两条业务线共用的起点。

## What Changes

- 建立 Java 21、Spring Boot 3.5.16 四模块单体，固定 Wrapper 和依赖版本，构建时检查跨域访问。
- 提供独立 MySQL、Redis 和一条应用启动命令，自动执行版本化建表、种子导入并提供公开健康检查。
- 统一成功和失败 JSON、HTTP 状态、声明式校验、异常处理与敏感信息保护。
- 按用户确认的范围，用隔离测试数据在真实 MySQL 验证迁移与重启。正式账号表归 P1-2，模板表和种子归 P1-5，沿用同一启动入口。

## Capabilities

### New Capabilities

- `module-boundaries` 约束模块依赖、对外 Java 接口与表归属。
- `application-bootstrap` 约定可复现构建、环境隔离、初始化与健康检查。
- `http-response` 约定 Web 响应、错误分类、校验与安全输出。

### Modified Capabilities

## Impact

涉及根构建、app、common、user、ticket、Compose、启动脚本与本项目 runbook。唯一新增的正式 HTTP 入口是健康检查。范围依据为 [Phase 1 路线图](../../../../docs/phase1-roadmap.md) §3–§6 和 [决策记录](../../../../docs/notes/p1-1-project-foundation-notes.md)。
