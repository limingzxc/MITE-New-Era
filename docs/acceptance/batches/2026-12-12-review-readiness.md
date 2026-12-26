# 2026-12-12 人工审核准备与接入收尾

旧版规则包完整，但最新工作区有未冻结接入及失败，因此本轮继续收尾。以下三个子项现可独立人工审核；完整玩法、父任务和阶段尚未验收。代码在既有本地改动上继续，未提交或推送，旧候审包保留。

## 逐功能状态

| 功能 | 当前范围 / 状态 | 自动证据 | 仍未交付 |
| --- | --- | --- | --- |
| [E04-01 砧材料修理报价](../E04-01.md) | 只读独立规则；`awaiting_human_review` | 27/27，含材料份数、尾数、锁链乘除顺序、整数边界与拒绝 | 真实材料映射、砧容器/库存、费用/磨损、网络与保存 |
| [B07-01 FoodStats实验](../B07-01.md) | 默认关闭的阶段接入；`awaiting_human_review` | 35项关联JUnit；两模式真实FoodStats局部雨/水、兑换、治疗/费用、死亡早退 | 普通食品入口、气候/身份/附魔事实、和平入口、HUD及在线双端 |
| [C03-02 采掘宿主适配](../C03-02.md) | 隔离适配器；`awaiting_human_review` | 2项适配值测试、25项采掘回归；两模式宿主去重、总tick推进、费用与完成计划 | ItemInWorldManager/事件接线、进度/权限事实、破坏/掉落与真实工具损伤 |

三项人工均未审核，AI交叉复核不计人工通过。测试通过不放行B07/C03/E04或任何阶段。B07仍须显式开启，C03没有接管游戏内左键破坏。

## 本轮修复与失败历史

- 维修测试将两份材料误按一份断言；依据DIFF-P-024修为消费2、修复40、余60，并新增链甲 `101*2/3=67` 顺序回归。旧349项/1失败保存在 `20261212T092853.618789Z-unit`。
- 先增加真实屋顶断言，旧B07实现在屋顶下按全球雨天收费，实际0.0025000002、预期0.002；修为脚/头两点实际雨暴露，水单独采样。治疗使用固定干燥环境，精确断言生命+1、一次费用和回血进度。
- C03夹具用昼夜时间模拟总tick，下一tick仍被去重；改为显式推进总时间，并断言只改昼夜时间仍不能重复推进/收费。方块准备核对最终block/meta，接受原版幂等返回false。

两项宿主失败在 `build/reports/delivery/runs/20261212T100102.649765Z-server-dev` 实际复现，source_unchanged=true，XML/日志保留，未记为通过。修复后以下五次全部同版通过。

## 冻结版本与实际执行

基线 `dca22ddda846d7d99c5bb54bf23aa212201b3ecb`；行为清单SHA-256 `699c488897e58df77b7de03eb6c8184fb2785cdc42f692fa203d897c2b913e5b`。Windows/PowerShell/Python3.14.7/Gradle9.7.1；daemon JDK25、游戏Java8，无新增依赖。时间为2026-12-12 Asia/Shanghai。

以下命令均为 `python scripts/verify_delivery.py <模式> --timeout <秒数>`；每次完整Gradle参数、起止UTC和独立副本哈希在对应 `result.json`。

| 模式 / 秒数 | 时间 | 实际结果 | `build/reports/delivery/runs/`下目录 |
| --- | --- | --- | --- |
| `unit / 600` | 18:04:45～18:05:15 | 350/350 | `20261212T100445.557892Z-unit` |
| `server-dev / 300` | 18:05:30～18:05:52 | 10/10 | `20261212T100530.145455Z-server-dev` |
| `server-obf / 300` | 18:06:19～18:06:45 | 10/10 | `20261212T100619.541295Z-server-obf` |
| `client-dev / 300` | 18:07:01～18:07:28 | 1/1 | `20261212T100701.367206Z-client-dev` |
| `client-obf / 300` | 18:08:32～18:08:57 | 1/1 | `20261212T100832.610109Z-client-obf` |

五次exit0，source_unchanged=true，失败/错误/跳过均0。宿主一个检查含多个场景，不把内部断言数冒称XML用例数。客户端只到主菜单，专服为隔离实体/容器/World夹具；未证明世界交互、真实账号在线网络、存档重进或双客户端。

工具命令 `python -m unittest discover -s scripts -p "test_*.py" -v`：11/11，报告 `build/reports/delivery/tooling-tests.log` / `tooling-result.json`。文档命令 `python scripts/check_docs.py --check-anchors --report build/reports/docs/links.json`，42份文档、193个本地链接、1个锚点，0错误；4个外链未抓取。远端CI未运行。构建format/Checkstyle通过，不单独当功能测试。

## 完整差异、产物与审核对象

| 对象 | 绑定 |
| --- | --- |
| 主JAR | `mitenewera-dca22dd-main+dca22ddda8-dirty.jar`；SHA-256 `2ab52fc0a2fdd58dd979596edb09206815b335a88f408cd37ef5e0843bd894a7` |
| 开发JAR | 同名前缀 `-dev.jar`；SHA-256 `0c1d4e7313ceff8ec61a4acad6698050d38c909a72547b6e1dc19f0587771e6f` |
| 实际重混淆装载 | 两种obf staging源/目标SHA一致，主JAR与上值相同，含唯一UniMixins；真实运行日志与必需断言通过 |
| 完整源码/补丁 | `build/review/2026-12-12-review-readiness/source.zip`、`changes.patch`及`untracked/`；各SHA读取包内 `manifest.json` 对应字段，manifest自身SHA在 `SHA256SUMS`，避免自引用 |
| 版本交叉核验 | 包内 `evidence/build/reports/delivery/review-binding-verification.json` 核对五次冻结清单、XML/日志/JAR副本和两种obf目标；归档脚本本身不证明版本关系 |
| 复现证据 | 包内 `evidence/` 保存跑次、历史失败、测试报告、主/开发JAR和工具报告；源码恢复方法见 `RESTORE.md` |
| 人工状态 | `human_review=not_reviewed`、`acceptance=not_accepted`；三项须用户或明确指定审核人逐项确认 |

审核时校验SHA256SUMS和manifest，使用包内产物，避免之后build/libs中的同名文件被覆盖。源代码恢复后须先对照行为清单。历史候审功能不自动继承本版验收。

## 建议人工审核顺序

先审 **E04-01**：独立报价规则，无需准备完整游戏世界。核对以下四个向量，以及拒绝情况不暴露可提交条款：

| 输入 | 预期 |
| --- | --- |
| max1000、damage600、cost4、材料5 | 消耗2、修复500、余100 |
| 余damage100再报价、材料3 | 消耗1、修满 |
| max100、damage100、cost5、材料2 | 消耗2、修复40、余60 |
| 锁链max101、damage100、cost3、材料1 | 修复67、余33；先乘2再除 |

亲自复跑时，将source.zip恢复到空目录并按[开发说明](../../../README.md#开始开发)准备工具链，运行 `python scripts/verify_delivery.py unit --timeout 600`，核对27项 `RepairQuoteRulesTest`。检查规则来源、测试代码调用公开报价接口和实际XML；该夹具只出报价，不消费真实库存。

再审B07/C03：按归档hostTests入口运行两种专服，核对各卡代码与对应稳定ID，重点看屋顶/室外雨、回血及费用恰好一次、昼夜时间不绕过去重、完成请求幂等。当前本机沿用操作者已经接受EULA的隔离目录；其他环境由操作者自行确认，脚本不代为同意条款。这里只确认阶段适配器的真实宿主调用，完整在线接线另验。

人工结论须明确功能ID、上述行为版本及JAR哈希，可在本聊天逐项给出同意或修改意见。未确认项目继续 `awaiting_human_review`；AI运行、复核和归档均不算人工通过。

## 同版提交与远端构建

2026-12-12 20:04:29～20:04:48（北京时间），提交前重跑 `python scripts/verify_delivery.py unit --timeout 600`，350/350 通过，退出 0。证据位于 `build/reports/delivery/runs/20261212T120429.845828Z-unit/`。Python 工具测试 11/11，文档 43 份、205 个本地链接和 1 个锚点通过。专服和客户端沿用本批已有记录。

提交 `23cfdb723ab2fa6b6b2df3d601004442e9c53ef1` 的 [GitHub Actions](https://github.com/limingzxc/MITE-New-Era/actions/runs/48972310443) 通过 JUnit 350/350、工具 11/11、文档 44 份、208 个本地链接及 1 个锚点。两次运行均对应本批行为清单，源码未变，失败、错误和跳过的单测均为 0。远端未运行专服、客户端或失配演练。

远端 `mitenewera-23cfdb7.jar` 的 SHA-256 为 `0076fbe29b598475138a1847c7191379a054029b46555c909954edb3c09bd4f5`。[人工操作记录](../manual/2026-12-12-ingame-checklist.md)只适用于原审核包中的 JAR。
