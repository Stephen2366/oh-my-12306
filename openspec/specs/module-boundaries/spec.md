# module-boundaries Specification

## Purpose

让账号与票务在同一进程内独立演进。开发者通过公开接口协作，构建能指出越界的代码或 SQL，防止调用方绑定其他模块的实现和表结构。

## Requirements

### Requirement: 模块依赖方向
启动模块 SHALL 统一装配 user 和 ticket，业务模块只依赖公共模块，公共模块保持独立。跨域调用只允许通过提供方公开的 Java 接口和 DTO，公开签名不得泄漏内部类型。

#### Scenario: 正常装配
- **WHEN** 构建只包含上述依赖的应用
- **THEN** 边界检查通过，两个业务模块由同一进程加载

#### Scenario: 越界引用
- **WHEN** ticket 引用 user 的实现类、实体或 Mapper，即使人为补上编译依赖
- **THEN** 构建或架构测试失败并定位越界引用

### Requirement: 业务表归属
业务模块 SHALL 只直接访问自己的表，构建或测试必须能识别绕开其他模块 Java 类型的跨域 SQL。

#### Scenario: 跨域查表
- **WHEN** ticket 的映射 SQL 直接读取 user 所属表，或在联表查询中引用它
- **THEN** 边界检查失败并指出违规 SQL 来源及表名
