# P1-1 工程骨架与接口约定

## 规划决策 · 2026-12-17

- 现状核对见 [设计](../../openspec/changes/archive/2026-12-24-p1-1-project-foundation/design.md)。提案前无活动 change 和主规格，仓库已有换行、忽略规则和参考脚本，尚无应用代码或测试。
- 用户确认 1A。P1-1 交付一条启动命令和迁移能力，用隔离测试库的真实建表及种子 SQL 验收。提前引入正式模板会改变 P1-5 范围。P1-2 接入账号表，P1-5 接入正式模板表和种子，届时须用原命令验收正式导入。
- 用户确认 2A。客户端以 HTTP 状态分流，以业务码定位原因，避免业务失败仍以 200 返回。映射见 http-response。
- 用户确认 3A。MyBatis-Plus 保留常用 CRUD 与手写 SQL，JJWT 沿用参考技术路线，减少原生 MyBatis 样板和引入完整安全组件的成本。P1-1 锁版本，签发与认证分别由 P1-2、P1-3 接入。
- 本轮仅规划。发布资料可证明版本存在，依赖组合、容器与接口行为由实施验收证明。

## 实施开工

- 本机 Java 21.0.13.1、Maven 3.10.0，Docker socket 未出现，已按 runbook 请求启动许可。OpenSpec 为 0/12，待联合验收后按证据勾选。
- 回查 R01–04、R07 对应的聚合启动类、POM、Result、GlobalExceptionHandler、注册 DTO、元数据填充和 JWTUtil。复用参考仓库 Apache Wrapper 脚本与配套 jar，改分发版本。沿用组件聚合与业务码分层，关闭跨进程依赖，保留默认测试。Java 类型边界与映射 SQL 需独立验证。

## 构建与接口实现

- Application 放在 com.ohmy12306 根包，复用 Boot 组件及 Mapper 自动扫描。ArchUnit 正常导入排除测试类，反例单独导入，覆盖 ticket 持有 user 实现、泛型签名泄漏和直接 JDBC。读取业务模块 target/classes 里的映射注解和 XML，检查固定表名归属；规则针对项目 Mapper 约定，不充当任意 SQL 解析器。
- Result record 只输出三个字段，ID 在 DTO 处转字符串。异常处理只记录匹配模板、异常类型与栈位置。输入校验和返回值校验分开处理，后者是服务端错误。测试使用 MVC 切片，只有测试类路径才加载探针。
- 下载源预检通过，未执行实际构建及容器验收。

## 启动与隔离

- Compose 采用回环端口和项目卷，MySQL 用业务账号 TCP 查询判断初始化完成。测试通过脚本建随机库并单库授权，V1/V2 正常迁移，第三版故意引用不存在的列。正式 jar 不携带测试资源。
- docker compose --env-file .env.example config --quiet 通过；git check-ignore 确认 .env 被忽略，git check-attr 确认 mvnw LF、cmd CRLF，Unix 脚本可执行。尚未验证运行时行为。

## 冷启动 checkpoint · 2026-12-18

- 1–3 组代码、夹具、脚本和 runbook 已写入。等待 4.1/4.2 的实际证据再勾选。Docker Desktop 尚未启动，已发起启动授权请求，未启动任何容器。
- 临时根目录 `.agents/temp_work/p1-1-project-foundation/acceptance/`。在独立 snapshot 仓库保存当前实现，使用 git clone --no-local 创建 clone，主仓库暂存区及历史未变。clone 内 mvnw 模式 100755，PATH 只有 JDK、系统工具及 Docker，command -v mvn 未找到命令。MAVEN_USER_HOME 指向本次空 maven/，首次分发下载日志 wrapper.log。
- 真实依赖尚未就绪，先用同一 clone 的 Wrapper 解析依赖并编译到 test-compile，不另跑快速测试。风险是首次下载耗时、依赖组合及测试源码尚未验证。待查退出码与日志，按实际结果修正；有容器许可后用同一 clone 启动构建执行快速组、验正式库和健康，再运行隔离集成组。全部通过后执行 finish-module、finish-docs。

- 后台任务 **运行中，待检查**。工作目录 `.agents/temp_work/p1-1-project-foundation/acceptance/`，命令 `/bin/bash cold-build.sh`，PID 10243（build.pid）。等待 PID 7711 的 Wrapper 首次下载结束后在 clone 中执行 `./mvnw -B -ntp -pl app -am test-compile`。日志 `wrapper.log`、`build.log`，退出码 `build.exit`，完成标记 `build.done`，均相对于该目录。启动预检确认后台 PID 和首行日志，尚无编译结论。

## 根包与模块坐标

- 冷启动任务已完成，build.done 存在，build.exit 为 0。Wrapper 自行下载 Maven 3.10.0，原快照 test-compile 成功。后续联合验收须从最新工作区重新制作 clone，可复用已下载的分发缓存。
- 按用户要求统一使用 com.ohmy12306 作为 Java 根包和 Maven groupId，生产与测试目录、跨模块引用、ArchUnit 扫描和响应泄漏断言同步更新。主工作区 Wrapper 离线 test-compile 成功，BoundaryTest 2/2 通过，包含两个域加载及越界反例。证据在 acceptance/com-compile.log、com-boundary.log。其他验收仍待执行。

## 真实环境续接

- 用户要求继续依赖与 Docker 验收。Docker Desktop 已启动，确认参考 MySQL、Redis 均已停止且镜像本地可用。沿用已验证的 Wrapper 3.10.0 分发，最新工作区独立快照放在 acceptance/ 下的 oh-my-12306，保留主仓库 Git 状态。使用同名 Compose 项目与主仓库本地随机 .env，便于验收后直接使用。
- 两套容器同时运行。参考 MySQL 3306 查到库 12306，参考 Redis 6379，本项目 Compose 新建独立卷并在 127.0.0.1:13306、16379 健康。最新 clone PATH 无 mvn。启动构建中 BoundaryTest 2、TableBoundaryTest 2、WebContractTest 3 合计 7/7 通过。包含校验、拦截器、敏感输入与日志检查，见 acceptance/start.log。
- 4.1 复用空缓存首次下载记录 wrapper.log（3.10.0）。新 clone 在无系统 Maven 的 PATH 下执行 docker compose up -d、bash scripts/start.sh，BUILD SUCCESS，com.ohmy12306.Application 启动。git status --porcelain 为空。匿名 GET /health 得 HTTP 200、{"code":"0","message":"成功","data":{"status":"UP"}}（health.txt）。查库 oh_my_12306 仅 flyway_schema_history，0 条历史。首次业务迁移和 Mapper 尚未提供，启动日志相应警告符合范围。
- 4.2 同批容器中 bash scripts/test-bootstrap.sh 退出 0，BootstrapIT 1/1 通过（it.log）。fixture_378bb17facb6a9f3 首次应用 V1、V2，只有 seed，应用连接 Redis PING 得 PONG。追加 added 后重启无需迁移，前后成功版本均为 1、2，行均为 seed、added。V3 的 missing_column 在 MySQL 触发错误并阻止上下文启动，断言通过。现场保留在独立库。未触碰参考数据。

## finish-module

- 12/12 项已逐项核对并回查 CLI，严格校验通过。审查 30 个自有源码、构建、配置、脚本和 SQL 文件（排除生成的 Wrapper），按文件计补充 6 个，仍缺 0 个。补写业务 POM 职责、根包扫描、字节码检查、重启隔离和授权转义说明。只改注释与文档，复用现有验证。
- 固定表名规则检查常见 Mapper 写法，不能当作数据库权限隔离或任意 SQL 解析器。正式模板接入保留账本。真实验收在 macOS 完成，Windows 仅核对脚本和换行规则。

## finish-docs 执行清单

- [x] 有“简述”和“先用大白话讲”，准确说明问题、方案、价值和边界。
- [x] “这次做了什么”先有一段概览，再有至少 3 条一级编号 `1.`、`2.`、`3.`。
- [x] “这次做了什么”的每个编号点都交代：原问题/影响、关键概念的通俗解释、如何解决、重要取舍；不适用项可以省略，根据实际情况调整。
- [x] 每个编号点没有挤成一个无断点大段：编号下先写一句可独立成立的结论，再用 `- **小标题**：` 或分段落拆分不同主题；任何自然段超过约 4 行、或包含 3 个以上独立主题时必须拆分。
- [x] 需要对照的数字（A/B 结果、覆盖率、pass 数）优先用列表或表格呈现，不埋在长句中间。
- [x] 新概念存在时已用通俗语言解释；没有新增概念时不强行编造。
- [x] “代码阅读路线”是按真实调用或数据流组织，不止说明“看什么”，还需要说明“为什么/解决了什么”
- [x] 有“设计要点”
- [x] “有面试价值的亮点”有可背、可独立展开的亮点。
- [x] “有面试价值的亮点”只讲能在面试中拿得出手的、能让面试官认可能力的，禁止强行凑数。
- [x] 追问优先围绕亮点展开，没有强行凑数的低价值问题和回答。
- [x] “验证与下一步”只引用 notes 中的真实验证快照。
- [x] 复制命令安全、可重复，并标明必要前置条件。
- [x] change 记录的各个小节的文本都要用 `**...**` 加粗标出“服务于扫读抓重点”的关键词或关键短句。

完整回读后核对通过。三项工作各有结论与分点，五步阅读路线与源码相符，两条亮点和三条追问有对应测试或局限依据。表中数字与启动、集成记录一致，命令标明已有配置及保留测试库。检查了英文术语、重点标注与分段，未发现需要补写的缺项。git diff --check 通过。

### 2026-12-25 · 按新版 finish-docs 重写

- [x] 核对[新版复盘](../dev-log.md#-p1-1让车票系统第一次启动)与归档设计、启动脚本、模块依赖、异常处理器和测试源码。区分容器就绪、应用连接与健康请求，说明固定表名检查的适用范围。
- [x] 复用「真实环境续接」中的快速测试 7/7、健康请求 200 和 BootstrapIT 1/1。区分项目库与隔离库、测试探针与正式接口，注明可选集成脚本保留测试库。此次仅更新复盘，未重跑服务和测试。
