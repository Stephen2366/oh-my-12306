# AI_CONTEXT（续接仪表盘）

> 本文档记录当前状态、重要 state 文档路由、关键结论、路线与边界和活跃风险，只保留会改变下一轮决策或执行的当前事实，不追加流水账。其他 state 文档看下方“必读规则”。

## 当前状态

| 项目                 | 当前值 |
| -------------------- | ------ |
| 阶段路线             |        |
| 技术参考             |        |
| 当前或下一里程碑     |        |
| 活动 OpenSpec change |        |
| 当前 notes           |        |
| 当前已实现能力简述   |        |
| 本表更新时间         |        |

## 必读规则

- 每个会话首次运行项目命令前读取 `runbook.md`；会话内已读且环境未变时不重复，排障时按需重查。
- 写入 changelog、记录小修或追溯设计原因、历史实验时，先读 `docs/state/CHANGELOG_INDEX.md`，再进入索引指定的 Phase 文件。

## 路线与边界

> 只收「代码和 spec 里查不到、且当前仍生效」的路线/用户选择/边界；一旦写进代码/spec、完成或被推翻，立即删除或改写；不重复其他 state 文档的判断。

- 先单体后微服务：Phase 1~4 纯 SpringBoot 单体，不引入 SpringCloud；ShardingSphere-JDBC / RocketMQ 等"非 SpringCloud 中间件"按 Phase 照常引入。Phase 5 压测；Phase 6 可选拆微服务。
- 不自建底座：不复制参考项目 frameworks；Phase 3/4 需要组件时"读参考 → 自己仿写 → 对照"。

## 防遗忘能力账本

> 记录已经存在、但容易被“当前窄实现已完成”掩盖的能力缺口和重开门。禁止删除本表格。

| 复核优先级 | 能力缺口 | 当前结论与重开门 | 路线归属 |
| ---------- | -------- | ---------------- | -------- |
|            |          |                  |          |

## 活跃坑

> 只允许活跃问题；已经解决的内容移入 changelog。

1. **拉镜像/下大文件**：Docker Hub 走 daocloud 镜像源（Docker Desktop 已配 registry-mirror，标准名直拉）；JDK 等大文件优先清华 TUNA 直连，走代理极慢易断。
2. **容器自启**：中间件全部 `--restart unless-stopped`；应用连不上中间件时先 `docker ps` 确认容器状态。
3. **SDKMAN 需开代理**（健康检查已关，误报"INTERNET NOT REACHABLE"不再出现）。
