# 跑通参考项目 notes（run-ref-12306）

## 目标
把 `/Users/stephen/Practice/reference/n-12306`（nageoffer index12306 单体版）在本机跑起来，冒烟"注册→查票→下单"。

## Checkpoint @ 启动 Maven 后台编译（2026-11-11 14:57）

### 已完成
1. **中间件（Docker 容器，已验证）**：
   - `mysql-12306`：mysql:8.0，3306，root/root，utf8mb4，库 `12306` 已建 + `resources/db/12306-springboot.sql` 导入成功（140 张表，4.9s）
   - `redis-12306`：redis:7-alpine，6379，密码 123456，PONG
   - 未挂数据卷（named volume）：数据可随时用 SQL 重导，保持最小配置
2. **镜像来源决策**：Docker Desktop 配了一个失效代理（192.168.65.1:3128 连不上），Docker Hub 直拉超时 → 改用 **DaoCloud 镜像源** `docker.m.daocloud.io/library/...` 拉取后 `docker tag` 成标准名（mysql:8.0 / redis:7-alpine）。后续拉镜像沿用此路径；根治要改 Docker Desktop 的 Proxy 设置或换 Clash 7897，待定。

### 进行中
- Maven 编译：`mvn -pl services/aggregation-service -am clean package -DskipTests`（后台，见下方运行信息）
- 预期 5-15 分钟（首次拉依赖，走阿里云镜像）

### 待完成
- [ ] 编译通过后启动 aggregation-service（单体版所有业务模块聚合在一个进程；独立 gateway 属 cloud 版，若启动报缺网关再处理）
- [ ] 按启动报错决定：Nacos（8848）起容器 / RocketMQ（9876）起容器 / 确认可绕过
- [ ] 冒烟：注册 → 查票 → 下单

### 后台运行信息（app-start-01，启动聚合服务 @ 15:38）
- 命令：`java -jar services/aggregation-service/target/index12306-aggregation-service.jar`（JAVA_HOME=sdkman current）
- 运行目录：`.agents/temp_work/run-ref-12306/app-start-01/`；日志 `app.log`；进程退出时写 `exitcode.txt`+`done.marker`（服务正常运行则一直不出现）
- 成功判据：日志出现 `Started Index12306Application` 或 9005 端口监听；关注 Nacos/RocketMQ 报错
- 结果标：**运行中，待检查**

### 第一次编译失败与修复（build-01）
- 失败原因：`services/pay-service/pom.xml` 第 64-68 与 86-90 行**重复声明** `index12306-cache-spring-boot-starter`（参考项目自带缺陷；Maven 3.9+ 把重复依赖从警告升级为硬错误）。已删除第二处，grep 验证只剩 1 处。
- ⚠️ 附带发现：pay-service 依赖里还有 `spring-cloud-starter-alibaba-nacos-discovery`（单体版残留），启动时若报 Nacos 连接失败，需考虑去依赖或关 discovery。
- Docker Desktop 代理根因已定位：它配置的代理是 192.168.65.1:3128（陈旧手动配置），而系统代理实际是 Clash 127.0.0.1:7897；镜像已改用 DaoCloud 源拉取，根治方案已告知用户（改 GUI 设置）。

### 后台运行信息（build-02）
- 结果：**BUILD SUCCESS**（exitcode=0，~6 分钟），产物 `services/aggregation-service/target/index12306-aggregation-service.jar`（196M fat jar）

## Checkpoint @ MQ 决策与 rocketmq-01（2026-11-11 15:50）

### 关键决策
- app-start-02 失败根因：RocketMQ `connect to null failed`。grep 确认 **MQ 是硬依赖**：order-service `DelayCloseOrderSendProduce`（下单发延迟关单消息）+ pay-service 两个回调 producer + 5 个 `@RocketMQMessageListener` 消费者 → 排除自动配置会缺 RocketMQTemplate bean，必须真起 MQ。
- RocketMQ 容器方案：apache/rocketmq:5.3.1（DaoCloud 拉取，首次 ~8min 断续+续传 13s）。namesrv(9876, heap 256m) + broker(10909-10912, heap 512m, broker.conf 在 `.agents/temp_work/run-ref-12306/rocketmq-01/`)；⭐ brokerIP1=127.0.0.1（否则 broker 把容器内 IP 注册给 namesrv，宿主机应用拿到的路由不可达）；namesrvAddr=host.docker.internal:9876。clusterList 验证已注册。
- 全部 6 个容器已加 `--restart unless-stopped`（Docker Desktop 重启后自启；app-start-01 失败根因就是重启 Docker 后容器没自启）。

### 待完成（不变）
- [ ] app-start-03 启动聚合服务；若再报 Nacos（pay-service 残留 discovery 依赖）再处理
- [ ] 冒烟：注册 → 查票 → 下单

## Checkpoint @ nacos 决策 + app-start-04（2026-11-11 15:51）

- app-start-03 失败根因：Nacos discovery 注册阻塞（`NacosException: Client not connected, current status:STARTING`，127.0.0.1:8848 无服务）。
- 决策：**不起 Nacos 容器**，启动参数关闭注册：`--spring.cloud.nacos.discovery.enabled=false --spring.cloud.service-registry.auto-registration.enabled=false`。理由：单体版全服务同进程，注册中心对冒烟无用；nacos-discovery 是 cloud 版残留依赖。若后续发现业务代码注入 DiscoveryClient 再改判。
- MQ 容器已通过 clusterList 验证注册成功；6 容器全部 `--restart unless-stopped`。

## Checkpoint @ 网关链路结论 + nacos 决策修正（2026-11-11 15:59）

### 冒烟进度（直连 9005 阶段）
- ✅ 注册 / 重复注册报"用户名已存在" / 登录（JWT+Redis）/ 查票（G35 北京南→南京南 2026-11-11，返回座位余票价格）/ station/all（修复：空库时 safeGet 缓存了空列表，DEL key `index12306-ticket-service:all_station` 后自愈；种子数据在 `resources/data/12306-springboot.sql`，`resources/db/` 只是建表——已补导）
- ❌ 乘车人/下单：`Sharding value null`。根因：`UserTransmitFilter` 从 **userId/username/realName/token 请求头**读用户（网关注入），直连 9005 无人解析 JWT。
- 网关路由全是 `lb://`（需要注册中心寻址）→ **Nacos 不是可绕过项**，单体版官方架构含 Nacos+网关。修正之前的"关闭注册"决策。

### 进行中（并行后台任务）
- nacos-pull-01：`docker pull docker.m.daocloud.io/nacos/nacos-server:v2.2.3`（拟 MODE=standalone，8848/9848）
- mvn-build-03：`mvn -pl services/gateway-service -am package -DskipTests`

## Checkpoint @ nacos 就位 + 网关链路启动（2026-11-11 16:40）
- nacos-12306 容器已起（v2.2.3 standalone，8848/9848/9849，JVM 256-512m，unless-stopped），readiness OK。
- 网关 jar 已编译：`services/gateway-service/target/index12306-gateway-service.jar`（mvn-build-03 SUCCESS）。
- 进行中：app-start-05（聚合服务开注册重启）+ gateway-start-01（网关）。成功后从网关端口重跑乘车人/下单冒烟。

## 最终验证快照 @ 2026-11-11 16:44（全链路 10/10 通过）

- 架构形态：gateway(9000, Netty, `Started GatewayServiceApplication in 10.74s`) → lb:// → nacos(8848) → aggregation(9005, Tomcat)。容器 7 个：mysql-12306 / redis-12306 / rocketmq-namesrv / rocketmq-broker / nacos-12306，全部 unless-stopped。
- 冒烟（全部走网关 9000）：注册 ✓ / 重复注册拦截(A006006) ✓ / 登录JWT ✓ / 查票 G35 余票价格 ✓ / station/all ✓ / 乘车人增查（证件号脱敏 1101**********2029）✓ / 下单 orderSn=757462249451904569024 商务座01车01A 186400分 ✓ / 库存 10→9 ✓ / 订单落库 t_order_10+t_order_item_10（复合分片 user_id+order_sn 同分片）✓ / MQ 延迟消息 SCHEDULE_TOPIC_XXXX 队列13 offset=1（delayLevel 14→队列13，⭐ 检查时别 head 截断队列列表）✓
- 未验：10 分钟后延迟关单消费者自动取消未支付订单（机制已确认存在：`OrderServiceImpl.java:181` sendMessage + DelayCloseOrderConsumer；catch 会 rethrow 所以发送成功才返回）。
- 乘车人证件号校验：GB11643 校验位（假号报"乘车人证件号错误"）。
- 演示数据特点：种子数据的 G35 riding_date 固定 2023-06-01，任意 departureDate 查询都能查到（查票不做日期过滤）。
- 启动入口汇总：`.agents/temp_work/run-ref-12306/{app-start-05,gateway-start-01}/run.sh`；nacos-01、rocketmq-01 存容器配置。
