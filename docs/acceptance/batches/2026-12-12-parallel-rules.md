# 2026-12-12 并行规则开发批次

本批从远端 `main` 快进到 `dca22ddda846d7d99c5bb54bf23aa212201b3ecb` 后开发。三名子代理分别实现恢复、状态效果、物品损伤，统筹者集成、格式化、运行测试并准备归档；随后进行交叉只读复核。所有人工结论均为待审核。

## 范围与结果

| 功能 | 当前证据与状态 | 后续边界 |
| --- | --- | --- |
| [B02-02 恢复与饥饿请求](../B02-02.md) | 19/19，`awaiting_human_review` | 兑换后的纯规则；未接管 FoodStats |
| [B05-01 状态效果](../B05-01.md) | 18/18，`awaiting_human_review` | 周期、合并、毒抗、吸收回调差额；实际伤害/效果存储未接入 |
| [C07-01 物品损伤](../C07-01.md) | 21/21，`awaiting_human_review` | 内部单位计算与破裂计划；真实材质/对象身份/残余物/栈提交另验 |
| [A04-02 版本绑定验证入口](../A04-02.md) | 7项新工具回归通过，`in_progress` | CI、专服/失配演练、真实超时清理仍有待验范围 |

同版全项目16个JUnit套件，146/146通过，失败/错误/跳过均0；比拉取后的88项基线新增58项。另有11项Python回归（既有4项、新增7项）通过。`test build` 包含格式检查、Checkstyle、编译、重混淆构建。代理复核没有发现规则范围内需修复的问题；验证脚本的失败XML丢失和清理等待无期限两处问题已修复并加入回归。

三项规则均为暂定隔离开发，不放行父任务或M0/M1。未建设第二套玩家状态或库存权威；没有把计算请求当作游戏中的实际治疗、伤害或物品提交。

## 同版执行

行为清单 SHA-256：`5959d6cc0b8b9c1161f660dee871f15fa769caa0e225fd348ac7c8d3b4a602f3`。清单包括代码、测试、Gradle、脚本与工作流，排除验收叙述和生成产物；文档/完整补丁另由归档绑定。以下跑次均 `source_unchanged=true`，历史的不同清单跑次不能替代它们。

| 模式 / 命令 | 时间（Asia/Shanghai） | 结果与报告 |
| --- | --- | --- |
| `python scripts/verify_delivery.py unit --timeout 600` | 10:59:29～10:59:44 | exit0；146/146；`build/reports/delivery/runs/20261212T025929.440399Z-unit/` |
| `python scripts/verify_delivery.py client-dev --timeout 300` | 11:01:49～11:02:12 | exit0；真实显示/主菜单及client probe 1/1；`20261212T030149.774255Z-client-dev/` |
| `python scripts/verify_delivery.py client-obf --timeout 300` | 11:03:33～11:04:06 | exit0；重混淆主JAR+UniMixins实际加载，主菜单1/1；`20261212T030333.415598Z-client-obf/` |
| `python scripts/verify_delivery.py server-dev --timeout 300` | 11:05:21 | exit1；EULA前置条件未满足，未启动专服，无XML；`20261212T030521.498512Z-server-dev/` |
| `python -m unittest discover -s scripts -p "test_*.py" -v` | 见 `tooling-result.json` 的UTC起止时间 | 11/11；`build/reports/delivery/tooling-tests.log` 与 `tooling-result.json` |

完整命令、UTC起止时间、退出码、XML/日志/JAR副本及SHA见 `build/reports/delivery/run-manifest.json` 和各跑次 `result.json`。XML副本也保留在每次独立目录，重跑不覆盖历史结果。源码变更、缺报告、零用例、跳过及不相符的故意失败均判失败。

环境为 Windows、Gradle Wrapper 9.7.1；daemon按项目配置使用JDK25，本机工具链包含Temurin 8u514、17.0.21.1、21.0.13.1、25.0.4.1，Python 3.14.7。当前跑次未单独输出JUnit launcher的`--info`，不借用历史批次的JVM路径作为本次证据。主代码由既有工具链生成Java8兼容字节码。

客户端smoke仅到主菜单，不代表世界交互、双客户端同步、真实存读档或人工画面审核。专服、真实网络生命周期、required故意失配及真实进程超时清理本批未通过实机验证；mock cleanup回归不能替代这些路径。GitHub工作流代码已更新，本批未提交/推送，远端CI未运行；runtime步骤目前为显式手动触发项，普通push/PR不运行这些步骤。

## 构建与可恢复审阅对象

| 项目 | 绑定 |
| --- | --- |
| 归档目录 | `build/review/2026-12-12-parallel-rules/` |
| 基线与完整差异 | `review.json` 中的base_commit；完整 `changes.patch`、`untracked/`、`source.zip` 与 `source-files.json`，包括本批代码、测试、工具及文档 |
| 完整补丁/源码SHA-256 | 从包内 `manifest.json` 的 `files["changes.patch"].sha256` / `files["source.zip"].sha256` 读取；manifest哈希由 `SHA256SUMS` 绑定，避免源码自包含哈希循环 |
| 重混淆主JAR | `mitenewera-dca22dd-main+dca22ddda8-dirty.jar`；SHA-256 `820600d2353da838d52ee34f8355c90f4280c6d7529d999cfcf1cb0de24dbcf1` |
| 开发JAR | `mitenewera-dca22dd-main+dca22ddda8-dirty-dev.jar`；SHA-256 `0fea7c664f4983aaa0cf0c237a7982bc499b58f3ee72cf7552067a4c8f3f592c` |
| 实际混淆加载证据 | `obf-staging-runObfClient.json` 的MITE源/目标SHA均为上述主JAR SHA；唯一UniMixins 0.3.1；日志与smoke XML同包 |
| 存在的旧构建 | 跑次JAR快照及归档可能包含干净基线的 `mitenewera-dca22dd.jar` 等历史产物；它们不是本批候审主JAR。`jar_snapshot_scope` 已限定含义，不以目录中存在JAR证明它被加载 |
| 源码与版本交叉核验 | `build/reports/delivery/parallel-rules-binding.json` 对照清单、跑次XML/JAR、混淆staging；外部 `build/review-verification/2026-12-12-parallel-rules.json` 校验归档并独立恢复源码、验证补丁与ZIP一致 |
| 人工审核 | `human_review=not_reviewed`、`acceptance=not_accepted`；没有用户或指定审核人的通过结论 |

归档工具会因缺少本批专服报告返回2并记录 `missing_or_failed_reports`，这是全运行矩阵的缺口，不能写成全套宿主验证通过。三项纯规则所需146项回归、源码/补丁/夹具产物均已归档，可单独待人工审核；A04-02和父任务仍保持未完成。归档只复制证据，不替代独立版本核验或人工结论。

## 专服补验

2026-12-12，用户明确接受 Minecraft EULA 后，在两个隔离测试目录 `run/host-tests-*` 中追加验证。下表使用北京时间，运行命令为 `python scripts/verify_delivery.py <模式> --timeout <秒>`，结果目录相对 `build/reports/delivery/runs/`。

| 模式 | 秒 | 时间 | 结果及目录 |
| --- | --- | --- | --- |
| server-dev | 300 | 12:24:30～12:25:19 | A01/A02/A03 各通过，退出 0，`20261212T042430.561518Z-server-dev/` |
| server-obf | 600 | 12:25:47～12:26:13 | 同三项通过，退出 0，主 JAR 和唯一 UniMixins 副本哈希一致，`20261212T042547.693421Z-server-obf/` |
| mixin-failure | 300 | 12:26:39～12:26:52 | 指定探针、缺失目标及 `InvalidInjectionException` 命中，预期退出 1，无成功宿主报告，`20261212T042639.554460Z-mixin-failure/` |

三次行为清单 SHA-256 均为 `5959d6cc0b8b9c1161f660dee871f15fa769caa0e225fd348ac7c8d3b4a602f3`，`source_unchanged=true`。两种专服均 3/3，零失败、错误或跳过。各目录的 `result.json` 和 `build/reports/delivery/run-manifest.json` 保存时间、JAR、报告和日志哈希。补验保留原批次缺少专服报告的记录，不覆盖真实在线、双客户端、世界交互、远端 CI 或人工审核。
