# n-12306 参考项目运行手册

> 文档定位：参考项目 `n-12306` 现在怎么跑、实测行为有哪些要注意。只记当前事实；源码设计按能力查 `phaseX-reference.md`，本项目自己怎么跑看 [runbook.md](runbook.md)。Phase 0 跑通过程与冒烟快照见 [change-history/phase0.md](change-history/phase0.md)。

源码路径：`/Users/stephen/Practice/reference/n-12306`（单体版聚合服务 + 独立网关）。脚本默认用 JDK 17.0.21 运行参考项目，路径可用 `N12306_HOME`、`N12306_JAVA_HOME` 覆盖。

## 1. 运行拓扑

```
前端/curl → gateway:9000（JWT 校验 → 注入用户头）→ lb:// → nacos:8848
                                                        ↓
                                          aggregation:9005（用户/购票/订单/支付全模块单进程）
                                                        ↓
                        MySQL:3306（ShardingSphere-JDBC 16 分表）· Redis:6379 · RocketMQ:9876
```

## 2. 中间件容器

> 全部 `--restart no`：Docker 启动后不自动拉起。需要时先 `docker ps` 确认状态；发现未启动（或 Docker Desktop 未运行）时，先提醒用户并询问是否帮忙启动，得到同意后再执行 `docker start`。

| 容器 | 镜像 | 端口 | 凭据/备注 |
|---|---|---|---|
| `mysql-12306` | mysql:8.0 | 3306 | root/root，库 `12306`，utf8mb4 |
| `redis-12306` | redis:7-alpine | 6379 | 密码 123456 |
| `rocketmq-namesrv` | apache/rocketmq:5.3.1 | 9876 | heap 256m |
| `rocketmq-broker` | apache/rocketmq:5.3.1 | 10909-10912 | heap 512m；配置见 [`scripts/n12306/broker.conf`](../../scripts/n12306/broker.conf) |
| `nacos-12306` | nacos/nacos-server:v2.2.3 | 8848/9848/9849 | standalone，JVM 256-512m |

启动全部：`docker start mysql-12306 redis-12306 rocketmq-namesrv rocketmq-broker nacos-12306`（namesrv 要先于 broker）。

- **broker 必须配 `brokerIP1=127.0.0.1`**，`namesrvAddr=host.docker.internal:9876`。否则 broker 把容器内 IP 注册进 namesrv，宿主机应用拿到不可达路由。
- ⚠ 现有 `rocketmq-broker` 容器创建时挂载的是旧路径 `.agents/temp_work/run-ref-12306/rocketmq-01/broker.conf`（该文件仍保留，未删除）。以后重建 broker 容器时改挂 `scripts/n12306/broker.conf`，再删除旧文件。
- 容器未挂数据卷：库数据可随时用 SQL 重导，属可重建状态。

## 3. 编译、导库与启动

```bash
bash scripts/n12306/build.sh              # 编译聚合服务 + 网关（可传 aggregation / gateway 只编一个）
bash scripts/n12306/start-aggregation.sh  # 聚合服务 :9005（注册进 Nacos）
bash scripts/n12306/start-gateway.sh      # 网关 :9000
# 访问一律走 9000
```

导库（库名 `12306`，utf8mb4，root/root）：

- `resources/db/12306-springboot.sql`：建表（140 张，含 16 分表）。
- `resources/data/12306-springboot.sql`：种子数据（站点/车次/座位），**必须导**，否则站点车次全空。

## 4. 排障速查

| 症状 | 原因 / 处置 |
|---|---|
| 乘车人/下单报 `Sharding value null` | 直连了 9005：用户上下文只有网关解析 JWT 后注入请求头 |
| 站点列表返回空 | `safeGet` 把空列表缓存了 15 天：DEL Redis key `index12306-ticket-service:all_station` |
| MQ 延迟消息"没发出去" | `mqadmin topicStatus` 输出被截断误判；延迟级别 N 落在队列 N-1 |
| RocketMQ 路由不可达 | broker.conf 缺 `brokerIP1=127.0.0.1` |
| 参考项目 pom 编译报重复依赖 | pay-service 重复声明已修；升级构建工具可能踩出参考项目旧问题 |

查延迟消息用 `mqadmin topicStatus -t SCHEDULE_TOPIC_XXXX`，延迟级别 N 落在队列 N-1，**不要用 head 截断队列列表**。

## 5. 实测行为与关键认知

1. **数据分两处**：`resources/db/` 只有建表，种子数据在 `resources/data/12306-springboot.sql`（11 站、4 车次 G35/G39/D717/Z284）。t_seat 是区间展开行：G35/G39/D717/Z284 分别 9,600/2,880/15,000/0 行，共 27,480 行；按车次、车厢、座位号去重为 960/960/500/0 个物理座位；车厢表声明容量 960/960/504/504 是另一口径。D717 有重复席别记录，Z284 无座位行（详见 [Phase 1 参考 R19](../phase1-reference.md)）。
2. **认证链路**：`UserTransmitFilter`（`frameworks/bizs/user/.../user/core/`）从 `userId/username/realName/token` 四个请求头读用户，由网关 JWT 过滤器（`TokenValidateGatewayFilterFactory`）校验后注入。直连 9005 无人注入，乘车人/下单报 `Sharding value null`（t_passenger 按 username 分片）。
3. **Nacos 是单体版必需组件**：网关路由全是 `lb://`，依赖注册中心寻址，不可绕过。
4. **RocketMQ 是硬依赖**：下单发延迟关单消息（`OrderServiceImpl.java:181` → `DelayCloseOrderSendProduce`，delayLevel 14 = 10 分钟），另有 5 个 `@RocketMQMessageListener` 消费者；排除自动配置会缺 `RocketMQTemplate` bean。
5. **`safeGet` 负缓存**：空列表也会写缓存（15 天）。空库时启动，站点接口会一直返回空；导库后需 DEL Redis key `index12306-ticket-service:all_station`（`RedisKeyConstant.java:89`）。
6. **证件号校验**：乘车人保存有身份证 GB11643 校验位校验，假号码报"乘车人证件号错误"。
7. **脱敏返回**：乘车人接口返回 `1101**********2029` 格式（idCard/phone 打码）。`PassengerRespDTO` 虽声明 actualIdCard/actualPhone，但默认映射不给它们赋值，列表接口中为 null，没有对应的权限分支；真实资料由 `PassengerActualRespDTO` 接口提供，访问边界见 [Phase 1 参考 R12](../phase1-reference.md)。
8. **查票不按日期过滤**：车次日期固定 2023-06-01，任意 departureDate 都能查到票。
9. **自带缺陷**：`services/pay-service/pom.xml` 曾重复声明 `index12306-cache-spring-boot-starter`（Maven 3.9+ 硬错误），已删第二处。
10. **订单分片一致性**：订单主/子表按复合键 `user_id+order_sn` 分片，同单主子表落同一分片（实测 t_order_10 / t_order_item_10）。

## 6. 尚未验证

- 延迟关单完整周期：10 分钟后消费者自动取消未支付订单。机制代码已确认存在，发送成功后才返回，但没等到消费完成。P4 对照时补验。
- 前端 `console-vue` 未试跑（Node/npm 已就绪）。
- Sentinel / hippo4j 等其余中间件未启用，当前链路不依赖。
