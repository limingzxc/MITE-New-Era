# 2026-12-12 并行续开发批次

本批从本地基线 `dca22ddda846d7d99c5bb54bf23aa212201b3ecb` 的既有改动继续。三位子代理分别实现普通食品摄入、采掘规则和有序配方/制造报价；统筹者将长期营养规则接入 PlayerState，并新增隔离实体压缩 NBT 检查。代码未提交或推送。AI 静态交叉复核未发现三项纯规则子项的明确阻断；Forge坏 IEEP拒载和在线生命周期范围被排除。

## 功能与边界

| 功能 | 当前结论 | 仍开放 |
| --- | --- | --- |
| [B03-02 PlayerState 长期营养接入](../B03-02.md) | 12项PlayerState回归；真实Forge实体压缩NBT、clone/codec宿主断言 | FoodStats完整调度/玩家账号重登；Forge IEEP异常拒载策略；效果实际提交/双端 |
| [B04-01 普通食物摄入](../B04-01.md) | 26项纯规则会话和完成计划测试 | 没有真实ItemFood/FoodStats、持物/容器原子提交或网络行为 |
| [C03-01 采掘](../C03-01.md) | 25项纯规则强度/准入/计划测试 | 没有Forge采掘接入、真实世界/工具版本重验或掉落提交 |
| [D01-01 制造报价](../D01-01.md) | 28项首匹配和制造报价纯规则测试 | 未导入902条真实注册顺序/首匹配见证、动态配方或容器 |

本批四项总计91个功能相关 JUnit 用例，全部纳入320项同版项目回归。测试通过只允许进入 `awaiting_human_review`；每项仍须独立由用户确认，不能据本批总结标为 `accepted`。其他父项/旧批次的状态不因此更改。

## 冻结行为版本与执行

行为清单 SHA-256：`54b096c91ad189902efb29aea48d37d72cb52751c3f26b27b8be42b468241e3f`。五个 Gradle 跑次都使用同一清单，全部 `source_unchanged=true`。环境为 Windows PowerShell、Gradle Wrapper 9.7.1；项目配置daemon JDK25，游戏运行时Java8；无新依赖。运行清单、各次命令、UTC起止、报告/日志/JAR副本SHA保存在 `build/reports/delivery/run-manifest.json` 与各自不可覆盖的跑次目录。下列时间换算为 Asia/Shanghai。

| 命令 | 时间 | 结果 | 报告目录 |
| --- | --- | --- | --- |
| `python scripts/verify_delivery.py unit --timeout 600` | 14:40:56～14:41:23 | 320/320；失败/错误/跳过0；完整 `test build` 通过 | `build/reports/delivery/runs/20261212T064056.836262Z-unit` |
| `python scripts/verify_delivery.py server-dev --timeout 300` | 14:42:14～14:42:40 | Forge隔离专服8/8；source unchanged | `build/reports/delivery/runs/20261212T064214.646735Z-server-dev` |
| `python scripts/verify_delivery.py server-obf --timeout 300` | 14:43:41～14:44:06 | 重混淆专服8/8；当前JAR及UniMixins staging校验；source unchanged | `build/reports/delivery/runs/20261212T064341.102366Z-server-obf` |
| `python scripts/verify_delivery.py client-dev --timeout 300` | 14:45:01～14:45:27 | 开发客户端真实主菜单smoke 1/1；source unchanged | `build/reports/delivery/runs/20261212T064501.612746Z-client-dev` |
| `python scripts/verify_delivery.py client-obf --timeout 300` | 14:46:24～14:46:50 | 重混淆客户端主菜单smoke 1/1；source unchanged | `build/reports/delivery/runs/20261212T064624.535412Z-client-obf` |
| `python -m unittest discover -s scripts -p "test_*.py" -v` | 14:47前后 | 11/11工具回归 | `build/reports/delivery/tooling-tests.log`、`tooling-result.json` |
| `python scripts/check_docs.py --check-anchors --report build/reports/docs/links.json` | 14:47、复跑14:49 | 38 documents、177 local links、0 anchors、0 errors；4 external links未抓取 | `build/reports/docs/links.json` |

Unit第一次执行有2个 `CraftingQuoteRulesTest` 期望与合成配方技能品质边界不一致；修正断言/夹具后第二次只剩1个同因失败；再次修正配方夹具上限后，最终全量320/320通过。每次失败的报告和日志均保留，均未被记为通过。最终功能候审版只引用最终 `unit` 跑次及上列四个对应宿主/启动跑次。

专服环境只运行隔离真实实体/NBT、Clone、已有宿主断言；不接真实玩家会话、账号playerdata重登或客户端网络。客户端到主菜单，不证明任何世界交互。纯规则测试不证明真实采掘/摄入/制造接入，也不证明实际原版收益屏蔽、物品消费/容器返回。远端CI和人工审核均未运行。

## 同版产物与候审归档

| 对象 | 绑定 |
| --- | --- |
| 行为源码清单 | `54b096c91ad189902efb29aea48d37d72cb52751c3f26b27b8be42b468241e3f`；五次最终跑次同值 |
| 主 JAR | `mitenewera-dca22dd-main+dca22ddda8-dirty.jar`；SHA-256 `1356684c15a1781f1d5fe24c65808b2c4987f540198cf2caf60edf6dc1e281c3` |
| 开发 JAR | `mitenewera-dca22dd-main+dca22ddda8-dirty-dev.jar`；SHA-256 `bd833a4d983e4a8bd3aafab3388e8b8ee80ba2ce7531af6c21b4198acefa399b` |
| 重混淆运行 | `server-obf` / `client-obf` 均由当前工作区JAR staging；各跑次记录源/副本哈希，专服 required 断言全通过 |
| 可恢复源码与完整补丁 | 已归档至 `build/review/2026-12-12-parallel-followup-development/`；`review.json` SHA-256 `129d083298c4091c49c468356625aa8eb707d42e58e71da9e43ca69fbb6acd09`，`manifest.json` SHA-256 `eec98a881dd8e92d2b5eddded793bcad6d38d063fa6aa9d77611c12c0432ec90`，`source.zip` SHA-256 `146dfa3f9559d34b200f2414803cc5103dc904305ac9ad2d798e3e31c03376a2`，`SHA256SUMS` SHA-256 `6bff0cfc56b26526cf19f9a544dc321cc6d40b3ff9c78cb478e35e63dd99dbf3`。D01-01归档卡快照 `untracked/docs/acceptance/D01-01.md` SHA-256 `f3792bb2654e70aca7d30a35caa0cefe32fc521d791964399c6392003d77e246`；归档已包含源码、测试、完整差异及运行证据。 |
| 人工审核 | 尚未审核；需用户逐项确认B03-02、B04-01、C03-01、D01-01后，方可分别标 `accepted` |

归档脚本若报告缺失项或状态非 `complete_reports`，照实保持审核包不完整，不得以归档成功或AI复核替代人工审核。

归档完成后，D01-01卡及本批记录仅追加了上表所列的归档定位和快照哈希说明；对应归档卡及批次文件快照哈希分别为 `f3792bb2654e70aca7d30a35caa0cefe32fc521d791964399c6392003d77e246` 与 `f5e4edbf995d08ff11e340b08c1421df96412ddbd29cb264778a7da210f31fae`。这两处后补说明未改动行为代码、测试、实际跑次或版本绑定；归档快照保留其生成时原文。
