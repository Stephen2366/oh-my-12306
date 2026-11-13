---
name: finish-module
description: OpenSpec change 实现完成后的轻量技术收工：复用仍有效的开发证据，按最终增量审计 artifacts/tasks、注释、验证和 Live Dev Probe，只补必要 notes 与稳定技术状态。用于用户说“收工”“change 完成”“模块完成”“finish module”或要求技术档案收口时；不写 dev-log，不执行 spec sync 或 archive。
---

# Finish Module

本 skill 只在用户明确要求时执行，是 OpenSpec apply 完成后的可选技术审计；未调用时不阻塞 sync 或 archive。

## 不变量

- OpenSpec `proposal/specs/design/tasks` 是 change 的计划与验收事实源。
- `docs/notes/<change-name>-notes.md` 是实际过程、失败、验证、Probe 和 Handoff 的事实源；tasks 勾选不能替代 notes。
- 找不到的过程细节写“过程细节未记录”，不得根据最终代码编造开发故事。
- 验证结论只来自本轮实际输出或当前会话中可复核的既有输出。
- **审计优先、增量验证**：开发期证据仍对应当前代码和运行条件时直接复用；finish-module 不机械重跑 apply 全流程。
- **成本与风险匹配**：纯注释、文档或格式变化不触发完整测试、smoke 或 Probe；行为、合同、依赖或真实运行条件变化时才补对应的最小验证。
- **只记录稳定状态**：`AI_CONTEXT.md` 不写“正在执行某个 skill”等瞬时进度；这类信息只放对话或 notes。
- 本 skill 不同步主 specs、不归档 change，也不写 `dev-log.md`。

## 1. 解析 change 与素材

1. 解析用户指定的 change；未指定时运行 `openspec list --json`，只有一个活跃 change 才自动选择，否则请用户选择。
2. 运行 `openspec status --change <name> --json`，使用返回的 `artifactPaths` 读取已有 proposal、specs、design、tasks，不猜路径。
3. 完整读取 `AGENTS.md`、`docs/state/AI_CONTEXT.md`、命中的专项 state、本 change 全部 artifacts 和 `docs/notes/<change-name>-notes.md`。
4. 收集 `git status --short`、未暂存/已暂存 diff 文件和必要的起始 commit 信息，排除无关用户改动。
5. 若 artifacts 与实际范围、需求或设计漂移，停止收工，要求先运行 `openspec-update-change`；不得在收工阶段悄悄改写规划口径。

## 2. 硬门：tasks 与开发期 Probe

- 核对 `tasks.md`：实现、测试和 Probe checkpoint 必须完成并有证据；仅勾选但 notes/代码/输出无证据时仍未完成。
- 按 `docs/state/runbook.md` 的 Live Dev Probe 公共政策，对照 `design.md` 的适用性、`tasks.md` 的 checkpoint 和 notes 中的开发期证据进行审计；本 skill 不另维护字段、三态或重验口径。
- 不满足 runbook 证据要求时，在 notes 标记 `development_probe_missing` 并返回 apply；不得在 finish-module 首次补跑后冒充开发期证据。

## 3. 注释审计


目标：把本 change 代码的注释从“开发时顺手写的”提升到“复盘时能读懂的”。

阅读本 change 新增或实质修改的代码文件；纯生成文件、未改文件和无关用户改动不纳入。

### 1. 覆盖

检查 change 级职责、类、非豁免函数/方法是否有足够的 docstring 或开头注释。豁免仅限空 `__init__.py`、纯 re-export、简单字段模型、简单赋值初始化和明显自解释的局部闭包。

缺失项必须补写。notes 只记录总数、补写数和仍缺失数，不要求保存逐符号表格。

### 2. 质量

这一遍只关注注释的**内容深度**，不关注格式。从本 change 代码中挑出：

- **每个新概念**（本 change 第一次出现的术语、技术、模式）：用通俗语言解释了吗？一个没学过这个概念的读者能看懂吗？必要时有没有类比？如果没有，补写到“能懂”为止。
- **1-3 个关键设计决策**（change 最重要的架构选择）：相关注释是否解释了“为什么这样做”？如果有明显替代方案，是否解释了“为什么不用另一个方案”？如果只写了“做什么”没写“为什么”，补写理由。

### 3. 可读性

这一遍只看函数 / 方法 / 脚本内部的阅读体验，重点检查“入口注释之外”的复杂处、易混处和关键处。

对清单中的每个代码文件，检查是否存在以下需要内部注释的位置：多步骤流程 / 复杂分支 / 新手不直观的技术点 / 数据结构转换 / 安全逻辑 / 关键业务口径 / 容易踩坑处。

- 如果读者只看函数开头注释，仍然看不懂中间某段为什么这样写，就需要补内部注释。
- 内部注释优先解释“为什么”和“这里在防什么坑”。
- 长函数优先使用步骤注释，并加上分隔线，例如：`# 步骤 1：XXXXX ==========` 和 `# 步骤 1-3：XXXXX ----------`
- 重要逻辑用 `# ★ ...` 点明原因；一个文件里的主角函数也需要在docstring添加 ★ 标注。只标真正关键点。
- 如果是在已有文件的代码上进行了修改，那么之前原有的注释可能会过时，需要更新。
- 如果某段代码已经通过命名、结构和上下文足够清楚，不要为了凑数量硬加注释。

### 4. 形式

- **对齐线**：检查 `# 步骤 1：XXXXX` 或 `# 步骤 1-3：XXXXX` 是否有分割线，以及分割线长度是否达标，`==========` / `----------` 分隔线补齐到每行总宽约 100 列（中文按 2 列计），同文件内大致视觉对齐，目测即可。
- ★ 标记密度：关键点是否有 ★，普通流程说明不要滥用；如果同一文件里 ★ 太多导致重点失焦，需要精简。
- **语言**：注释是否以中文为主。大面积英文且无中文解释的，补中文。

### 收尾

在 notes 中简要记录本节做了什么。

## 4. 收工验证

1. 读取 runbook、change 验收任务和 notes 中最近一次验证，先判断证据是否仍有效。
2. 按最终增量选择最小验证：
   - 纯注释、文档或格式变化：默认只做 `git diff --check`；存在语法风险时补编译或最小静态检查。
   - 局部实现变化：只跑直接命中的聚焦测试；共享合同或公共路径受影响时才扩展相关回归。
   - 核心合同、默认行为、依赖或跨模块路径变化：运行 tasks 要求的必要回归；已有完整证据早于这些变化时才重跑。
3. 不为“收工仪式”重复完整测试、CLI smoke、OpenSpec 全量验证或 Probe。复用证据时，在 notes 简述来源和仍有效的理由。
4. 可确认的环境偶发失败只重跑失败用例和最小受影响组一次；该组通过且没有实现证据指向真实缺陷时，记录为环境抖动并收口，不再扩大测试或反复推演极端分支。
5. 既有 Probe 因代码或真实条件变化失效时，退出本 skill，回到 apply 完成最小重验；finish-module 不首次补跑开发期 Probe。
6. notes 只记录新增验证的命令、退出状态和关键结论；重复 warning、逐测试输出和未变化证据用简短引用代替。超过 2 分钟的验证按 `AGENTS.md` 转后台。

## 5. 固化 notes

在 `docs/notes/<change-name>-notes.md` 追加简洁的技术收工记录。已有事实只引用，不复制；至少说明：

- change 名称、artifact 路径和最终改动文件范围；
- task 可按连续范围或能力组映射到代码与证据，不要求逐 ID 重述；
- 只补 notes 尚未记录的关键决策或修正；
- 注释审计、验证快照、Probe 时间线或不适用理由；
- Reference Adoption 已完整记录时只给入口；发生变化时才展开来源和许可证；
- Handoff：已完成可依赖项、未证明与风险、必须延续的边界/重开门、下一 change 入口建议；
- 实际发生的 State impact；没有变化就明确“不更新”。

## 6. 更新技术档案

1. 读取 `docs/state/CHANGELOG_INDEX.md`，按索引进入当前 Phase 历史。
2. 只有稳定技术事实变化时才更新事实源：当前能力、默认、路线和活跃坑写 `AI_CONTEXT.md`；新增且已跑通的长期命令写 `runbook*.md`；Eval/Baseline 写 `eval-baselines.md`；数据库或 RAG/检索写对应专项 state。瞬时进度、skill 状态和一次性命令不写 state。
3. 当前事实变化时替换旧描述；历史过程写 change-history；新结论推翻旧结论时，在旧条目原位加 `⚠️ 注`。
4. 已有同 change 历史条目时补充最终结论，不另建重复条目；链接 OpenSpec change、notes 和关键产物，不复制整份 artifacts。
5. 回读所有修改过的 state，核对 notes、代码、测试和 artifacts 没有冲突或夸大。
6. finish-module 没有修改 OpenSpec artifacts 时，可复用 apply 阶段仍有效的 validation；修改过 artifacts 才运行 `openspec validate <name> --strict`。最终始终运行一次 `git diff --check`。

## 7. 完成输出

只有 artifacts/实现一致、tasks 与适用的 Probe 有证据、必要注释与增量验证完成、notes/Handoff 和实际受影响的 state/历史已核对、必要 OpenSpec validation 与 `git diff --check` 通过，才宣布本次技术收工完成。

回复说明 change、验证摘要、State impact 和未证明边界。
