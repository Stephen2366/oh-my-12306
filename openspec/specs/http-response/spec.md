# http-response Specification

## Purpose

客户端可以用 HTTP 状态判断请求结果，用稳定的字符串业务码区分具体原因。请求在进入业务方法前被拒绝时也能读取同一结构，并获得安全的错误提示。

## Requirements

### Requirement: 统一 JSON 结构
Controller 和拦截器的响应 SHALL 始终包含字符串 code、字符串 message 和 data 三个字段。成功为 HTTP 200、code 为 "0"、message 为“成功”，无载荷时 data 为 null。对外主键使用字符串。

#### Scenario: 大整数主键
- **WHEN** 成功响应包含主键 9007199254740993
- **THEN** JSON 中该主键为字符串 "9007199254740993"，数值字段仍按各自类型传输

#### Scenario: 无载荷成功
- **WHEN** 操作成功且没有返回值
- **THEN** 响应保留 data 字段且值为 null

### Requirement: 失败分类
失败响应 SHALL 使用非零字符串码、安全提示和 null 数据。通用映射为 400 INVALID_ARGUMENT、401 UNAUTHENTICATED、403 FORBIDDEN、404 NOT_FOUND、409 CONFLICT、500 INTERNAL_ERROR、503 SERVICE_UNAVAILABLE。领域可在对应类别内提供唯一细分码，保持 HTTP 状态一致。

#### Scenario: 相同失败的不同来源
- **WHEN** 拦截器或 Controller 报告未登录
- **THEN** 两者均返回 401 和 UNAUTHENTICATED，响应结构和提示一致

#### Scenario: 已知失败
- **WHEN** 请求分别因无权访问、资源不存在、业务冲突或服务不可用失败
- **THEN** 按类别分别返回 403、404、409 或 503，并保留对应通用码或已声明的领域细分码

### Requirement: 输入错误
系统 SHALL 对请求体字段和方法入参执行声明式校验，将输入错误归为客户端错误。

#### Scenario: 绑定或校验失败
- **WHEN** 请求体字段违反约束、方法参数违反约束、JSON 非法、缺少必填参数或参数类型转换失败
- **THEN** 每种情况都在业务执行前返回 400 和 INVALID_ARGUMENT，提示指出安全的字段名或错误类型

### Requirement: 安全输出
系统 SHALL 隐藏未知异常细节。公开响应与日志禁止输出密码、密码哈希、完整证件号、完整手机号和 token，唯一例外是登录成功响应中的 token。

#### Scenario: 未知异常
- **WHEN** 处理请求时出现未分类异常
- **THEN** 返回 500 和 INTERNAL_ERROR，提示为“系统内部错误”，响应不含异常原文、堆栈或内部类名

#### Scenario: 敏感输入引发失败
- **WHEN** 查询串、请求头、请求体、被拒绝的值或异常消息中含敏感信息
- **THEN** 错误响应和日志均不出现这些敏感值，日志不拼接完整查询串
