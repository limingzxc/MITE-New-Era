# 2026-12-13 夜间项目监督与候审证据补齐

依据[功能交付与审核](../../功能交付与审核.md)与用户“帮我监督项目的开发，我去睡觉了”。本轮检查提交 `b55c18c6a206290375dac3d910de160e1bcaf046` 的开发、CI和交付记录，优先处理可复现的验证门槛缺口并恢复可审阅证据；未作人工验收，未放行任何父任务或阶段。

## 发现与处理

1. 最新[持久化/制造/修理批次](2026-12-12-persistence-crafting-repair.md)引用的本地审核包、23:45～23:47跑次和旧JAR在本机不可用。只保留早期runtime包，不能据现有文件恢复该批的原JAR。此发现不否认历史测试确曾运行；本轮保留旧记载并重新冻结候审对象，不将新JAR冒称旧产物。
2. `scripts/verify_delivery.py`已要求11项host ID，但直接Gradle门槛仍仅要求旧10项，漏掉 `A03-03-corrupt-player-state-load`。本轮补入该ID，并新增两入口清单一致性回归，见[A04-03验收卡](../A04-03.md)。同一回归在原HEAD的10项列表失败，在修复后的11项列表通过。
3. 查询基线远端CI并取回可用附件，确认最新提交的413项单测及工具、文档检查确实通过。CI跳过runtime；其成功不证明专服、客户端或人工审核。

本轮功能代码没有调整；代码差异仅为 `build.gradle.kts` 的必需ID补强，以及 `scripts/test_verify_delivery.py` 的一致性回归。AI只读实现审查未发现所审持久化/生产规则的静态阻塞，此结论不替代人工或未执行的真实在线验证。

## 版本与本地实际验证

基线为 `b55c18c6a206290375dac3d910de160e1bcaf046`，本轮行为源码清单SHA-256 `1e0e116762d0efc3901532a72e2ea1823c7e11410c448b89085e47dbf60a3926`。审核包保存至 `build/review/2026-12-13-overnight-supervision/`，其中 `changes.patch`、`source.zip` 与逐文件SHA-256读取 `manifest.json`，manifest自身哈希在SHA256SUMS。[A04-03](../A04-03.md)为 `awaiting_human_review`，尚未取得人工结论。

| 验证 | 独立跑次 / 证据 | 实际结果 |
| --- | --- | --- |
| unit + build | `build/reports/delivery/runs/20261212T171548.238095Z-unit/` | 413/413，失败/错误/跳过0；exit0、source_unchanged=true；包含格式/静态检查 |
| 开发专服 | `20261212T171821.371298Z-server-dev/` | 11/11，失败/错误/跳过0；exit0、source_unchanged=true，含A03-03 |
| 重混淆专服 | `20261212T171930.861737Z-server-obf/` | 11/11，失败/错误/跳过0；exit0、source_unchanged=true，当前JAR实际加载 |
| 开发客户端 | `20261212T172051.429929Z-client-dev/` | 启动smoke1/1，失败/错误/跳过0；exit0、source_unchanged=true |
| 重混淆客户端 | `20261212T172223.891069Z-client-obf/` | 启动smoke1/1，失败/错误/跳过0；exit0、source_unchanged=true，01:22:58结束 |
| Python工具 | `python -m unittest discover -s scripts -p "test_*.py" -v` | 12/12通过，含新增1项一致性回归；原HEAD失败复现单独留证 |
| 文档 | `python scripts/check_docs.py --check-anchors --report build/reports/docs/links.json` | 本轮修改后51份/240个本地链接/1个锚点/0错误；6个外链未抓取，不将其计为远端有效性验证 |

各跑次保存完整命令、起止时间、行为清单、日志、XML及JAR副本，不能用旧成功报告替代本轮输出。五模式汇总及混淆staging源/副本哈希核验保存于 `build/reports/delivery/supervision-verification.json`。首轮 `20261212T170805.800593Z-unit` 因JDK下载停滞由本次自动化终止，未产生测试报告，结果仍为失败并保留，不计入通过数；随后使用现有 `build/tooling` 的JDK25及Java8/17/21工具链完成验证，环境参数与实际子命令随证据保存。专服沿用此前已接受EULA的隔离目录，本轮未代为接受条款。

本次主JAR `mitenewera-b55c18c-main+b55c18c6a2-dirty.jar` SHA-256为 `c577d378e0259a558385cc4bd34ac6756005aa134849375dcfc4c4fb76f87818`；开发JAR SHA-256为 `6ece5c76a7b57a85c57fcac0d86bad93bab464b2adf59c67df1999ed109e34ea`。混淆运行的staging逐文件记录源与副本哈希。新产物不继承此前任何游戏内人工操作结论；客户端smoke只验到主菜单，不代表世界交互。

## 远端CI回执与恢复边界

[GitHub Actions运行48994352361](https://github.com/limingzxc/MITE-New-Era/actions/runs/48994352361)对应基线提交 `b55c18c6a206290375dac3d910de160e1bcaf046`，结论success。远端行为版本为历史 `6d8d81c9…`；JUnit413/413、工具11/11、文档49份/227个链接/1个锚点/0错误。专服、故意Mixin失配及客户端步骤在push中跳过；这不是本轮A04-03修复的远端CI结果。

查询证据为 `build/reports/supervision/2026-12-13/ci.json`；`remote-ci/` 已恢复构建、JUnit和文档三类附件，execution-evidence附件下载超时，未将其写成已恢复。远端主JAR `mitenewera-b55c18c.jar` SHA-256为 `02c29ac42341cae631a0d703c516410fae8e5b9f927b0dbf674f4e01b8e27f3e`，与旧本地候审JAR及本轮新JAR分别绑定，不互相继承人工结论。已恢复的45个远端证据文件复制到 `build/reports/delivery/overnight-supervision/`，随本轮审核包保存；本地工具输出、环境参数及原HEAD回归失败/修复后通过的对照也存放于delivery报告目录。

## 状态与下一步

| 对象 | 本轮状态 / 证据 | 未关闭 |
| --- | --- | --- |
| A04-03 | `awaiting_human_review`；回归有效性、工具12/12、两个宿主11/11及客户端各1/1通过 | 同版包的人工明确结论 |
| A03-03 | 原候审记录保留；本轮新产物重跑单测及两种真实隔离宿主通过，附本记录作为新候审对象证据 | 同版人工；真实账号登录/完整重进/双客户端 |
| D02-01 / E04-02 | 原记录保留；本轮各19/19、18/18关联JUnit通过，同版全量413/413 | 同版人工；真实容器、库存、网络/事务与任意NBT宿主接线另验 |
| A04-02 / A04 | 仍 `in_progress`，不以本修复提升父项 | runtime CI、实机超时清理、真实网络/双端及人工 |

本轮不追加玩法开发或扩大已核范围。用户醒后可审核A04-03及重新冻结的A03-03/D02-01/E04-02，先核对新审核包SHA256SUMS与manifest。人工尚未执行，AI复核仅为辅助；全部候审对象均未标 `accepted`，M0/M1及后续阶段均未放行。
