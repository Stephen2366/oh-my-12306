# CHANGELOG_INDEX（技术历史唯一入口）

> 本文件只负责导航，不保存具体变更正文。当前状态先读 `AI_CONTEXT.md`；设计原因、change 实施过程、实验和旧结论修正再从本索引进入历史文件。OpenSpec archive 保存完整规划历史，change-history 只保存实现后的关键技术结论和入口。

## 规则

- 新记录先确认当前 Phase，再写到对应文件“变更记录”头部。
- 完整 change 条目链接其 OpenSpec archive/active path、notes 和关键 artifact，不复制 proposal/design/tasks。
- 新结论推翻旧判断时，到旧条目原位增加 `⚠️ 注`；当前事实同时更新对应 state。
- 不记录纯措辞整理、无技术含义的格式调整。

## 阶段索引

| 阶段    | 范围                                        | 文件                                  |
| ------- | ------------------------------------------- | ------------------------------------- |
| Phase 0 | 环境搭建 + 跑通参考项目全链路（10/10 冒烟） | [phase0.md](change-history/phase0.md) |
| Phase 1 | 用户模块单体骨架（待开工）                | [phase1.md](change-history/phase1.md) |

