# Phase 0 阶段总结：环境搭建 + 试运行参考项目 12306（2026-11-11）

> **定位**：Phase 0 阶段的经历总结，记录本次从零把参考项目试运行起来的重要信息（不记流水账）。新会话在用户要求回顾 Phase 0 / 试运行参考项目经历时，读取本文件即可获得必要上下文；当前最新状态与活跃坑以 `docs/state/AI_CONTEXT.md` 为准，参考项目现在怎么跑以 `docs/state/n12306-runbook.md` 为准，完整过程细节（含排障流水）在 `docs/archive/env-setup-notes.md` 与 `docs/archive/run-ref-12306-notes.md`。

参考项目：`/Users/stephen/Practice/reference/n-12306`（nageoffer index12306，单体版聚合服务 + 独立网关）。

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

### Windows 迁移 checklist

> 已迁出（2026-12-14）：当前约束见 [runbook.md](../runbook.md)“Windows 迁移约束”。

---

## 2. 参考项目运行基线 / 3. 关键认知 / 4. Docker 镜像获取

> 已迁出（2026-12-14）：参考项目的容器、编译、导库、启动、排障与 10 条关键认知（含当时的修正注记）现为 [n12306-runbook.md](../n12306-runbook.md)；Docker 镜像获取并入 [runbook.md](../runbook.md)。启动脚本与 broker.conf 移入 `scripts/n12306/`。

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

> 已迁出（2026-12-14）：当前仍未验证的事项见 [n12306-runbook.md](../n12306-runbook.md) 第 6 节。
