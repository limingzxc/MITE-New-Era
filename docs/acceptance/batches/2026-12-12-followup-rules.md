# 2026-12-12 规则续开发批次

本批承接 `dca22dd` 工作区，在接受 Minecraft EULA 的隔离测试目录上继续开发并统一验证。B03-01 长期营养/糖抵抗和 B06-01 行动成本由子代理并行实现，统筹者完成格式化、回归、宿主入口复跑与可恢复审阅归档。人工审核尚未完成，旧批次历史结果不改写。

## 交付与证据

| 功能 | 当前状态 | 本批证据 | 后续边界 |
| --- | --- | --- | --- |
| [B03-01 长期营养与糖抵抗](../B03-01.md) | `awaiting_human_review` | 25/25；同版全项目183/183 | PlayerState/FoodStats/Potion接入、存档/网络/真实生命周期和人工规则确认 |
| [B06-01 行动成本](../B06-01.md) | `awaiting_human_review` | 12/12；同版全项目183/183 | Forge事件、活动事实采集/去重、服务器权威和真实行动成本接入 |
| B02-02/B05-01/C07-01 | `awaiting_human_review` | 既有同版测试仍纳入183/183 | 维持各自验收卡列出的人工与宿主边界 |

行为版本 SHA-256：`f70e36d237cfe182118ca545147bce7b80617d9dc29681416c7cee3125c15071`。所有本批跑次 `source_unchanged=true`。完整可恢复代码、补丁、产物和证据位于 `build/review/2026-12-12-followup-rules-v3/`；其中 `manifest.json`、`SHA256SUMS` 和 `RESTORE.md` 提供哈希及恢复步骤。

## 统一执行矩阵

| 跑次 | 时间（Asia/Shanghai） | 结果 |
| --- | --- | --- |
| `unit` | 2026-12-12 12:45～12:46 | exit0；全项目183/183；格式、Checkstyle、编译和 `build` 通过；报告 `build/reports/delivery/runs/20261212T044550.992677Z-unit/` |
| `server-dev` | 2026-12-12 12:48～12:48 | exit0；A01/A02/A03宿主检查3/3；报告 `20261212T044825.361011Z-server-dev/` |
| `server-obf` | 2026-12-12 12:49～12:49 | exit0；A01/A02/A03宿主检查3/3；报告 `20261212T044902.911353Z-server-obf/` |
| `client-dev` | 2026-12-12 12:50～12:50 | exit0；真实显示/主菜单及client probe 1/1；报告 `20261212T045012.939535Z-client-dev/` |
| `client-obf` | 2026-12-12 12:51～12:51 | exit0；重混淆主菜单及client probe 1/1；报告 `20261212T045105.357431Z-client-obf/` |
| `mixin-failure` | 2026-12-12 12:51～12:51 | exit1 为预期；指定 probe/缺失目标/InvalidInjectionException 命中，验证器记为通过；报告 `20261212T045144.704992Z-mixin-failure/` |
| Python 工具回归 | 2026-12-12 | 11/11；`build/reports/delivery/tooling-result.json` |
| 文档链接检查 | 2026-12-12 | 26份文档、98个本地链接、0错误；`python scripts/check_docs.py` |

本批 EULA 只保留在隔离运行目录，不修改仓库配置，也不代表接受真实服务器条款。专服夹具证明宿主检查入口可运行，不等价于真实在线网络、双客户端、世界交互、存档重进或人工画面验收；远端 CI 未运行。

## 交叉复核与未决设计

B06 只读复核未发现公式、分支优先级或测试覆盖缺陷；Endurance 因子不额外钳制、放置硬度不做下限校验仍需人工确认。B03 只读复核未发现算法缺陷；`ResistanceTier` 的 Confusion amplifier 使用 `NONE=0,LIGHT=1,MEDIUM=2,HEAVY=3` ordinal 需人工确认。验收卡中的规则边界和宿主未决项仍然有效。

## 归档与人工状态

归档目录：`build/review/2026-12-12-followup-rules-v3/`。归档脚本报告 source consistency complete、complete_reports、human review not performed；`review.json` 标记 `human_review=not_reviewed`、`acceptance=not_accepted`。本批没有提交或推送，不能把自动测试结果写成用户的 `accepted` 结论。
