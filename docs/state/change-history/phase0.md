# Phase 0 阶段总结：环境搭建 + 试运行参考项目 12306（2026-11-11）

> **定位**：Phase 0 阶段的经历总结，记录本次从零把参考项目试运行起来的重要信息（不记流水账）。新会话在用户要求回顾 Phase 0 / 试运行参考项目经历时，读取本文件即可获得必要上下文；当前最新状态与活跃坑以 `docs/state/AI_CONTEXT.md` 为准，完整过程细节（含排障流水）在 `docs/archive/env-setup-notes.md` 与 `docs/archive/run-ref-12306-notes.md`。

参考项目：`/Users/stephen/Practice/reference/12306`（nageoffer index12306，单体版聚合服务 + 独立网关）。

---

## 1. 开发环境最终形态

| 项 | 值 |
|---|---|
| JDK | 17.0.21 (Temurin)，SDKMAN 标识 `17.0.21+9-tem` |
| Maven | 3.10.0（SDKMAN）；`~/.m2/settings.xml` central → 阿里云镜像 |
| SDKMAN | 5.24.0，legacy bash 模式；健康检查已关（`sdkman_healthcheck_enable=false`） |
| bash | 系统 3.2 不可动（SIP）；`~/tools/bash5/bin/bash` = 5.3.0 源码编译，zsh alias 指向 |
| Docker | CLI 29.9.2；Registry Mirror = `docker.m.daocloud.io`（已配 Docker Desktop） |
| Node/npm | v26.12.0 / 11.20.0（无 yarn，npm 替代） |
| 代理 | Clash `http://127.0.0.1:7897` |

### 环境踩坑与解法

1. **SDKMAN 要求 Bash 4+** → 用源码编译 bash5 跑安装器。
2. **安装器经代理 SSL 中断**（curl 35）→ 手动补 `var/version`=5.24.0、`var/version_native`=0.8.0 修复 legacy 模式。
3. **大文件下载**（Adoptium JDK 180MB 等）走代理极慢易断 → **清华 TUNA 镜像直连**秒下（Adoptium/GNU 路径都有）。
4. **手动注册 JDK 进 SDKMAN**：TUNA 包解压，`Contents/Home/` 内容拷入 `~/.sdkman/candidates/java/<标识>/`，`sdk default java <标识>` 即等价原生安装。
5. **Homebrew 不可用**：Intel macOS 降为 Tier 3（2027-09 停止），装工具走 tarball/MacPorts/源码。

### Windows 迁移 checklist（Phase 1 建骨架时落实）

- 仓库四件套：`.gitattributes`（统一 LF）、`.gitignore`、Maven Wrapper（`mvnw`）、`docker-compose.yml`
- 文件名不做"仅大小写"改名；不硬编码绝对路径；中间件全容器化；`.sh` 用 WSL/Git Bash

---

## 2. 参考项目运行基线（最终形态）

```
前端/curl → gateway:9000（JWT 校验 → 注入用户头）→ lb:// → nacos:8848
                                                        ↓
                                          aggregation:9005（用户/购票/订单/支付全模块单进程）
                                                        ↓
                        MySQL:3306（ShardingSphere-JDBC 16 分表）· Redis:6379 · RocketMQ:9876
```

### 容器清单（全部 `--restart unless-stopped`）

| 容器 | 镜像 | 端口 | 备注 |
|---|---|---|---|
| `mysql-12306` | mysql:8.0 | 3306 | root/root，库 `12306`，utf8mb4 |
| `redis-12306` | redis:7-alpine | 6379 | 密码 123456 |
| `rocketmq-namesrv` | apache/rocketmq:5.3.1 | 9876 | heap 256m |
| `rocketmq-broker` | apache/rocketmq:5.3.1 | 10909-10912 | heap 512m；broker.conf 见 `.agents/temp_work/run-ref-12306/rocketmq-01/` |
| `nacos-12306` | nacos/nacos-server:v2.2.3 | 8848/9848/9849 | standalone，JVM 256-512m |

- **RocketMQ broker 必须配 `brokerIP1=127.0.0.1`**（否则容器内 IP 注册进 namesrv，宿主机应用拿到不可达路由）；`namesrvAddr=host.docker.internal:9876`。
- 未挂数据卷：数据可随时 SQL 重导，保持最小配置。

### 启动方式

```bash
bash .agents/temp_work/run-ref-12306/app-start-05/run.sh      # 聚合服务 :9005
bash .agents/temp_work/run-ref-12306/gateway-start-01/run.sh  # 网关 :9000
# 访问一律走 9000
```

### 编译命令（改动参考项目后）

```bash
mvn -pl services/aggregation-service -am clean package -DskipTests
mvn -pl services/gateway-service -am clean package -DskipTests
```

### 导库

- `resources/db/12306-springboot.sql`：建表（140 张，含 16 分表）
- `resources/data/12306-springboot.sql`：**种子数据（站点/车次/座位），必须导**，否则站点车次全空
- 库名 `12306`（utf8mb4），root/root

### 排障速查

| 症状 | 原因 / 处置 |
|---|---|
| 乘车人/下单报 `Sharding value null` | 直连了 9005：用户上下文只有网关解析 JWT 后注入请求头 |
| 站点列表返回空 | `safeGet` 负缓存了空结果：DEL Redis key `index12306-ticket-service:all_station` |
| MQ 延迟消息"没发出去" | `mqadmin topicStatus` 输出被截断误判；延迟级别 N 落在队列 N-1 |
| RocketMQ 路由不可达 | broker.conf 缺 `brokerIP1=127.0.0.1`（容器内 IP 注册进了 namesrv） |
| 参考项目 pom 编译报重复依赖 | pay-service 重复声明已修；升级构建工具可能踩出参考项目旧问题 |

---

## 3. 参考项目关键认知（自建时的重点参照）

1. **数据分两处**：`resources/db/` 只有建表（140 张，含 16 分表），**种子数据在 `resources/data/12306-springboot.sql`**（11 站、4 车次 G35/G39/D717/Z284、27480 座位）。只导前者服务能起但站点/车次全空。
2. **认证链路**：`UserTransmitFilter`（`frameworks/bizs/user/.../user/core/`）从 `userId/username/realName/token` 四个**请求头**读用户——由网关 JWT 过滤器（`TokenValidateGatewayFilterFactory`）校验后注入。直连 9005 无人注入 → 乘车人/下单报 `Sharding value null`（t_passenger 按 username 分片）。
3. **网关路由全是 `lb://`** → 依赖注册中心寻址，**Nacos 是单体版必需组件**，不可绕过（nacos-discovery 不是 cloud 版残留，是架构必需）。
4. **RocketMQ 是硬依赖**：下单发延迟关单消息（`OrderServiceImpl.java:181` → `DelayCloseOrderSendProduce`，delayLevel 14 = 10 分钟）+ 5 个 `@RocketMQMessageListener` 消费者；排除自动配置会缺 `RocketMQTemplate` bean。
5. **`safeGet` 负缓存**：空结果也写缓存（ADVANCE_TICKET_DAY 天）。空库时启动 → 站点接口一直返回空；修复后需 DEL Redis key `index12306-ticket-service:all_station`（`RedisKeyConstant.java:89`）。
6. **证件号校验**：乘车人保存有身份证 GB11643 校验位校验，假号码报"乘车人证件号错误"。
7. **脱敏返回**：乘车人接口返回 `1101**********2029`（idCard/phone 打码，另有 actualIdCard/actualPhone 明文字段按权限）。
8. **演示数据特点**：车次日期固定 2023-06-01，任意 departureDate 可查到票（查票不过滤日期）。
9. **参考项目自带缺陷**：`services/pay-service/pom.xml` 曾重复声明 `index12306-cache-spring-boot-starter`（Maven 3.9+ 硬错误），已删第二处——升级构建工具可能踩出参考项目的旧问题。
10. **分片一致性**：订单主/子表按复合键 `user_id+order_sn` 分片，同单主子表落同一分片（实测 t_order_10 / t_order_item_10）。

---

## 4. Docker 镜像获取（国内网络）

- Docker Desktop 已配 `"registry-mirrors": ["https://docker.m.daocloud.io"]`，**标准名直拉**（曾有一次残留 GUI 代理 `192.168.65.1:3128` 导致 `proxyconnect` 失败，已清理）。
- 备用路径：`docker pull docker.m.daocloud.io/<repo>:<tag>` + `docker tag`。
- 大镜像（rocketmq ~1.25GB / nacos ~385MB）拉取+解压在 Intel Mac 上需数分钟，解压阶段看似无进度属正常。

---

## 5. 冒烟验证快照（2026-11-11 16:44，全走网关 9000，10/10 通过）

| # | 项 | 结果 |
|---|---|---|
| 1 | 注册 smoke2026 | ✅ |
| 2 | 重复注册拦截 | ✅ A006006"用户名已存在" |
| 3 | 登录（JWT+Redis） | ✅ |
| 4 | 查票 G35 北京南→南京南 | ✅ 余票/价格正常 |
| 5 | station/all | ✅ 11 站（负缓存修复后） |
| 6 | 乘车人增/查 | ✅ 脱敏返回 |
| 7 | 下单 | ✅ orderSn=757462249451904569024，商务座 01 车 01A，186400 分 |
| 8 | 库存扣减 | ✅ 商务座 10→9 |
| 9 | 订单落库 | ✅ t_order_10 + t_order_item_10 |
| 10 | MQ 延迟消息 | ✅ SCHEDULE_TOPIC_XXXX 队列 13 offset=1 |

⭐ 查延迟消息用 `mqadmin topicStatus -t SCHEDULE_TOPIC_XXXX` 时，延迟级别 N 落在队列 N-1，**别用 head 截断队列列表**（首次误判"没发出去"即此因）。

---

## 6. 未决事项

- [ ] 延迟关单完整周期未验（10 分钟后消费者自动取消未支付订单；机制代码已确认存在且发送成功才返回）。
- [ ] 项目 `AGENTS.md` 的 `## 开发环境` 4 行结论待用户确认后写入。
- [ ] 前端 `console-vue` 未试跑（Node/npm 已就绪）。
- [ ] Sentinel / hippo4j 等其余中间件未启用（当前链路不依赖）。
