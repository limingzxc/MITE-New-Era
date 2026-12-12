# 交付与验收索引

更新：2026-12-12（Asia/Shanghai）。本索引遵循 [功能交付与审核](../功能交付与审核.md)。AI复核独立记录，所有功能均无人工作出的 `accepted` 结论；M0/M1均未放行。

## 功能状态

| 功能 | 状态 | 本批证据 | 尚未完成 |
| --- | --- | --- | --- |
| [A00-01 范围与来源](A00-01.md) | `awaiting_human_review` | 文档链接/锚点与归档工具检查；完整文档归档 | 人工核对范围与来源；玩法测试不适用 |
| [A01-01 IMixins 启动](A01-01.md) | `awaiting_human_review` | 9项关联JUnit；开发/重混淆专服和客户端；required指定失配；完整候审包 | 人工审核代码/启动/诊断 |
| [A02-01 整数损伤](A02-01.md) | `in_progress` | 12项关联JUnit；两种专服注册样本/codec/隔离容器夹具 | 真实C0E→S32、双客户端、保存重进/重连/实际拾取、有断言可观察结果、人工审核 |
| [A03-01 玩家生命周期](A03-01.md) | `in_progress` | 28项关联JUnit；两种专服Entity/NBT/Forge Clone/codec夹具 | 真实网络登录/重登/维度/死亡重生/保存、双客户端完整状态可观察入口、人工审核 |
| [A04-01 测试与报告入口](A04-01.md) | `in_progress` | 88项JUnit；专服各3/3、客户端各1/1；故意失配和路径回归 | 宿主/客户端接入CI、真实网络/双客户端测试及报告入口、人工审核；保留原范围 |
| [B01-01 经验规则内核](B01-01.md) | `awaiting_human_review` | 独立纯规则15/15、同版全项目88/88及完整候审包 | 人工规则/边界决定/夹具审核；XP桥接另验 |
| [B02-01 单步hunger兑换](B02-01.md) | `awaiting_human_review` | 独立纯规则15/15、同版全项目88/88及完整候审包 | 人工规则/边界决定/夹具审核；完整FoodStats接管另验 |

## 本批运行与边界

唯一批次 `2026-12-12-runtime-staging-review`，行为清单 SHA-256 `534a8521f367221b8d792ec677cbbdb268ba52f707dcd3dcc57b9b701c6c5156`。完整命令、JDK路径、起止时间、退出码及source_unchanged见包内 `evidence/build/reports/delivery/run-manifest.json`。

| 跑次 | 开始～结束（Asia/Shanghai） | 结果与范围 |
| --- | --- | --- |
| `unit` | 2026-12-12 01:13:03～01:13:20 | exit0；13 suites、88/88，失败/错误/跳过均0；test build含格式/Checkstyle检查；source_unchanged=true |
| `server-dev` | 2026-12-12 01:14:44～01:15:07 | exit0；A01/A02/A03三个顶层宿主检查3/3；source_unchanged=true |
| `server-obf` | 2026-12-12 01:15:52～01:16:19 | exit0；当前MITE主JAR+唯一UniMixins实际加载；相同三个宿主检查3/3；source_unchanged=true |
| `client-dev` | 2026-12-12 01:16:55～01:17:21 | exit0；真实LWJGL显示/主菜单及client probe，1/1；source_unchanged=true |
| `client-obf` | 2026-12-12 01:17:41～01:18:09 | exit0；重混淆JAR实际加载；相同启动smoke1/1；source_unchanged=true |
| `mixin-failure` | 2026-12-12 01:18:47～01:19:03 | exit1是预期；指定probe/缺失目标/InvalidInjectionException命中，正常宿主未通过；无XML，启动前失败，保留日志；source_unchanged=true |

路径回归：开发/混淆两模式将 `mods` 指向同目录 `config` 的Windows junction均被guard准确拒绝，exit1、游戏宿主未启动、config哨兵SHA保持；2/2通过。见包内 `isolated-path-regression.json` 与两份日志。两份obf staging报告对主JAR/UniMixins逐文件记录源与副本SHA；主JAR与本批构建SHA一致。

开发/混淆专服结果只证明隔离Entity/NBT/codec/Container夹具，不代表真实C0E handler/S32、在线重登/传送/死亡重生或playerdata磁盘重进。客户端smoke只到主菜单，不代表世界交互或人工画面审核。

## 历史保留

运行清单保留此前全部失败/超时/成功跑次，日志轮换副本和首轮宿主失败也随包保存。`536efa3d…` 的首次开发专服成功、重混淆缺缓存/未加载MNE超时；`00d14200…` 的单测成功，以及 `4380c110…` 的先前四模式成功都属于历史。当前状态仅绑定本批 `534a8521…` 重新运行的六项，历史结果不自动套用；format修改源码的 source_unchanged=false 跑次也不计当前测试通过。

完整包的 `review.json` 标注 `human_review=not_reviewed`、`acceptance=not_accepted`；归档脚本不证明报告来自当前代码，另由版本交叉核验及独立恢复报告提供该证据。

## 本次候审批次

| 绑定项 | 内容 |
| --- | --- |
| 批次 / 基线 | `2026-12-12-runtime-staging-review` / `a83337e25052d6c432117604885d07bd30d98705` |
| 行为版本 | `534a8521f367221b8d792ec677cbbdb268ba52f707dcd3dcc57b9b701c6c5156`；审核包 `evidence/build/reports/delivery/behavior-version.json` 列出逐文件 SHA-256 |
| 完整代码 / 测试 / 文档差异 | `build/review/2026-12-12-runtime-staging-review/changes.patch` 与 `untracked/`；完整补丁 SHA-256 读取同目录 `manifest.json` 的 `files["changes.patch"].sha256` |
| 完整可恢复源码 | 同目录 `source.zip`；SHA-256 读取 `manifest.json` 的 `files["source.zip"].sha256`；逐文件与已删除 tracked 文件见 `source-files.json` |
| 产物与报告 | 同目录 `evidence/` 保存 JAR、13份 JUnit XML、开发/重混淆 host/client XML、运行清单、完整日志、历史失败、路径回归及所用工具副本；全部哈希在 `manifest.json` |
| 版本交叉核验 | `evidence/build/reports/delivery/review-binding-verification.json`：对照冻结清单、同版跑次、实际 XML、日志、JAR 和两份 staging 哈希。归档脚本只复制证据，版本绑定另由此核验记录说明 |
| 完整性与独立恢复 | 先校验 `SHA256SUMS` 和 `manifest.json`。外置核验报告 `build/review-verification/2026-12-12-runtime-staging-review.json` 记录源码 ZIP 在空目录的独立恢复、逐文件/删除列表与 base+补丁+untracked 的一致性，不改变已归档文件 |
| 人工结论 | 尚未审核；AI 代码/证据复核与工具执行均不计人工通过；没有 `accepted` 结论 |

以上批次路径使用代码格式，避免文档在归档生成前链接到不存在目录。补丁/ZIP 哈希引用包内 manifest 字段，manifest 自身哈希在 SHA256SUMS，避免文档与源码 ZIP 互相包含哈希造成循环。真实游戏/CI 未关闭项仍按本功能原范围保留。
