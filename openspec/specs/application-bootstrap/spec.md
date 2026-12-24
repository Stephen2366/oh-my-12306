# application-bootstrap Specification

## Purpose

让开发者从全新检出的仓库启动一个独立应用，自动完成数据库初始化。换机器或重复启动时沿用同一入口，保留已有数据并能确认服务可访问。

## Requirements

### Requirement: 可复现构建
仓库 SHALL 提供固定 Maven 3.10.0 的 Unix 和 Windows Wrapper，在 Java 21 下构建 Spring Boot 3.5.16 应用，固定 BOM 外直接依赖版本，默认执行测试。

#### Scenario: 无系统 Maven
- **WHEN** 新检出环境有 JDK、可访问下载源，PATH 中没有 mvn 且 Wrapper 分发缓存为空
- **THEN** Wrapper 自行取得指定版本并完成多模块构建，源码保持不变

### Requirement: 独立本地环境
项目 SHALL 使用独立的 MySQL 8.0 和 Redis 7，数据库密码、Redis 密码与 JWT 密钥由环境或未跟踪的本地配置提供，仓库仅提供示例。

#### Scenario: 两个项目并行
- **WHEN** 参考容器已运行，开发者按示例配置本地环境并执行 docker compose up -d
- **THEN** 本项目可通过 13306 访问独立库 oh_my_12306，通过 16379 访问独立 Redis，参考实例继续使用 3306 和 6379

### Requirement: 启动自动初始化
应用 SHALL 在一条启动命令内按版本先建表再导入相应种子，只执行尚未应用的迁移，迁移失败时启动失败。

#### Scenario: 从空库启动
- **WHEN** Compose 启动后从空库执行启动命令
- **THEN** 所有随应用提供的迁移成功后应用可访问，正式库仅含迁移元数据及已交付业务对象

#### Scenario: 同一版本重复启动
- **WHEN** 在包含建表与种子迁移的真实 MySQL 库上再次启动相同版本
- **THEN** 已执行版本不重复应用，种子行数和内容不变，已有其他数据保留

### Requirement: 公开健康检查
应用 SHALL 提供无需凭证的 GET /health，用统一响应报告应用启动状态。

#### Scenario: 应用已启动
- **WHEN** 客户端不携带认证信息请求 GET /health
- **THEN** 返回 HTTP 200 和 JSON {"code":"0","message":"成功","data":{"status":"UP"}}
