# 2026-12-12 内容与宿主接入开发批次

本批在 `dca22ddda846d7d99c5bb54bf23aa212201b3ecb` 的既有本地改动上继续开发。三位子代理并行实现经验桥接、内容定义与世界时钟；统筹者集成、补齐原版修理保护，随后依据交叉复核修复真实玩家 Clone。全部既有改动保留，本轮未提交或推送。人工审核未完成，不放行任何父任务或阶段。

## 范围与当前状态

| 功能 | 状态 | 实际证据 | 边界 |
| --- | --- | --- | --- |
| [B01-02 经验桥接实验](../B01-02.md) | `awaiting_human_review` | 新增5项状态回归，PlayerState套件20/20；真实公开addExperience、容量、NBT与codec的host两模式各通过 | 显式启用；费用产物、完整死亡债务、HUD、在线双端与坏NBT拒载仍未完成 |
| [A03-02 真实Clone修复](../A03-02.md) | `awaiting_human_review` | 2/2补丁契约；两模式各一个host包含6次真实clonePlayer | 默认关闭XP实验时也保护本模组状态独立；不改其他IEEP对象身份/init语义 |
| [C01-01 最小内容定义](../C01-01.md) | `awaiting_human_review` | 18/18；8品质、3材质、2铜物品和2食物profile，未知食物item拒绝激活 | 仅定义查询；没有正式游戏注册或配方开放 |
| [C01-02 原版修理保护](../C01-02.md) | `awaiting_human_review` | 3/3；真实2×2/3×3/铁砧，隔离slotClick与输入/背包/XP守恒两模式通过 | 样品范围；不把直接容器调用当作真实C0E→S32网络交易 |
| [F01-01 日期与月相](../F01-01.md) | `awaiting_human_review` | 16/16；真实World只读采样的host两模式通过 | 不修改时间推进、天气、渲染或网络 |

既有营养、行动费、状态效果、物品损伤与其他测试全部纳入229项回归；其原候审范围和历史版本继续保留，不能将本批新代码冒充此前人工已验收版本。

## 最终冻结版本与实际执行

行为清单 SHA-256：`0caddc93f877ef5cb1f80df79354c09a41ae0c3eebacf7d127da8ce645cfab4a`。所有六个最终跑次 `source_unchanged=true`。环境：Windows/PowerShell、Gradle9.7.1、daemon JDK25、游戏Java8；主JAR中PlayerState字节码major52。无新外部依赖。所有时间为2026-12-12 Asia/Shanghai。

统一命令为 `python scripts/verify_delivery.py <mode> --timeout 600`（unit），其余模式 `--timeout 300`。实际wrapper参数、UTC起止、退出码、XML/日志/JAR副本逐文件SHA由 `build/reports/delivery/run-manifest.json` 留存。

| 模式 | 时间 | 结果 | 不可覆盖报告目录（位于build/reports/delivery/runs/） |
| --- | --- | --- | --- |
| unit | 13:27:15～13:27:41 | 229/229；22 suites；失败/错误/跳过0；完整build、Checkstyle与格式检查通过 | `20261212T052715.170045Z-unit` |
| server-dev | 13:28:04～13:28:24 | 7/7，包括真实Clone、经验、修理与时钟；失败/错误/跳过0 | `20261212T052803.989728Z-server-dev` |
| server-obf | 13:28:43～13:29:08 | 同版主JAR与UniMixins实际加载；7/7 | `20261212T052843.922085Z-server-obf` |
| client-dev | 13:29:35～13:29:57 | 真实显示/主菜单启动1/1，默认关闭经验实验 | `20261212T052935.543387Z-client-dev` |
| client-obf | 13:30:16～13:30:40 | 同版重混淆JAR主菜单启动1/1 | `20261212T053016.356618Z-client-obf` |
| mixin-failure | 13:31:06～13:31:18 | Gradle exit1为预期；指定probe、缺失目标、InvalidInjectionException准确命中，验证器通过 | `20261212T053106.659649Z-mixin-failure` |
| Python工具 | 13:32前后 | 11/11；`tooling-integration-result.json`与完整日志保留 | `build/reports/delivery/` |
| 文档 | 归档前 | 本地链接/锚点检查通过，实际数量以 `build/reports/docs/links.json` 为准 | 同报告 |

故意失配演练会删除其拥有的旧正常XML，随后将最终专服成功跑次的两份不可覆盖XML逐字节恢复至 `build/test-results/host/`，仅用于汇总归档；真实运行来源仍为上述跑次，不伪称失配跑次生成了正常报告。历史首轮227项/6个host的行为版本 `7e8d96c8…` 也在run-manifest保留，最终候审只绑定本节六次。

## 修复与独立复核

高耐久样品已有的setNoRepair只覆盖CraftingManager表外同物修理；原版ContainerRepair仍能独立合并/改tag。本批通过显式类型标记和common EARLY required注入封住两个铁砧输入，清空旧输出与费用，保留普通原版命名控制组。

真实Forge clonePlayer(true)先复制生命、再共享扩展属性map并init，最后才发Clone事件。仅发布事件的旧夹具遗漏了生命8提前截6以及源PlayerState owner被改绑。本批在生命复制前准备目标容量，仅浅复制属性map并替换本模组key，保留其他mods原对象/init行为。bridge关/开及keepInventory关/开均由真实方法验证；死亡投影也在发送快照前重建。候审状态不表示完整在线传送/复活已经验证。

子代理交叉只读复核已确认内容数值/未知准入、时钟公式/维度语义、修理保护和Clone顺序；AI审查不计人工通过。已发现的坏NBT问题仍保留：Forge对IEEP加载异常记录后继续加载，错误数据需要后续明确拒载策略；纯readFromNBT原子拒绝测试不能替代这个宿主策略。

## 审阅对象与归档

| 对象 | 绑定 |
| --- | --- |
| 完整候审目录 | `build/review/2026-12-12-integration-development-v2/` |
| 完整源码/补丁 | `source.zip`、`source-files.json`、`changes.patch`及`untracked/`；SHA-256由包内manifest和SHA256SUMS绑定，不用文档/源码互相包含自身哈希 |
| 运行主JAR | `mitenewera-dca22dd-main+dca22ddda8-dirty.jar`；SHA-256 `aa2e4126bba78b47ad8f50c714604ba3dbb16da7104b3c64d060b36f002b2883` |
| 开发JAR | `mitenewera-dca22dd-main+dca22ddda8-dirty-dev.jar`；SHA-256 `8d599c29529aefa6c60ef529df4b8623b00475e5b5ffa2824a29b05914a68322` |
| 版本交叉核验 | `evidence/build/reports/delivery/integration-binding.json`逐项验证六跑次、源码清单、报告/日志/JAR副本哈希、混淆staging与字节码。目录中其他旧JAR仅为历史，不是当前运行对象 |
| 可恢复性核验 | 外置 `build/review-verification/2026-12-12-integration-development.json`；校验包内全部哈希与source.zip独立逐字节恢复；base+完整patch+untracked恢复的内容也经核验，文档换行差异逐项登记，不伪称补丁恢复逐字节相同 |
| 人工状态 | `human_review=not_reviewed`，`acceptance=not_accepted`；五张卡均等待人工结论 |

恢复注意：Windows工作区部分文档为CRLF，而Git补丁按仓库规则输出LF。最早候选包保留在无v2后缀目录；最终候审包使用v2，源码ZIP逐字节保持当前文件。base+patch+untracked路径可恢复相同文本，但其32份文档存在换行差异（含未改的参考快照）；若需要逐文件哈希完全一致，应从source.zip恢复到空目录，或按外置报告的差异清单从ZIP取回这些文档。包内通用RESTORE.md的补丁恢复步骤不能独自保证原始换行；此处说明和外置报告为本批补充。

归档工具只复制证据；版本绑定与恢复核验独立执行。真实在线C0E/S32、磁盘重进、双客户端、完整死亡/费用链、远端CI及人工审核均未完成。EULA沿用此前已确认的隔离运行目录，不新增接受操作。

## 后续可执行工作

1. A03/B01：坏NBT拒载策略与有断言的磁盘存读档、真实网络生命周期；完整费用入口审计并改道后才扩大XP实验。
2. B02/B03/B05/B06：把候审纯规则接到唯一服务器状态提交入口，验证原版代谢/状态效果与费用不会重复执行。
3. C01/C02：用已核定义承载正式工具/食物，完成品质/栈限制与真实容器网络守恒，再开展C03采集和D01生产。

上述仅为下一批顺序，不是本批已实现内容。人工审核须对应此处冻结的代码与产物；沉默和AI复核不构成人工通过。
