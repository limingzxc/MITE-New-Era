# G03-COW-HIDE 普通成年牛死亡掉落皮革

状态为 `awaiting_human_review`。按[功能交付与审核](../功能交付与审核.md)绑定基线与归档补丁。人工自然生存复现待做。

## 范围与版本

| 字段 | 内容 |
| --- | --- |
| 功能 | [G03 前期](../R196-移植任务表.md) 服务 C06 自然取材。默认普通生存世界，普通成年牛死亡时先掉 1～3 张既有皮革，掠夺无加成。 |
| 规则 | [实体玩法索引](../reference/mite-r196-2026-12-11/docs/规则图谱/entity-rules.md) E-038、E-248。[CRAFT-005](../reference/mite-r196-2026-12-11/docs/03-采集制造与装备.md) 一皮四筋仅说明下游需求。 |
| 边界 | 保留原生服务端资格、幼体、doMobLoot、Forge 死亡与掉落取消、其他产物和牛子类行为。无健康门槛。制筋、肉量规则、其他生物、畜牧、UI、铜镐闭环不在本项。 |
| 依赖 | 按用户授权只取宿主和现有皮革。G03 父依赖 F07/G01，C06 依赖 C04/C05/B04 和 F06 前期，均未整体放行。[A01](A01-01.md)、[A04 清单](A04-03.md) 候审，[A04 入口](A04-02.md) 进行中。[G03-16](G03-16.md) 是独立健康周期。隔离结果暂定。 |
| 版本 | 基线 `d81ed10c798ad6a188d49aae7bdb9492489b6812` 加包内 `build/G03-COW-HIDE/code.patch`（实现、测试和宿主清单），SHA-256 `3a204b100a6a0c08562cc13bf6916711f8f9fe6c14fa58e5daf3219179c2cd30`。行为清单 SHA-256 `753604a37911fe4097e88ae07c42dd8f7b581ae4ac384f228ebae363f7d0064e`。 |
| 产物 | `build/libs/mitenewera-d81ed10-codex-g03-natural-cow-hide+d81ed10c79-dirty.jar` SHA-256 `6aad15b216ba7ada1720117f028e8a6af5d6881b5f94a7fccd54658902d0bf57`，dev JAR 为 `188767da279e4208be0a6129525835ae599f4d6c6bb59616ec5c432661e09246`。 |
| 归档 | `D:/MITE-Codex-Storage/runtime/artifacts/G03-COW-HIDE-d277/G03-COW-HIDE.zip`，同目录 SHA256SUMS。包内 manifest.json 记录含文档的 changes.patch 及每份证据哈希。重复快照按哈希在 build/libs 保留一份。 |
| 环境 | 2026-12-18 UTC，Windows，PowerShell 7，Gradle 9.7.1，工具链 17，游戏 Java 8u514，Minecraft 1.7.10 / Forge 10.13.4.1614 / UniMixins 0.3.1。无新依赖、内容、配置、存档字段或协议。 |

## 接入与边界

G03_COW_HIDE 在 EARLY/common 注册 MixinEntityCow_Hide。目标 Forge 的 EntityLivingBase.onDeath 先走死亡事件，再由服务端在非幼体且 doMobLoot 开启时调用 EntityCow.dropFewItems(ZI)V（func_70628_a）。LivingDropsEvent 在捕获完全部候选后才触发，禁掉落时仍可能收到空列表。在此重建皮革会混淆空列表来源，故在原始皮革循环前修改数量。

只重定向第二次 Random.nextInt(I)I，ordinal 1，require 和 allow 均为 1，失配阻断加载。CowHideDrops 对精确普通牛将原掠夺项替换为 1，保留首抽 nextInt(3)、皮革循环、后续肉类两抽及 Forge 捕获与取消。子类沿用宿主随机。少抽一次会移动后续随机序列，肉量算法和生熟分支不变。遵照死亡条目沿用宿主死亡资格，不另设击杀者或健康条件。等概率沿用目标宿主首抽，不主张跨版本种子同序。

## 测试代码与实际执行

| 用例 | 输入及期望 | 结果 |
| --- | --- | --- |
| CowHideDropsTest | 0/1/2 加一，掠夺随机上界 1/2/3/4/256 不耗随机，排除目标只调用一次原随机 | 3/3 |
| G03-COW-HIDE，CowHideHostCheck | 隔离主世界 (72.5,240,72.5)，1 HP 牛，生存 EntityPlayerMP 连续攻击两次，死亡事件重设种子 0/2/4，掠夺 0 和 III 均先掉 1/2/3 张。生肉和燃烧熟肉按原算法，候选与世界生成序列相同，死亡仅一次 | 开发、重混淆专服各 20/20，均含本项 |
| 同一宿主拒绝与委托 | 空手，幼体年龄 -100、关闭 doMobLoot 均无物品，取消死亡不进掉落，取消掉落不入世界，蘑菇牛种子 0 仍无皮。同步检查，无额外 tick | 两专服均通过 |
| A01-client-startup 内 CowHideClientCheck | WorldClient 普通牛死亡，捕获和世界均无物品 | 开发、重混淆客户端各 1/1 |
| 回归与构建 | 全量 test build 含宿主隔离检查，定向含本项 3、G03-16 共 9、A01 启动 11，Python 工具 | 全量 1759/1759，定向 23/23，工具 21/21，构建成功 |
| 指定负例 | A01 required 探针、缺失目标、InvalidInjectionException 三项命中且无正常 XML | 1/1，预期 exit 1，非牛皮专属失配模拟 |

上述正向测试失败、错误、跳过均为 0。两份 obf-staging 报告核对主 JAR 与装载目录副本一致。实际命令及时间见 build/reports/delivery/run-manifest.json，各次 runs 目录有 result.json、run.log、行为清单、适用 XML。定向参数及报告、工具日志和文档检查在 build/G03-COW-HIDE。定向测试替换默认 XML 后，从同版 unit 快照恢复全量 XML，重新检查文档链接。

每个 PowerShell 7 进程在树根先运行首行，专服复用本机用户此前已接受的两套对应隔离测试 EULA 文件。全量使用原脚本默认参数，其余 Gradle 运行通过包内 run.py 或 focus-args.txt 指定离线、物理缓存与 JDK 17。复现时将包内 build/G03-COW-HIDE 放回对应位置，按本树物理缓存路径更新定向参数。

```powershell
& 'D:/MITE-Codex-Storage/runtime/Use-MiteBuild.ps1'
$py='C:/Users/PC/AppData/Local/Python/pythoncore-3.14-64/python.exe'
& $py scripts/verify_delivery.py unit --timeout 600
& $py -B build/G03-COW-HIDE/run.py server-dev server-obf client-dev client-obf mixin-failure
& $py -B -m unittest discover -s scripts -p 'test_*.py' -v
$focus=Get-Content build/G03-COW-HIDE/focus-args.txt
$focus[2]=(Get-Item -Force .gradle).LinkTarget
& .\gradlew.bat @focus
# 从本次 unit 快照恢复默认测试目录中的全量 XML 后检查既有卡片链接
& $py scripts/check_docs.py --check-anchors --report build/reports/docs/links.json
```

## 人工复现与审核

| 场景 | 操作与预期 | 观察及结论 |
| --- | --- | --- |
| 自然狩猎 | 核对主 JAR 哈希，新建普通随机默认生存档，无指令、创造、赠物、营地、预放或测试开关。找到自然成年牛，清点库存，逐只徒手或用自制武器猎杀并完整拾取，每只增加 1～3 张皮，无重复。 | 未执行，待审核 |
| 边界与重进 | 自然遇到幼牛时验证无皮。记录拾取后总数、保存退出再进入，库存不增不减。掠夺与取消边界另审隔离日志与代码。 | 未执行，待审核 |

审核人限用户或明确指定者。审核日期、所审代码与产物哈希、规则和测试复核、实测记录、明确结论与原文均待补。AI 辅助复核已核对目标调用链、测试清单、报告与哈希，不计人工审核。

## 问题、复审与交付结论

未验收。自然世界及重进、真人双端联机未验证。客户端检查仅覆盖隔离启动与客户端拒绝结算。待同版人工审核，不放行 G03、C06 或后续阶段。
