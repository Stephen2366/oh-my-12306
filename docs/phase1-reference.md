# Phase 1 n-12306 源码参考索引

> 文档定位：用于 `oh-my-12306` 本阶段制定 roadmap、拟定 OpenSpec change 和开发时，按能力查阅 `n-12306` 源码及其实现。本文不作实现决策，不记录项目状态。
>
> 源码路径均相对于 `/Users/stephen/Practice/reference/n-12306`。需要了解整体架构时，查阅该仓库的 `docs/n-12306-guide.md`。
>
> 本文较长：先 `grep -n "^### "` 列条目目录，配合开头概述选读相关小节，不必整读。

## 本阶段参考概述

P1 主要参考工程组织、统一接口约定、用户认证与乘车人、基础数据模型和查询。参考项目已包含微服务、分片、缓存和消息，其聚合启动仍保留这些依赖。自建既定基线为 Java 21 / Spring Boot 3.5.x、模块化单体、模块间 Java 接口调用、MySQL，以及服务认证失效的 Redis；需要借鉴职责和业务语义，按本阶段依赖重新组织实现。

- 参考 JWT 解析、登录缓存检查、身份透传分散在不同模块，不能直接当成完整的登出失效方案。P1 已决定使用 BCrypt 和 Redis token 黑名单。
- 参考 trainId 贯穿车次、区间、座位和缓存，但没有独立的“车次模板＋按日运行实例”模型。P1 要为 P2 的区间展开库存准备运行实例、时间和站序语义。
- 展示脱敏、数据库加密、资源归属校验是三件事。P1 做脱敏和归属控制；ShardingSphere 加密为 P5 选做。
- P1 没有独立列出的选做项。本文保留城市检索、乘车人修改等邻近能力，并在跨阶段章节集中整理 P2/P3/P5 关联能力；它们不因此成为 P1 必做项。登录注册页面按全局决策并入 P2。
- “如何参考”说明可复用机制、源码限制和 roadmap/change 需要明确的问题，不预定目标接口、表结构或完整实现协议。

## 参考导航

### 01 · Maven 模块边界与聚合启动

**源码入口**

- `pom.xml`、`dependencies/pom.xml`、`services/pom.xml`、`frameworks/pom.xml`：工程分组、依赖版本管理、构建插件。
- `services/aggregation-service/pom.xml`、`services/aggregation-service/src/main/java/org/opengoofy/index12306/biz/aggregationservice/AggregationServiceApplication.java`：聚合四个业务模块，配置组件、Mapper、Feign 扫描。
- `services/aggregation-service/src/main/resources/application.yaml` 的 `aggregation.remote-url`，以及 `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/remote/UserRemoteService.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/remote/TicketOrderRemoteService.java`：聚合模式仍可通过 HTTP 调用本机。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/PassengerService.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/PassengerServiceImpl.java`：业务接口与实现分离的实例。

**如何参考**

参考采用父 POM、依赖管理模块、业务模块和公共能力模块。P1 可借鉴领域划分及 Controller → Service → Mapper 职责，但聚合启动器不能直接等同于目标模块化单体：它启用了 Feign、动态线程池等能力，业务调用仍可能跨 HTTP。全局已定模块间通过 Java 接口调用、不直接访问其他模块表，并只保留少量公共模块。参考的接口与装配职责可供对照，具体模块依赖和接口数据结构由 roadmap/change 明确。

参考实际使用 Java 17、Spring Boot 3.0.7，并包含 JJWT 0.9.1；这些版本不是 Java 21 / Boot 3.5.x 的兼容清单。P1 roadmap 决定目标补丁版本及兼容组合。全局已定不整体迁入 frameworks；模块接口暴露哪些类型，需要结合目标领域边界规划。

### 02 · 可复现构建、环境配置与跨平台启动

**源码入口**

- `mvnw`、`mvnw.cmd`、`.mvn/wrapper/maven-wrapper.properties`：Wrapper 固定 Maven 3.9.2。
- `pom.xml` 的 Surefire、Failsafe、Spotless 配置：默认跳过测试，compile 阶段绑定格式化 apply。
- `services/aggregation-service/src/main/resources/application.yaml`、`services/user-service/src/main/resources/application.yaml`：数据源、Redis、逻辑删除及基础设施配置。
- `services/aggregation-service/src/main/resources/shardingsphere-config-dev.yaml`、`resources/db/12306-springboot.sql`：聚合数据源与建表配套入口。

**如何参考**

借鉴 Wrapper 固定构建工具及配置集中声明连接信息。参考聚合配置使用 ShardingSphere 驱动，属性名实际为 `database.emv`，还依赖 Nacos、MQ 等；P1 按既定范围建立直接 MySQL 数据源和认证 Redis 配置。密码、JWT 密钥通过目标配置机制管理，不复制参考中的固定值。

本次文件检索未找到可直接对应 P1 的 Compose 编排与 `.gitattributes` 成套方案。目标需要自己的 docker-compose.yml、Wrapper、换行/脚本执行约定和一条应用启动命令，镜像基线遵循全局决策及目标 runbook。参考的默认跳过测试、编译时改文件设置应显式评估，不能以一次 Maven 成功推断冒烟通过。

### 03 · 统一返回体、错误码、异常与参数校验

**源码入口**

- `frameworks/convention/src/main/java/org/opengoofy/index12306/framework/starter/convention/result/Result.java`、`frameworks/convention/src/main/java/org/opengoofy/index12306/framework/starter/convention/errorcode/IErrorCode.java`、`frameworks/convention/src/main/java/org/opengoofy/index12306/framework/starter/convention/errorcode/BaseErrorCode.java`、`frameworks/convention/src/main/java/org/opengoofy/index12306/framework/starter/convention/exception/AbstractException.java`：返回和错误模型。
- `frameworks/web/src/main/java/org/opengoofy/index12306/framework/starter/web/Results.java`、`frameworks/web/src/main/java/org/opengoofy/index12306/framework/starter/web/GlobalExceptionHandler.java`：成功/失败构造、参数异常、业务异常和兜底异常转换。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/common/enums/UserRegisterErrorCodeEnum.java`：用户域错误码实例。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/UserInfoController.java#register`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/req/UserRegisterReqDTO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/handler/filter/user/UserRegisterParamNotNullChainHandler.java#handler`：注解和手写校验的实际边界。

**如何参考**

Result 含 code/message/data/requestId，以字符串 `"0"` 判断成功；Results 构造方法本身没有填充 requestId。异常处理区分参数错误、业务错误与未知错误，适合缩小成目标公共组件。参考处理器返回业务响应体，没有统一设置 HTTP 错误状态；网关未登录分支则只设置 401。P1 拦截器与 Controller 应遵守同一响应契约，覆盖未登录、无权限、参数错误和重复注册。

不能看到 `@Valid` 就认为校验完整：注册 DTO 无字段约束，责任链只检查 null，未阻止空串；乘车人请求也缺少声明式约束。参考处理器主要显式处理 MethodArgumentNotValidException，查询参数、非法 JSON 等异常是否得到相同处理，需要在目标接口方案中核对。错误码与 HTTP 状态映射由对应 change 明确；日志不要照搬整份请求体或含 token 的查询串。

### 04 · 持久层基础字段、主键与逻辑删除

**源码入口**

- `frameworks/database/src/main/java/org/opengoofy/index12306/framework/starter/database/base/BaseDO.java`、`frameworks/database/src/main/java/org/opengoofy/index12306/framework/starter/database/handler/MyMetaObjectHandler.java`：createTime/updateTime/delFlag 及填充。
- `frameworks/database/src/main/java/org/opengoofy/index12306/framework/starter/database/config/MybatisPlusAutoConfiguration.java`、`frameworks/database/src/main/java/org/opengoofy/index12306/framework/starter/database/handler/CustomIdGenerator.java`：分页插件和雪花 ID 接入。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dao/entity/UserDO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dao/entity/PassengerDO.java`：业务实体继承公共字段。
- `services/user-service/src/main/resources/application.yaml` 的 mybatis-plus 配置，以及 `resources/db/12306-springboot.sql`：逻辑删除、默认值、索引和主键定义。

**如何参考**

逻辑删除需要配置、字段和查询方式一致，不能只复制 delFlag。参考许多 DDL 字段允许 null，SQL 种子显式写 del_flag=0，应用插入则依赖元数据填充；原生 SQL/脚本不会自动获得 Java 层行为。删除乘车人后能否再次添加、唯一性如何处理，应由业务规则确定。

参考 DDL 声明 AUTO_INCREMENT，应用同时注册自定义雪花 ID 生成器，实际插入不能只看 DDL 推断。P1 按自身主键策略实现最小持久层，分布式 ID 留到 P5。对外 ID 的字符串表示可参考用户/乘车人 DTO，避免后续 JS 客户端处理大整数失真。审计字段及更新时间行为随目标持久层验证，不整体搬入数据库 starter。

### 05 · 注册流程与数据库唯一性兜底

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/UserInfoController.java#register` → `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/UserLoginServiceImpl.java#register`：校验、事务、加锁、落库和错误转换。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/handler/filter/user/UserRegisterParamNotNullChainHandler.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/handler/filter/user/UserRegisterHasUsernameChainHandler.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/handler/filter/user/UserRegisterCheckDeletionChainHandler.java`：校验顺序为 0、1、2。
- `resources/db/12306-springboot.sql` 中 t_user_0/t_user_phone_0/t_user_mail_0，以及 `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/common/enums/UserRegisterErrorCodeEnum.java`：三类唯一约束与冲突错误。

**如何参考**

责任链装配可查 `frameworks/designpattern/src/main/java/org/opengoofy/index12306/framework/starter/designpattern/chain/AbstractChainContext.java#run/handler`：按 mark 分组、按 Ordered 排序后依次执行；可参考其校验顺序与职责划分，是否抽象责任链由目标规则复杂度决定。

参考先跑责任链，按用户名加 Redisson 锁，再写用户、手机号路由和可选邮箱路由表，分别捕获 DuplicateKeyException。用户名锁不能阻止不同用户名争用同一手机号；数据库约束才是最终防线，P1 可直接借鉴这一原则。

参考唯一键实际为 `(username, deletion_time)`、`(phone, deletion_time)`、`(mail, deletion_time)`，服务于注销后复用；手机号/邮箱唯一性不在用户主表。P1 不引分片路由表和注册锁，应按决策在自身模型上落实三类唯一索引，并定义可选邮箱、空值、大小写等规范化语义。预检查不能替代并发插入约束。参考还有不一致：必填链拒绝 null 邮箱，落库却仅非空白邮箱才插路由表，不宜据此决定目标邮箱是否必填。

### 06 · 登录方式与密码校验

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/UserLoginController.java#login`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/req/UserLoginReqDTO.java`。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/UserLoginServiceImpl.java#login/register`：登录账号定位、密码查询、签发 token，以及注册落库。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dao/entity/UserDO.java`、`services/user-service/src/main/resources/shardingsphere-config.yaml`：密码字段及多种登录方式的路由动机。

**如何参考**

输入含 @ 时，参考按邮箱找 username；否则先查手机号映射，找不到再按用户名查用户。随后用 username 与输入 password 做 SQL 等值查询。注册直接把请求转换成用户实体插入，所读用户链路没有 BCrypt/PasswordEncoder 处理，不能据此实现目标密码存储。

P1 已决定 BCrypt：注册保存加盐哈希，登录先定位账号，再用密码校验器比较输入和已有哈希，不能重新生成随机盐哈希后做等值查询。用户名/手机号/邮箱多入口可作为体验参考，P1 最终支持范围由 roadmap 明确；手机号/邮箱路由表是 P5 选做，不是登录前置。响应不返回密码或哈希。

### 07 · JWT 签发、解析与应用内认证

**源码入口**

- `frameworks/bizs/user/src/main/java/org/opengoofy/index12306/frameworks/starter/user/toolkit/JWTUtil.java#generateAccessToken/parseJwtToken`：签名、issuer、subject、过期时间和 Bearer 前缀。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/UserLoginServiceImpl.java#login`：身份声明与登录结果。
- `services/gateway-service/src/main/java/org/opengoofy/index12306/biz/gatewayservice/filter/TokenValidateGatewayFilterFactory.java#apply`：路径拦截、JWT 解析、身份写入请求头。
- `services/gateway-service/src/main/resources/application-aggregation.yaml`：聚合路由及保护路径前缀。

**如何参考**

参考使用 HS512，token 带 Bearer 前缀，subject 保存用户 ID、用户名和真实姓名，有效期 86400 秒。解析失败返回 null，网关以结果非空判断登录。可借鉴“签发端构造身份、入口验证后建立上下文”的职责划分。

P1 认证位于应用内拦截器，依据必须是验证后的 token，不能信任客户端自填的 userId/username 头。固定密钥和旧 JJWT API 只是参考事实，目标自行配置密钥与兼容依赖。认证还要检查第 08 条黑名单，统一缺失、过期、签名错误响应。公共/受保护接口清单应覆盖乘车人、用户资料与未来订单，不能直接复制参考前缀列表。

### 08 · 登出失效、Redis 会话与黑名单差异

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/UserLoginServiceImpl.java#login/checkLogin/logout`：token 缓存的写、读、删。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/UserLoginController.java#checkLogin/logout`：从查询参数接收 token。
- `frameworks/bizs/user/src/main/java/org/opengoofy/index12306/frameworks/starter/user/toolkit/JWTUtil.java` 的 EXPIRATION，及 `services/gateway-service/src/main/java/org/opengoofy/index12306/biz/gatewayservice/filter/TokenValidateGatewayFilterFactory.java#apply` 中 token 有效性 TODO。
- `console-vue/src/service/index.js#fetchLogout`：前端 GET 请求传 data，与后端参数接收对照。

**如何参考**

参考登录缓存有效期 30 分钟，JWT 为 24 小时；checkLogin 读 Redis，logout 删 Redis，但网关只解析 JWT，不查该缓存或撤销状态。因此删除登录缓存不代表所有保护接口立即失效。前后端 logout 参数传递也需联调，清除浏览器 Authorization 不是服务端登出的证明。

P1 已决定登出后将 token 加入 Redis 黑名单，TTL 覆盖其剩余有效期。change 需明确 token 标识、校验入口、重复登出、自然过期和 Redis 不可用时行为，本文不代替协议设计。验收应带同一个旧 token 重新请求保护接口，而非只调用 checkLogin。参考缓存普通 get/put/delete 的机制可读，P1 无需整个缓存 starter。

### 09 · 用户上下文的建立、使用与清理

**源码入口**

- `frameworks/bizs/user/src/main/java/org/opengoofy/index12306/frameworks/starter/user/core/UserTransmitFilter.java#doFilter`：读身份头、设置上下文、finally 清理。
- `frameworks/bizs/user/src/main/java/org/opengoofy/index12306/frameworks/starter/user/core/UserContext.java`、`frameworks/bizs/user/src/main/java/org/opengoofy/index12306/frameworks/starter/user/core/UserInfoDTO.java`：上下文底层声明为 ThreadLocal，实例为 TransmittableThreadLocal。
- `frameworks/bizs/user/src/main/java/org/opengoofy/index12306/frameworks/starter/user/config/UserAutoConfiguration.java`：过滤器注册。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/PassengerController.java#listPassengerQueryByUsername`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/PassengerServiceImpl.java#savePassenger`：业务读取当前身份。

**如何参考**

请求线程会复用，不清理会把前一个请求身份带给后一个请求。参考 Filter 负责透传而非 JWT 校验，前提是可信网关；P1 应先认证、再设置上下文，正常与异常请求结束都清理，未登录请求也不能读到残留身份。

ThreadLocal 不是全局用户变量，也不自动跨线程或异步请求传播。参考使用 TTL 类不意味着任意线程池已正确传播。P1 同步请求不必为此引入选座线程池；后续异步任务再明确身份参数传递或上下文装饰，以及提交、执行、清理边界。

### 10 · 乘车人增删查、修改与归属控制

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/PassengerController.java`：当前用户列表、save/update/remove 和内部 ID 查询。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/PassengerServiceImpl.java#listPassengerQueryByUsername/savePassenger/updatePassenger/removePassenger/selectPassenger`。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/req/PassengerReqDTO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/req/PassengerRemoveReqDTO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dao/entity/PassengerDO.java`。
- `resources/db/12306-springboot.sql` 的 t_passenger_0：归属、证件、优惠类型、审核状态、逻辑删除与索引。

**如何参考**

列表从 UserContext 取 username；新增由服务端写归属，修改/删除条件同时含 username 和 ID，删除前先在归属范围内查询。这是 P1 越权防线的直接参考。新增把审核状态直接置 REVIEWED，是教学行为，不能解释成已经实名认证。

P1 范围列出增删查，验收还明确要求不能修改他人的乘车人；参考 update 方法可用于理解写操作归属控制，实际开放入口与验收方式由 roadmap 明确。客户端不能通过更换 username 或 passengerId 访问他人资源。参考新增与修改共用 DTO，包含 id 且 Bean 转换直接带入实体；目标需明确客户端可写字段。参考证件索引不是唯一索引，互斥注解也不是持久化防重复添加；同一账号是否允许重复保存同一证件需单独定义。其 REST 幂等实现可查 `frameworks/idempotent/src/main/java/org/opengoofy/index12306/framework/starter/idempotent/core/spel/IdempotentSpELByRestAPIExecuteHandler.java#handler/postProcessing`：只是 tryLock 并在结束后释放，不能阻止顺序重试再次插入。P1 无需为联系人 CRUD 复制整套注解框架。

### 11 · 证件号、姓名与手机号校验

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/PassengerServiceImpl.java#verifyPassenger`：姓名长度 2–16、IdcardUtil.isValidCard、PhoneUtil.isMobile。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/req/PassengerReqDTO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/req/UserRegisterReqDTO.java`：证件类型、号码和手机号字段。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/handler/filter/user/UserRegisterParamNotNullChainHandler.java`：注册目前只作 null 校验。
- `dependencies/pom.xml` 的 Hutool 版本：校验算法依赖入口，具体库实现不在本仓库。

**如何参考**

参考集中组织格式/业务规则校验，但 verifyPassenger 直接对 realName 调用 length，缺失时可能空指针；又未按 idType 分流证件规则。注册也未复用此处证件校验。

P1 要落实本地校验位校验，可复用成熟库或写最小实现；本仓库只证明调用了库，不能作为完整校验位算法说明。参考的校验边界可供规划首版证件类型及合法号码、错误校验位、日期/长度异常、末位 X、空值等用例，并核对注册与乘车人校验是否一致。格式有效不代表真实身份归属，“添加乘车人”不授予账户查询该人全部行程的权限。

### 12 · 敏感字段脱敏与真实数据出口

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/serialize/IdCardDesensitizationSerializer.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/serialize/PhoneDesensitizationSerializer.java`：Jackson 输出脱敏。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/resp/PassengerRespDTO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/resp/UserQueryRespDTO.java`：字段 JsonSerialize 注解。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/resp/PassengerActualRespDTO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dto/resp/UserQueryActualRespDTO.java`：真实字段 DTO。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/UserServiceImpl.java#queryUserByUsername/queryActualUserByUsername/update`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/UserInfoController.java#queryUserByUsername/queryActualUserByUsername`：资料查询、真实数据出口与更新归属边界。

**如何参考**

参考身份证保留前后各 4 位，手机号使用 Hutool 脱敏；发生在 Jackson 序列化时，Java 对象仍有原值，所以将 UserQueryRespDTO 转为 Actual DTO 可以取得真实字段。脱敏不是加密，也不是授权。类注释虽写“反序列化”，实际实现的是输出序列化。

PassengerRespDTO 还声明 actualIdCard/actualPhone，当前 DO→DTO 转换无同名源字段，不能仅因字段存在就断言接口返回了原文；目标公开 DTO 应直接收敛。UserRegisterRespDTO 的 phone 没有脱敏注解，说明检查不能限于列表。P1 需检查所有公开响应和异常日志，避免原始证件、密码/token 泄露。真实资料由明确的内部 Java 接口提供，不把参考 Actual HTTP 出口直接公开。

邻近的用户资料接口也要单独审查：UserInfoController#queryUserByUsername/queryActualUserByUsername 接收外部 username，UserServiceImpl#update 按请求 username 更新，所读方法中未比对当前登录账号。若 P1 顺带开放资料查询或修改，不能因已有 JWT 认证就省略对象归属校验；是否增加这些接口由 roadmap 明确。

### 13 · 地区、车站列表与城市检索

**源码入口**

- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/controller/RegionStationController.java#listAllStation/listRegionStation`。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/RegionStationImpl.java#listAllStation/listRegionStation`：注意实际类名为 RegionStationImpl。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/RegionDO.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/StationDO.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dto/resp/StationQueryRespDTO.java`。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/common/enums/RegionStationQueryTypeEnum.java`、`resources/db/12306-springcloud-ticket.sql` 中 t_region/t_station。

**如何参考**

参考区分城市与物理车站：站点含 code/name/spell、归属 region/regionName；城市含热门标记、首字母和拼音。P1 列表可借鉴标识与展示字段。城市选择器还支持热门、首字母分组、车站名/拼音前缀检索，可作为 P2 页面扩展参考，不提前把全部交互纳入 P1。

后续查票会把输入映射为地区，再查地区间车次，因此“城市”和“指定车站”不是天然等价。目标契约应区分查询对象，稳定标识用于关联，名称用于展示。P1 直接查 MySQL，缓存锁和长 TTL 属于后续优化。空结果、非法类型、缺失参数的响应语义需要明确。

### 14 · 车次详情、经停站与区间关系

**源码入口**

- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/controller/TrainStationController.java#listTrainStationQuery` → `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/TrainStationServiceImpl.java#listTrainStationQuery`。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/TrainDO.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/TrainStationDO.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/TrainStationRelationDO.java`：车次、经停与任意起终站关系。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dto/resp/TrainStationQueryRespDTO.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/TicketServiceImpl.java#pageListTicketQueryV1`：经停输出和车次组合信息。
- `services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TicketStationRelationTests.java#buildTrainStationRelations`：有序经停展开所有 i<j 区间。

**如何参考**

参考直接提供的是“按 trainId 查经停”，没有独立完整的车次详情聚合接口。P1 可以组合车次和有序经停，字段范围由 roadmap 定义。关系表取出发站 departureTime 与到达站 arrivalTime 配成可售区间，记录始发/终到标记；不要把经停表的相邻 arrival 字段误当全部可售终点。

参考经停查询、区间算法取站点、生成关系的 select 都没有显式 orderBy，虽有 sequence 字段，仍依赖数据库返回顺序。目标应有可靠站序并显式排序。sequence 为 varchar，生成代码补零条件也不宜直接沿用；这说明需要明确站序表示与排序规则，具体字段类型和约束由目标模型决定。完整查票在 P2，P1 先保证详情与算法使用同一条有序路线。

### 15 · 按日运行实例、日期含义与跨日列车

**源码入口**

- `resources/db/12306-springcloud-ticket.sql` 的 t_train/t_train_station/t_seat：时间与 train_id 关联，未独立拆模板/实例。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dto/req/TicketPageQueryReqDTO.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/handler/ticket/filter/query/TrainTicketQueryParamBaseVerifyChainFilter.java#handler`：日期入参与“不早于今天”校验。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/TicketServiceImpl.java#pageListTicketQueryV1/executePurchaseTickets`：查询未按请求日期过滤，订单 ridingDate 取区间出发时间。
- `resources/data/12306-springcloud-ticket.sql` 的 t_train/t_train_station、`services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TrainStationTests.java#testInitData`：D717 跨日样例。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/common/constant/RedisKeyConstant.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/handler/ticket/tokenbucket/TicketAvailabilityTokenBucket.java`：库存、缓存和锁以 trainId 为重要维度。

**如何参考**

全局已决定拆车次模板与具体运行实例。P1 要让库存以及后续订单、缓存、锁、防双买一致引用实例，不能只给查询 DTO 加 date 而库存仍共用车次号。参考输入日期校验不代表候选车次来自该日期，其 Date→LocalDate 转换还使用系统默认时区；目标应统一业务时间语义。

D717 种子在 6 月 1 日从北京始发、6 月 2 日凌晨从南京出发。若查询日期表示上车日，6 月 2 日南京出发需匹配 6 月 1 日始发实例，不能只按始发日等值过滤。P1 roadmap 决定日期含义、跨日范围、时区与运行日生成方式；若首版限定同日，种子和测试也要同步限定。本文不代替这项待定决策。

### 16 · 区间票价与金额单位

**源码入口**

- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/TrainStationPriceDO.java`、`resources/db/12306-springcloud-ticket.sql` 的 t_train_station_price。
- `services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TicketStationPriceTests.java#buildTrainStationPrices/buildBulletPriceMap`：起终站组合及席别票价生成。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/TicketServiceImpl.java#pageListTicketQueryV1`：整数价格除以 100 展示。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/handler/ticket/select/TrainSeatTypeSelector.java#select`：按车次、起终站、席别读取购票金额。

**如何参考**

票价属于“区间＋席别”，整数金额在展示端转元；不能把全程票价当所有中途票价，也不能推断长区间一定是邻段价格之和。P1 种子需覆盖支持路线的区间与席别，P2 下单从服务端取价。

t_seat 也存 price，但购票取 t_train_station_price，目标应明确价格事实源。参考 DDL 仅主键与 train_id 普通索引，没有区间席别唯一键，重复数据可能影响 selectOne。查询展示使用 BigDecimal 除以 100 并保留一位小数，这是当前展示实现而非完整金额精度约定；目标应统一存储单位与接口精度。票价是否随运行日变化、如何关联模板/实例，由目标模型明确。生成器是手工映射，含注释切换和旧席别编码，不是通用票价计算器。

### 17 · 车厢、席别、物理座位与位置偏好前置

**源码入口**

- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/CarriageDO.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/SeatDO.java`，及 t_carriage/t_seat DDL。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/common/enums/VehicleTypeEnum.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/common/enums/VehicleSeatTypeEnum.java`：车型支持席别与编码。
- `services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TrainCarriageTests.java#testInitData`、`services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TicketSeatTests.java#buildBusinessClass/buildFirstClass/buildSecondClass`：车厢与座位编号生成。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/handler/ticket/TrainSecondClassPurchaseTicketHandler.java#selectSeats`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/toolkit/SeatNumberUtil.java`：布局与分配衔接。

**如何参考**

参考高铁按商务、一等、二等使用不同座位列字母；二等为 A/B/C/D/F，18 排、每排 5 席，编号如 01A。车厢 seatCount 是物理座位数，不是展开后的 t_seat 行数。P1 应保证车厢类型、席别、布局、编号与票价相容，使 P2 自动分配和高优先级选做的位置偏好有数据基础。

二等座策略写死 18×5 布局，枚举中存在某席别不意味着分配已适配。TicketSeatTests 的包座/卧铺分支存在写入席别与筛选席别不一致，不能仅看生成方法名就认为种子正确。P1 数据支持范围与后续分配能力应对齐；位置偏好、相邻优先仍在 P2，不在 P1 实现选座策略。

### 18 · 区间展开座位模型

**源码入口**

- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/toolkit/StationCalculateUtil.java#throughStation/takeoutStation`：内部区间组合与相交区间集合。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/TrainStationServiceImpl.java#listTrainStationRoute/listTakeoutTrainStationRoute`：读取路线并调用区间算法。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/SeatServiceImpl.java#listAvailableSeat/lockSeat/unlock`、`services/ticket-service/src/main/resources/mapper/SeatMapper.xml`：区间查询、状态更新与余票计数。
- `services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TicketSeatTests.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/common/enums/SeatStatusEnum.java`：区间行生成及 AVAILABLE/LOCKED/SOLD。

**如何参考**

P2 已决定每运行实例、每物理座位、每个合法起终站组合一行。n 站有 n(n−1)/2 个区间。A→B 与 B→C 可复用同座，A→C 与任一重叠行程不能并存。以 A→B→C→D 路线为例，购买 B→C 还影响 A→C、A→D、B→D，不能只更新 throughStation 返回的内部子区间。

P1 建表和种子可借鉴这种展开粒度，并结合已定运行实例模型理解物理座位与区间行的关系。参考 t_seat 没有记录每个相交区间由哪些订单占用；这会影响 P2 的释放语义，详见跨阶段“区间状态与取消重算”。占用归属和并发协议留给 P2 roadmap，不由本阶段索引确定。

### 19 · SQL 种子、生成依赖与数据完整性

**源码入口**

- `resources/db/12306-springboot.sql`、`resources/data/12306-springboot.sql`：聚合 DDL/数据。
- `resources/db/12306-springcloud-ticket.sql`、`resources/data/12306-springcloud-ticket.sql`：车票域 DDL/数据。
- `services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TrainStationTests.java`、`services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TrainCarriageTests.java`、`services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TicketStationRelationTests.java`、`services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TicketStationPriceTests.java`、`services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TicketSeatTests.java`：经停、车厢、区间、票价、座位生成。

**如何参考**

票务 SQL 有 11 站及 G35、G39、D717、Z284 四车次，可借鉴路线与布局；时间固定在 2023 年，目标应按运行实例策略导入。区间关系/票价依赖有序经停，座位依赖车厢和区间票价。聚合 DDL 仍含用户、订单分片表，并非可原样导入的目标单表 schema。

种子应逐层核对：Z284 主表起终站为北京/杭州，经停却用北京南/杭州东；终点行 arrival_time 为 2023-06-01 18:56（与始发时间相同），departure_time 却为主表到达时间 2023-06-02 10:57。区间关系生成器读取终点 arrivalTime，因此不能只校验主表时间。TrainStationTests 的补零条件、TicketSeatTests 的非高铁席别赋值均需留意。这些差异为目标种子的站序、时间、区间完整性、票价席别、物理座位与展开行数量检查提供依据；重复导入行为也需要由导入方案明确。

这些 Tests 会插入数据库，是初始化辅助代码，不是纯断言测试，不应整套执行以“验证 P1”。目标所需导入/生成能力放 scripts，测试数据采用可重复、可定位的来源。

导入与缓存已有值的关系，见跨阶段“基础数据和乘车人缓存”。

### 20 · 用户与基础数据链路的冒烟参考

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/UserInfoController.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/UserLoginController.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/PassengerController.java`：用户链路入口。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/controller/RegionStationController.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/controller/TrainStationController.java`：站点和经停入口。
- `console-vue/src/service/index.js` 的 fetchRegister/fetchLogin/fetchLogout/fetchPassengerList/fetchAddPassenger/fetchDeletePassenger/fetchStationAll/fetchTrainStation：前端消费清单。
- `services/user-service/src/test/java/org/opengoofy/index12306/biz/userservice/UserServiceApplicationTests.java#contextLoads`：实际仅输出分片 DDL。
- `pom.xml` 的测试跳过配置、`services/ticket-service/src/test/java/org/opengoofy/index12306/biz/ticketservice/TicketSeatTests.java` 等初始化测试：执行前辨别性质。

**如何参考**

参考 API 清单帮助组织脚本调用次序，不要求目标兼容其 URL。P1 按决策覆盖注册、重复注册、登录、乘车人增查脱敏、站点列表、车次详情，并补未登录、跨用户归属、登出后旧 token 被拒及库中 BCrypt 哈希验证。认证错误不能只看 HTTP 状态，脱敏不能只看 UI 星号而忽略接口原文。

参考的 username＋ID 条件可用于设计双账号归属用例；参数校验和唯一键差异可用于补充空字段、错误证件、重复手机号/邮箱等用例。日期与实例验证按 P1 roadmap 的最终范围组织。这些是规划验收时的源码依据，不表示参考已提供自动化保证，也不在本文新增验收门槛。

## 跨阶段关联与衔接

> 集中记录与本阶段有关的跨阶段依赖、预留和衔接。不扩展为其他阶段的完整参考，也不把“将来可能用到”自动变成本阶段的开发任务。

### EX01 · 乘车人身份与购票内部查询（P2）

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/PassengerServiceImpl.java#getActualUserPassengerListStr/listPassengerQueryByIds/delUserPassengerCache`。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/PassengerController.java#listPassengerQueryByIds`：接收 username 和 ID 集合的 inner HTTP 接口。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/remote/UserRemoteService.java`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/handler/ticket/select/TrainSeatTypeSelector.java#select`：购票查询真实资料、填充购票结果。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/common/constant/RedisKeyConstant.java` 的 USER_PASSENGER_LIST。

**与本阶段的联系**

参考按 ID 查询先取得指定 username 名下的乘车人列表再筛选，购票选择器随后补充真实姓名、证件、手机号等资料。P1 的账号归属与展示脱敏会影响 P2 的内部资料查询，但批量查询接口形态、数量核对及下单校验由 P2 规划。缓存机制另见本章“基础数据和乘车人缓存”。

inner 只是路径名称，不是授权机制，公开入口必须从认证上下文确定账号。参考筛选可能只返回部分 ID，因此后续规划需要核对请求人数与返回资料是否完整一致。passengerId 是某账号下联系人记录标识，不是跨账号统一身份；P2 防双买最终关联证件身份和运行实例，脱敏展示 DTO 不能替代内部真实资料契约。

参考 `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/handler/ticket/filter/purchase/TrainPurchaseTicketRepeatChainHandler.java#handler` 仍是 TODO，不能当作已有防双买实现。全局已定 P2 要防止同一乘车人重复购买同一运行实例；P1 的联系人归属、真实证件和运行实例标识是相关前置，具体并发防线由 P2 决定。

### EX02 · 区间状态与取消重算（P2）

**源码入口**

- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/SeatServiceImpl.java#lockSeat/unlock`：将相交区间置为 LOCKED 或 AVAILABLE。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/toolkit/StationCalculateUtil.java#takeoutStation`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/dao/entity/SeatDO.java`：受影响区间集合与座位行字段。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/TicketServiceImpl.java#cancelTicketOrder`：参考取消订单后的座位、令牌和余票恢复调用。

**与本阶段的联系**

P1 准备区间展开座位数据，P2 才实现下单与主动取消。参考 unlock 按物理座位和相交区间直接恢复 AVAILABLE，没有判断同座位其他有效订单。以 A→B、B→C 分别售出为例，两单都影响 A→C；据此静态推导，取消其中一单可能错误恢复 A→C 的可售状态，尚未运行复现。

全局已定 P2 取消只解除本订单占用，并按其他有效占用正确重算。P1 需要理解区间状态与物理座位不是一对一关系；不能由参考 seat_status 字段推断它已保存完整占用依据。具体占用记录、唯一约束、锁和事务协议由 P2 roadmap 设计，本条不要求 P1 提前实现取消机制。

### EX03 · 认证与基础数据接口的页面消费（P2）

**源码入口**

- `console-vue/src/service/index.js#fetchLogin/fetchLogout/fetchPassengerList/fetchStationAll/fetchTrainStation`：登录态、乘车人、站点和经停接口消费。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/controller/UserLoginController.java#login/logout`：token 返回与登出参数接收。
- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/controller/RegionStationController.java#listAllStation`、`services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/controller/TrainStationController.java#listTrainStationQuery`：站点列表与经停返回。

**与本阶段的联系**

参考前端登录将 token 写入 Authorization，退出清除本地 header；fetchLogout 的 GET data 与后端查询参数接收方式需对照，不能把客户端清除登录态等同于服务器撤销 token。P1 的认证响应、ID 表示、脱敏字段、站点/经停标识会被后续页面直接消费。

全局已定目标 Web 使用 React/TypeScript/Vite，登录注册页并入 P2。参考 Vue service 层可作 API 消费清单；P1 的接口契约与认证语义是衔接点，页面结构、状态管理、请求封装及具体接口兼容策略由后续规划决定。

### EX04 · 基础数据和乘车人缓存（P3）

**源码入口**

- `services/ticket-service/src/main/java/org/opengoofy/index12306/biz/ticketservice/service/impl/RegionStationImpl.java#listAllStation`：站点列表使用 safeGet。
- `frameworks/cache/src/main/java/org/opengoofy/index12306/framework/starter/cache/StringRedisTemplateProxy.java#safeGet/loadAndSet`、`frameworks/cache/src/main/java/org/opengoofy/index12306/framework/starter/cache/toolkit/CacheUtil.java#isNullOrBlank`：缓存命中判断、加锁回源和写入条件。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/PassengerServiceImpl.java#getActualUserPassengerListStr/delUserPassengerCache`：按 username 缓存完整列表一天，增改删后删除缓存。

**与本阶段的联系**

P1 既定 Redis 用途是认证失效；上述业务缓存是参考中已经存在的依赖，不因此进入 P1。数据库和查询语义先建立，P3 再规划业务缓存及冷启动/重建验证。

全局决策提到的“safeGet 负缓存导致空站点”按当前源码应精确理解：CacheUtil 只将 null/空字符串视为空，空 List 不算空；listAllStation 在空库得到空列表后仍可写入长 TTL 缓存，导入 DB 不会自动刷新。loadAndSet 对 null/空字符串直接返回，不写通用 null 占位。这为 P3 冷启动/重建验证提供了具体场景，不是 P1 引入负缓存机制的要求。

乘车人缓存保存真实资料而非展示脱敏结果；列表为空时 loader 返回 null，与站点返回空 List 的行为不同。该差异说明缓存空值、展示 DTO、内部真实资料和增改删失效需要分别理解。具体缓存键、TTL、失效时机及恢复机制留待对应阶段确定。

### EX05 · 用户名可用性、布隆过滤器与注销复用（P3）

**源码入口**

- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/UserLoginServiceImpl.java#hasUsername/register/deletion`。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/config/RBloomFilterConfiguration.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/config/UserRegisterBloomFilterProperties.java`：过滤器参数与初始化。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/toolkit/UserReuseUtil.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dao/entity/UserReuseDO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dao/entity/UserDeletionDO.java`：复用分桶、复用记录和注销记录。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/handler/filter/user/UserRegisterCheckDeletionChainHandler.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/UserServiceImpl.java#queryUserDeletionNum`：同证件注销达到 5 次后拒绝注册。
- `services/user-service/src/main/resources/mapper/UserMapper.xml`、`services/user-service/src/main/resources/mapper/UserPhoneMapper.xml`、`services/user-service/src/main/resources/mapper/UserMailMapper.xml`：注销更新 deletion_time/del_flag。

**与本阶段的联系**

hasUsername 返回 true 表示可用，与方法名直觉相反：Bloom 未命中就认为可用，命中再查复用集合。注册添加 Bloom、移除复用记录；注销软删用户/路由、删登录缓存、加入复用集合。Bloom 不能删除，复用集合为注销后重注册提供例外。

P1 先用数据库查询/唯一约束；Bloom 是 P3 必做优化，注销/多次注销拉黑及复用集合为 P3 选做。参考配置仅 tryInit，未在该配置类加载已有用户，初始化不等于存量数据已就绪。后续需设计存量加载、增量失败修复、重建期间可信查询和 DB/Redis 非同事务处理，不为 P1 提前引入整组依赖。注销也不能只删登录缓存就宣称所有 JWT 失效。

### EX06 · 登录路由、用户分片与字段加密（P5）

**源码入口**

- `services/user-service/src/main/resources/shardingsphere-config.yaml` 的 SHARDING/ENCRYPT。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dao/entity/UserPhoneDO.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/dao/entity/UserMailDO.java`，及 `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/service/impl/UserLoginServiceImpl.java#login/register`。
- `resources/db/12306-springcloud-user.sql`：用户、乘车人、手机号/邮箱路由表物理定义。
- `services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/serialize/PhoneDesensitizationSerializer.java`、`services/user-service/src/main/java/org/opengoofy/index12306/biz/userservice/serialize/IdCardDesensitizationSerializer.java`：与存储加密对照。

**与本阶段的联系**

用户/乘车人按 username 分片，手机号/邮箱表按各自字段分片。先查映射得到 username 再定位用户，解决非分片键登录读扩散；这解释了参考注册为何写多表，不意味着单库 P1 也需要这些表。P1 保持领域接口边界，P5 选做再决定路由和迁移。

ENCRYPT 用 AES 处理用户证件/手机号/邮箱/地址及乘车人证件/手机号。Mapper 可见明文，物理库可为密文；原始 SQL 种子导入、逻辑数据源写入与规则要配套，不能混用。P1 的 BCrypt 哈希、输出脱敏与 P5 可逆字段加密是不同能力；不能用 AES 代替密码哈希，也不能认为脱敏已防拖库。参考固定 AES key 不沿用。
