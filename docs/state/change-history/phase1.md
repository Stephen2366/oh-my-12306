# Changelog Phase 1

> 本文件保存 Phase 1 的 change 档案、实验记录和技术取舍，按时间倒序排列，跨阶段索引见 `docs/state/CHANGELOG_INDEX.md`。
>
> 默认先按 change 名、日期或关键词定位，再读取相关章节，不要无差别全文读取。

标题标签：

- `[Change]`：一个 OpenSpec change 验收后的功能、架构、默认行为、安全或评测口径记录。
- `[小修]`：有技术含义的轻量修改；只需 **简写**，连续小修合并到一个 [小修] 小节。
- `[实验]`：压测、A/B、真实实验、smoke 或会影响路线判断的实验结论。

「变更记录」：小修可以只写一段话；较大的任务建议包含：

- 改动范围
- 关键记录（比如关键决策、决策原因、用户做出的选择、实验结果、新发现、证据记录等）
- 参考资料
- 验证快照
- 遗留/后续

## 变更记录（新的在上）

## [小修] 2026-12-14 参考项目运行信息独立成文档 + 中间件容器取消自动启动

新建 `docs/state/n12306-runbook.md`，集中参考项目的容器、编译、导库、启动、排障、10 条关键认知（修正注记已并入正文）与未验证项；runbook 只保留公共环境与指针，Docker 镜像获取、Windows 迁移约束并入 runbook；phase0.md 对应章节改为迁出指针。启动脚本与 broker.conf 从被忽略的 `.agents/temp_work/run-ref-12306/` 移入 `scripts/n12306/`，脚本默认用 JDK 17 运行参考项目。现有 broker 容器仍挂载旧路径，旧文件保留到容器重建。
`mysql-12306`、`redis-12306`、`rocketmq-namesrv`、`rocketmq-broker`、`nacos-12306` 重启策略改为 `no`（原 `unless-stopped`），Docker Desktop 被打开时不再连带拉起全部中间件；Agent 发现容器未启动时先询问用户再启动。runbook 与 AI_CONTEXT 已同步。

## [小修] 2026-11-25 开发机 JDK 17 → 21 切换

SDKMAN 装 Temurin 21.0.13.1+2 切为默认（TUNA 直连下载），17.0.21+9-tem 保留可切回；选型理由与 25 的排除依据留档 `docs/roadmap-decision.md` 待确定事项；runbook/AGENTS/决策稿已同步。验证 `mvn -version` runtime = 21.0.13.1+2-tem。

