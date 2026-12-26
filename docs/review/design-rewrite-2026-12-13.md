# 2026-12-13 重写版共同证据

此记录绑定本次五项重写的自动验证与候审产物。五张功能卡引用本页，人工观察与问题按各卡填写。

## 代码与产物

- 基线提交 `43bbeee2dc16188cd6ff94f25a11274f08c8630a`，工作树未提交。完整补丁及未跟踪文件由新冻结包和 `source.zip` 保存，SHA-256 见包内 `manifest.json`、`SHA256SUMS`。
- 行为文件清单 SHA-256 `1856e55b5896601fc4914dbbd750edb8a13b24069eeabe18568c247ff9903ddf`。该清单包含实现、测试、配置与脚本，不含验收文档。
- 主 JAR `mitenewera-43bbeee-main+43bbeee2dc-dirty.jar`，SHA-256 `091067410ff23652c0fc82bb7a455902e51227d25c4b31bcb67a16887b36ec8e`。
- 开发 JAR `mitenewera-43bbeee-main+43bbeee2dc-dirty-dev.jar`，SHA-256 `4c45c15ac7c493446a704af51922e3b73349f34bf8d0ac7646a67fcc4c78eaf5`。
- 混淆专服与客户端暂存记录均核对上述主 JAR 副本，SHA-256 为 `091067410ff23652c0fc82bb7a455902e51227d25c4b31bcb67a16887b36ec8e`。运行结果只证明列出的启动与宿主断言通过。
- 未提交完整差异中还包含资源导入等已有工作树内容。完整冻结包覆盖整个工作树，功能卡仅声明各自范围。旧的 15 份审核包清单按冻结摘要核对，保持原样。

## 自动验证

| 跑次 | 时间（北京时间） | 实际结果 | 证据目录 |
| --- | --- | --- | --- |
| `unit` | 2026-12-13 13:07:31～13:08:09 | JUnit 441/441；失败、错误、跳过均为 0；构建通过 | `build/reports/delivery/runs/20261213T050731.491003Z-unit/` |
| `server-dev` | 2026-12-13 13:09:10～13:09:32 | 宿主断言 18/18；失败、错误、跳过均为 0 | `build/reports/delivery/runs/20261213T050910.030256Z-server-dev/` |
| `server-obf` | 2026-12-13 13:10:13～13:10:39 | 混淆宿主断言 18/18；失败、错误、跳过均为 0 | `build/reports/delivery/runs/20261213T051013.100626Z-server-obf/` |
| `client-dev` | 2026-12-13 14:18:51～14:19:20 | 启动 smoke 1/1；失败、错误、跳过均为 0 | `build/reports/delivery/runs/20261213T061850.535038Z-client-dev/` |
| `client-obf` | 2026-12-13 14:19:47～14:20:14 | 混淆启动 smoke 1/1；失败、错误、跳过均为 0 | `build/reports/delivery/runs/20261213T061946.848015Z-client-obf/` |
| 工具回归 | 2026-12-13 14:24 | Python 21/21；文档检查 57 份、293 个本地链接、14 个锚点通过；`git diff --check` 通过 | `build/reports/delivery/tooling-tests.log`、`build/reports/docs/links.json` |

以上五次 Gradle 跑次记录同一行为清单且 `source_unchanged=true`。宿主报告包含 `C01-04-gravel-material-items`、`C01-05-gravel-item-metadata`、`C04-02-gravel-drops`、`C07-02-copper-wear` 与 `B06-02-movement-costs`。客户端 smoke 不覆盖世界游玩。逐项覆盖及未关闭的手工步骤见功能卡。

## 审核状态

五项自动测试均通过，冻结包完整性、同版产物和恢复检查完成后状态为 `awaiting_human_review`。人工审核人尚未填写，未获得人工通过结论。不得据此放行父任务、里程碑或其他功能。
