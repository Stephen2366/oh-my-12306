# Design

## Context

- **既定要求**见 [roadmap](../../../../docs/phase1-roadmap.md) §2–4、§5 P1-1 与 P1-2/3/5 的交接、§6，三项选择见 [用户确认记录](../../../../docs/notes/p1-1-project-foundation-notes.md)。
- **仓库现状**见根目录 .gitattributes、.gitignore、[runbook](../../../../docs/state/runbook.md) 和 [参考环境](../../../../docs/state/n12306-runbook.md) §2。已有 LF、cmd 的 CRLF 例外和 .env 忽略规则。参考容器占用 3306、6379，参考库名为 12306。
- **参考源码**以下路径相对 n-12306，类名对应 [参考导航](../../../../docs/phase1-reference.md) R01–R04、R07。以下“采用”均为本项目设计。

## Goals / Non-Goals

让两个业务模块独立接入同一启动及 Web 入口。正式运行只开放健康检查。异常探针、违规样例、测试表和种子限测试范围。业务认证、用户上下文、业务表及数据生成由各自里程碑交付。

## Decisions

### 1. 构建与装配

参考根 pom.xml 默认跳过测试且 compile 绑定 Spotless apply，Wrapper 指向 3.9.2。采用根父 POM 聚合四个模块，继承 [Boot 3.5.16](https://central.sonatype.com/artifact/org.springframework.boot/spring-boot-dependencies/3.5.16) 管理依赖，Java release 21，仅 app 重打可执行 jar。提交 mvnw、mvnw.cmd 和 .mvn/wrapper 配置，固定 [Maven 3.10.0](https://maven.apache.org/docs/3.10.0/release-notes.html)，保留默认测试和源码只读构建。

参考 dependencies/pom.xml 管理 MyBatis-Plus 3.5.3.1 和 JJWT 0.9.1，JWTUtil 使用旧签名 API。按 3A 在父 POM 集中锁定以下版本，发布依据见链接，兼容性以实际构建和启动为准。

| 依赖 | 决定 |
| --- | --- |
| [mybatis-plus-spring-boot3-starter 3.5.14](https://central.sonatype.com/artifact/com.baomidou/mybatis-plus-spring-boot3-starter/3.5.14) | app 装配，业务模块使用同版 core。按 R04 和 roadmap §2 使用数据库自增，DTO 显式转字符串。参考 MybatisPlusAutoConfiguration 注册雪花生成器，MyMetaObjectHandler 更新走 strictInsertFill，本期不引入全局填充或逻辑删除基类。 |
| [JJWT 0.13.0](https://github.com/jwtk/jjwt/releases/tag/0.13.0) | 仅管理 jjwt-api、jjwt-impl、jjwt-jackson，P1-2 在 user 引用，后两者运行时加载。 |
| [archunit-junit5 1.4.1](https://github.com/TNG/ArchUnit/releases/tag/v1.4.1) | app 测试作用域，可同时检查两个模块。 |

参考 aggregation-service 的 POM 和 AggregationServiceApplication 聚合多个域，UserRemoteService 通过 Feign 指向 application.yaml 的本机 remote-url。沿用聚合扫描，改为同进程 Java 调用。app 依赖 user、ticket 和 common，两个业务模块各自只依赖 common 这一项目模块。common 放纯 Java 返回体、错误定义和业务异常，app 负责 Web 映射和装配。

### 2. 两种越界分别检查

采用业务域根包下 api（接口及 DTO）和 internal（含实体、Mapper、实现），以包标记定位扫描范围。相较每域再拆 API jar，四模块减少空工程，代价是编译可见性需额外约束。app 的 ArchUnit 测试导入生产字节码，按来源域与目标包检查依赖方向、外部对 internal 的引用及 api 签名泄漏。装配用包扫描，避免直接引用实现。用测试源模拟 ticket 引用 user 内部类，让同一规则产生可断言的违规，正常检查不导入夹具。

Java 依赖图看不到 SQL 字符串。业务物理表按域使用 user_、ticket_ 前缀，映射集中在所属域 Mapper。构建测试检查显式表映射、Mapper 注解及 XML 中的表标识符（含 JOIN、反引号和库名前缀），遇外域前缀报告文件或方法及表名。业务 SQL 固定表名，禁止动态拼表名、绕过 Mapper 直连 JDBC，由同组检查约束。测试用同域 SQL 和跨域 SQL 验证规则。此约定利用项目可控的命名和访问入口，避免维护通用 SQL 解析器或引入多数据源。迁移由 app 统一执行，独立于业务查询。

### 3. 本地启动与数据交接

参考聚合配置使用 ShardingSphere 和 database.emv。采用直接 MySQL 数据源、Boot 管理的 Connector/J、flyway-core、flyway-mysql、Redis starter。根 Compose 用项目独立服务和卷、回环端口 13306/16379，MySQL 库 oh_my_12306。根 .env.example 给出 DB、Redis 密码及 JWT_SECRET 示例，Compose 读取 .env，应用从仓库根以 Spring 外部配置导入同一文件，环境变量优先。JWT 密钥由签发功能消费。

配置后执行 docker compose up -d，再执行 bash scripts/start.sh。脚本在仓库根等待 Compose 健康检查通过（有界等待），执行 ./mvnw -pl app -am package 并 exec java -jar app/target/app.jar，固定 app 构件名，任一步失败非零退出。构建默认跑快速测试，真实库验证独立触发，避免启动写测试数据。Windows 用 Git Bash 或 WSL。

选择 Flyway 统一加载 app 的 classpath:db/migration，按全局递增版本 V<n>__<domain>_<purpose>.sql 管理，合入时取下一版本。相比另跑导入脚本，建表与种子先后顺序和重启去重共享同一历史。P1-5 从可读定义脚本生成版本化种子 SQL，变更新增版本。P1-1 正式空库允许只有 Flyway 历史表。测试在独立库用相同启动配置及测试资源提供建表和种子两个版本，重复启动应用上下文核对历史与数据。迁移失败阻断启动，保留原始诊断，禁止自动清库。

GET /health 由 app 返回应用已启动状态，避免引入另一种响应结构。Redis 连通性由真实应用连接执行 PING 单独证明，健康请求不依赖 Redis，符合 P1-3 的公开接口故障边界。

### 4. 同一条错误处理路径

参考 frameworks/convention 的 Result、BaseErrorCode 与 frameworks/web 的 Results、GlobalExceptionHandler。保留字符串成功码和三字段，省去构造器未填的 requestId。参考处理器只单列请求体校验和业务异常，getUrl 拼接查询串，网关 TokenValidateGatewayFilterFactory 单独设 401。按 2A 由 common 定义错误类别、稳定码和安全提示，app 单点映射到 [HTTP 契约](specs/http-response/spec.md)。领域码绑定类别，避免按文案推断状态。Controller 和 MVC 拦截器 preHandle 抛同类异常，交由全局 Advice 构造带状态的响应。以测试拦截器验证，P1-3 接入实际认证。

参考 UserInfoController.register 有 @Valid，UserRegisterReqDTO 缺字段约束，责任链只判 null。采用 Validation starter、DTO 字段约束配合 @Valid、MVC 原生方法参数校验。分别处理 MethodArgumentNotValidException、HandlerMethodValidationException 的输入分支、消息不可读、缺参和类型转换错误。保留 MVC 自身 404、405、415 等状态并统一 JSON（分别用 NOT_FOUND、METHOD_NOT_ALLOWED、UNSUPPORTED_MEDIA_TYPE），避免兜底改成 500。未知异常只在 Web 边界转换，内部保留原因。日志仅取方法、路由模板、错误码及异常类型和安全栈位置，避免原始路径、查询串、请求内容、异常消息和被拒绝值。用受控提示替代异常文本。

## Risks / Trade-offs

- 空业务模块可能让架构检查空跑 → 生产包标记和故意违规夹具共同验证，表检查覆盖独立 SQL 路径。
- 测试数据混入正式包 → 测试资源独立，正式 clone 验收查库确认隔离。
- 仅凭 HTTP 200 无法证明连接了正确容器 → 同一次验收核对独立库、迁移历史、Redis PONG 与参考容器共存。执行前遵守 runbook 的容器启动授权。聚焦验证分工见 tasks，复用启动构建结果。
