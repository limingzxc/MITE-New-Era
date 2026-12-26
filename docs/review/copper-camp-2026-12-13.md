# 铜矿营地单人试玩 · 2026-12-13

[本版验收卡](../acceptance/README.md)中的铜矿营地八项为 `awaiting_human_review`。 [启动和试玩](../../README.md#试玩铜矿营地)使用当前工作树，细节见 [C06-01](../acceptance/C06-01.md) 与各卡。历史包保留独立结论。

## 版本和复现

- Windows，Gradle 9.7.1、JDK 25，游戏 Java 8u514、Minecraft 1.7.10、Forge 10.13.4.1614、UniMixins 0.3.1。无额外玩法模组。专服使用已有 EULA 确认，自动化未代签。
- 基线 `43bbeee2dc16188cd6ff94f25a11274f08c8630a` 加未提交改动。审核包根目录为 `build/review/2026-12-13-copper-camp-r1/`。在独立干净基线应用包内 `evidence/build/reports/delivery/copper-camp-r1/full.patch`，含新增文件。完整补丁的 SHA-256 见同目录 `full.patch.sha256` 和包根 `SHA256SUMS`。原始文件另存为 `source.zip`。
- 行为文件清单 SHA-256 为 `8b09317216bf0a58c17e6c14ce90c33f33525f2ac95d50d785f49a7b3e7b5e59`，涵盖源码、测试、资源、构建脚本、启动入口及验证工具，不含说明文档。
- 试玩产物为包内 `evidence/build/libs/mitenewera-43bbeee-main+43bbeee2dc-dirty.jar`，SHA-256 为 `a6130bc65df62cb239dcac658a9addf2f271e98c003c40c41e8a3165b06c44e0`。三个混淆运行目录的实物和当次 staging 记录均与此哈希一致。仅用配套入口启动营地。

## 同版证据

按表串行运行 `python scripts/verify_delivery.py <模式> --timeout 600`。报告位于包内 `evidence/build/reports/delivery/runs/` 下，各目录含日期前缀 `20261213T`。只认下表运行。汇总在相邻的 `copper-camp-r1/verified.json`。各正常套件失败、错误、跳过均为 0。

| 模式 | 目录去掉日期前缀 | 结果 |
| --- | --- | --- |
| unit | `080617.524565Z-unit` | JUnit 471/471，构建、Spotless 和 Checkstyle 通过 |
| mixin-failure | `080645.969851Z-mixin-failure` | 指定注入点失配如期阻止启动，未生成正常报告 |
| server-dev | `080659.968799Z-server-dev` | 22/22 |
| server-obf | `080723.849752Z-server-obf` | 22/22 |
| client-dev | `080753.093248Z-client-dev` | 1/1，含 HUD 绘制检查 |
| client-obf | `080819.928728Z-client-obf` | 1/1，含 HUD 绘制检查 |
| camp-obf | `080847.547900Z-camp-obf` | 1/1，混淆客户端新档重进后继续采矿 |

Python 3.14.7 执行 `python -m unittest discover -s scripts -p "test_*.py" -v`，21/21，失败、错误、跳过均为 0。日志为 `evidence/build/reports/delivery/camp-tooling-tests.log`。CI 远端未执行。

## 人工审核

AI 辅助复核了营地目录中入场、铜镐制作、死亡三张截图，日志及重进后的存档附件 `after-reload.zip`。工作台中可见配方、进度和双食物，右上角原版教学提示在制作截图中显示白块，需人工核实。初次验证在取锭前遇到意外窗口，后续测试在关窗后隔离桌面输入，具体触发原因未确认。专服关窗返料断言曾受区域内已有掉落影响，修复后复跑通过。

请逐卡记录审核人、日期、所审版本及产物哈希、观察和明确结论。目前人工待审，联机双客户端、手动操作与各卡未决项仍开放，未放行任何阶段。

## 试玩反馈复审

2026-12-13 复审版覆盖 [D06-01 工作台](../acceptance/D06-01.md)、[G05-01 贴图](../acceptance/G05-01.md)、[E05-01 HUD](../acceptance/E05-01.md)、[C03-02 采掘](../acceptance/C03-02.md)、[D03-01 圆石炉](../acceptance/D03-01.md) 和 [C06-01 营地](../acceptance/C06-01.md)。下表为这六张卡本次新增用例的实际结果。此前版本保留原记录。

- 沿用上方基线、依赖、系统和运行命令。复审包为 `build/review/2026-12-13-copper-camp-r2/`，其中 `source.zip` 为完整工作树，`evidence/build/reports/delivery/copper-camp-r2/` 内的 `full.patch` 含新增文件，完整补丁 SHA-256 见同目录 `full.patch.sha256` 与包根 `SHA256SUMS`。
- 七次验证的行为文件 SHA-256 均为 `fdc8a9778d8265cefec8fb5ed618af1543684a493d9567bb57a3c00658d44ab3`。主 JAR 路径沿用首版包内相对位置，本版 SHA-256 为 `5d5720e954ccdeb6af3cbb7bba019c209de3c2560935839956d85670a06dabc3`。同目录 `verified.json` 记录三个混淆实例的实物核对、运行记录和截图哈希。
- 包内 `evidence/build/reports/delivery/runs/` 各目录名加前缀 `20261213T`。仅下表跑次属于本版。正常测试失败、错误、跳过均为 0。Python 工具回归 21/21，日志在 `evidence/build/reports/delivery/feedback-tooling-tests.log`。远端 CI 未执行。

| 模式 | 目录后缀 | 实际结果 |
| --- | --- | --- |
| unit | `090333.819497Z-unit` | 474/474，含工时与箭头像素、鸡腿布局、挖掘速度、冶炼规则。打包、Spotless 和 Checkstyle 通过 |
| camp-obf | `090419.920343Z-camp-obf` | 1/1，真实窗口投料、取锭、持物开工、七单制作、重生与重进后采矿通过 |
| mixin-failure | `090647.477472Z-mixin-failure` | 指定目标失配如期阻止启动 |
| server-dev | `090703.412819Z-server-dev` | 22/22，含采掘、工作台和圆石炉检查 |
| server-obf | `090728.783716Z-server-obf` | 22/22，同上 |
| client-dev | `090801.500500Z-client-dev` | 1/1，含三台六面图集、鸡腿和真实心槽绘制 |
| client-obf | `090830.345982Z-client-obf` | 1/1，同上 |

AI 辅助复核了 `copper-camp-r2/` 内入场、炉子和工作台截图。初始显示三心、半个鸡腿与两个空位，圆石炉可见火焰和进度，铜台可见合成箭头。工作台画面右上角的原版教学提示仍有白块。死亡截图和重进后存档 `after-reload.zip` 一并留存。请在各卡记录人工结论。所有复审项为 `awaiting_human_review`，双客户端交互和真人操作待核，未放行阶段。

## 生产入口与取锭

2026-12-13，[D04-01](../acceptance/D04-01.md)、[D05-01](../acceptance/D05-01.md) 与 [D06-01 教学提示修复](../acceptance/D06-01.md#教学提示复审) 使用本版。依赖项暂定，其他卡的验收版本未自动更新。

- 基线、Windows、Gradle、游戏与加载依赖沿用上方版本和复现说明。审核包为 `build/review/2026-12-13-camp-production-r1/`。完整源码为包根 `source.zip`。附件目录为包内 `evidence/build/reports/delivery/camp-production-r1/`，含新增文件的完整补丁为 `full.patch`，SHA-256 见同目录 `full.patch.sha256` 及包根 `SHA256SUMS`。
- 行为文件 SHA-256 为 `b78dc8d8bf5f768c3efc064b6f565dd9a1172f1e325fe3c0b35279ac58ea76ff`。包内主 JAR 为 `evidence/build/libs/mitenewera-43bbeee-main+43bbeee2dc-dirty.jar`，SHA-256 为 `3bf967ebcfae263e6305e457287dc6f9fa760f96fb84dce536aba93bbe0d40ab`。三个混淆实例的部署记录和实物、七次报告与源码清单核对见 `verified.json`。
- 串行复跑 `python scripts/verify_delivery.py <模式> --timeout 600`。报告在附件目录同级 `runs/`，目录加前缀 `20261213T`。仅下表为最终版，所有正常套件失败、错误和跳过为 0。Python 工具回归沿用上方命令，21/21 通过，见 `tooling.log`。未执行远端 CI。

| 模式 | 目录后缀 | 结果 |
| --- | --- | --- |
| unit | `104030.001882Z-unit` | 483/483，含 3 项新增奖励测试，构建、Spotless、Checkstyle 通过 |
| camp-obf | `104125.790688Z-camp-obf` | 1/1，拒绝瞬时制板、计时制作、取锭、提示渲染、战斗、重生、漏斗和旧镐重进 |
| mixin-failure | `104341.477052Z-mixin-failure` | 指定目标失配阻止启动，无正常报告 |
| server-dev | `104403.008600Z-server-dev` | 24/24，含两项新增宿主检查 |
| server-obf | `104436.804701Z-server-obf` | 24/24，同上 |
| client-dev | `104515.360404Z-client-dev` | 1/1，含普通模式制板对照 |
| client-obf | `104544.541524Z-client-obf` | 1/1，同上 |

AI 辅助复核了 `Smoke-c16a1987-dc3b-48cf-9a8c-8606346b3884-bench.png`，右上角中文教学提示可读。相同区域的全白像素列从 162 降至 3，见 `tutorial.json`。另存入场、炉子、死亡截图及 `after-reload.zip`。实服共用炉子的两名玩家由 Forge 模拟，营地为单人混淆客户端，尚无两名独立客户端联机证据。各项均为 `awaiting_human_review`，请在相应卡片补录审核人、日期、版本、原文和逐项结论，未放行阶段。
