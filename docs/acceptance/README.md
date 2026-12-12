# 交付与验收索引

更新：2026-12-12（Asia/Shanghai）。遵循[功能交付与审核](../功能交付与审核.md)。人工尚未作出accepted结论，M0/M1未放行。

## 当前批次：持久化与生产规则续开发

提交前完成A03-03玩家状态拒载与保存保护，以及D02-01制造会话、E04-02工作格修理报价两项纯规则开发。完整证据及可恢复源码见[本批记录](batches/2026-12-12-persistence-crafting-repair.md)。三个子项均为`awaiting_human_review`，人工尚未审核。

同版全项目413/413单测、开发/重混淆专服各11/11及客户端启动smoke各1/1通过，失败/错误/跳过均0；Python工具11/11、文档检查通过。A03-03真实账号登录/完整存档重进/双客户端仍待验证；D02/E04的游戏宿主与事务接线不在本子项范围。AI复核不计人工通过，父任务和阶段不放行。

## 提交交接与砂砾规则续开发

此前改动已提交并推送为 `23cfdb7`，远端CI完成350/350单测、11项工具测试和文档检查，见[提交回执](batches/2026-12-12-commit-handoff.md)。历史审核包和人工操作继续绑定原产物，不因推送或重建而自动换版。

新增 [C04-01 砂砾分层掉落规则](C04-01.md)，覆盖普通分支短路、Fortune上限、递进矿物链与下界砂砾映射。它只给出普通委托或抽象特殊候选，不接管真实方块破坏、物品注册或掉落实体。实际测试、冻结版本与候审状态以该卡为准；C04父任务及M2未放行。

## 已收到的游戏内人工操作结果

2026-12-12用户在本聊天确认前台清单“全部通过”，已在[人工清单](manual/2026-12-12-ingame-checklist.md)登记G01～G15、D01～D03，共18项。
结果绑定行为版 `699c4888…` 和主JAR `2ab52fc0…`；A02/C01-02卡已追加本版记录，不追溯覆盖旧批次。
D04、H组及双客户端未推定通过。样品禁止改名是临时原版铁砧入口保护；R196允许合法改名，正式命名分支仍待实现。
本次确认不扩大为未执行范围或父任务验收。

## 当前批次：人工审核准备与接入收尾

最新冻结版已完成自动验证，可开始三个子项的人工审核。推荐先审独立维修报价，再审默认关闭的FoodStats实验和隔离采掘适配；完整可玩闭环仍未完成。见[本次审核入口及四个维修向量](batches/2026-12-12-review-readiness.md)。

| 功能 | 状态 | 当前证据 | 未关闭 |
| --- | --- | --- | --- |
| [E04-01 维修报价](E04-01.md) | `awaiting_human_review` | 27/27，只读规则 | 人工；真实砧/材料映射/库存提交另验 |
| [B07-01 FoodStats实验](B07-01.md) | `awaiting_human_review` | 35项关联JUnit；两模式真实宿主雨/水、回血、死亡早退 | 人工；气候/身份事实、普通食品、HUD/在线双端 |
| [C03-02 采掘宿主适配](C03-02.md) | `awaiting_human_review` | 2项适配、25项规则；两模式费用/去重/完成计划 | 人工；挖掘事件、破坏/掉落/损伤/网络 |

行为版本 `699c4888…`，同版全项目350/350、专服各10/10、客户端主菜单各1/1通过，失败/错误/跳过均0。完整差异、源码、JAR与报告位于 `build/review/2026-12-12-review-readiness/`；SHA和复现步骤见批次记录。旧候审包保留，未登记功能不会自动继承本版验收。AI复核不计人工通过，父任务和阶段未放行。

## 当前批次：并行续开发

三项规则和一项状态接入并行开发，由统筹统一冻结与测试。完整报告见[并行续开发批次](batches/2026-12-12-parallel-followup-development.md)。最终同版验证已完成；四项功能均在 `awaiting_human_review`，尚未人工审核，不能据此放行父项。

| 功能 | 当前范围 | 尚未关闭 |
| --- | --- | --- |
| [B03-02 长期营养权威状态](B03-02.md) | 12/12；真实Forge隔离实体压缩NBT、clone/codec断言 | 自动FoodStats调度、Forge坏IEEP拒载、真实账号重登/双端；人工审核 |
| [B04-01 食物摄入会话](B04-01.md) | 26/26；同版单测通过 | 原版入口替换、库存原子提交、FoodStats/容器/网络；人工审核 |
| [C03-01 采掘计划规则](C03-01.md) | 25/25；同版单测通过 | Forge采掘接入、方块与物品提交、去重；人工审核 |
| [D01-01 有序配方与制造报价](D01-01.md) | 28/28；首匹配与P08报价纯规则通过 | 真实902顺序/见证、动态配方/容器接入；人工审核 |

本批四项共91个关联JUnit用例；同版项目全量320/320、两种专服各8/8和两种客户端各1/1通过。未登记的历史功能仍沿用其绑定版本状态，不自动随本轮复验或接受。

## 当前批次：内容与宿主接入

三位子代理并行完成经验桥接、最小内容定义和日期/月相；统筹者集成、补齐高耐久样品的原版铁砧旁路保护，并推进真实 `clonePlayer` 回归。完整证据与版本见[内容与宿主开发批次](batches/2026-12-12-integration-development.md)。此前本地改动完整保留，本轮未提交或推送。

| 功能 | 当前范围 | 尚未关闭 |
| --- | --- | --- |
| [B01-02 经验桥接实验](B01-02.md) | 显式启用的rawXp公开写入口、真实容量和NBT/codec | 全费用入口、死亡债务、HUD、真实在线双端；默认关闭 |
| [A03-02 真实Clone修复](A03-02.md) | 真实clonePlayer的独立属性、owner、生命容量顺序及死亡投影 | 在线传送/重生、坏NBT拒载及人工审核 |
| [C01-01 最小内容定义](C01-01.md) | 品质/材质/铜物品/食物profile与严格引用校验 | 游戏注册/摄入/完整工具；未知食物item不激活 |
| [C01-02 原版修理保护](C01-02.md) | 两种合成网格和铁砧样品保护，实际隔离容器点击守恒 | 正式维修/附魔/真实C0E→S32及人工审核 |
| [F01-01 日期与月相](F01-01.md) | 已核日期查询与真实World只读适配 | 时间推进、天气/渲染接管；人工规则审核 |

逐功能状态、最终数量和版本绑定以本批记录和验收卡为准。历史批次保留原测试、产物与人工状态；新版本不会自动继承历史验收。

## 当前批次：规则续开发

最新从远端拉取至 `dca22dd`；本轮并行完成 B03-01、B06-01，统一测试、宿主入口复跑和可恢复归档见[规则续开发批次](batches/2026-12-12-followup-rules.md)。代码保留本地工作区，尚未提交或推送。

EULA 后追加验证：[专服批次](batches/2026-12-12-eula-runtime.md)记录开发与重混淆专服各3/3通过，以及指定 required Mixin 失配演练通过验证器；旧运行绑定 `5959d6cc…`，本轮新行为版本为 `f70e36d2…`。

| 功能 | 状态 | 当前证据 | 尚未关闭 |
| --- | --- | --- | --- |
| [B03-01 长期营养与糖抵抗](B03-01.md) | `awaiting_human_review` | 25/25；同版全项目183/183；专服各3/3、客户端各1/1 | 人工规则确认；PlayerState/FoodStats/Potion接入与真实生命周期另验 |
| [B06-01 行动成本](B06-01.md) | `awaiting_human_review` | 12/12；同版全项目183/183；专服各3/3、客户端各1/1 | 人工边界确认；Forge事件、活动事实采集/去重与宿主接入另验 |
| [B02-02 恢复与饥饿请求](B02-02.md) | `awaiting_human_review` | 19/19；完整审阅包 | 人工规则/接口边界审核；实际FoodStats接入另验 |
| [B05-01 基础状态效果](B05-01.md) | `awaiting_human_review` | 18/18；完整审阅包 | 人工审核；实际毒杀/效果存储/吸收属性回调另验 |
| [C07-01 物品损伤](C07-01.md) | `awaiting_human_review` | 21/21；完整审阅包 | 人工边界决定；真实材质/对象身份/残余物/栈接入另验 |
| [A04-02 版本绑定验证](A04-02.md) | `in_progress` | 新增7项Python回归；本轮unit/专服/客户端入口均通过 | 远端CI、真实网络/双客户端和人工审核 |

本轮统一回归为183/183，Python工具11/11，文档链接检查通过；远端CI、真实网络/双客户端、世界交互、存档重进和人工审核仍未完成。历史规则批次归档仍记录其当时证据，不被后续运行改写。

## 历史批次：runtime-staging-review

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
