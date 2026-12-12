# 2026-12-12 持久化、制造会话与修理报价

本批冻结行为源码清单 SHA-256 为 `6d8d81c90173ea54bd53a6c16fac06f6896dcba21be2fe41b7ada7dcb456269d`，基线提交为 `fba77482f48b65f89a0fa4cadac1e10cc602f0c4`。可恢复审核包位于 `build/review/2026-12-12-persistence-crafting-repair/`；`source.zip`、`changes.patch` 与所有包内文件的 SHA-256 见 `manifest.json` 和 `SHA256SUMS`。

| 子项 | 状态 | 同版验证 | 尚未关闭 |
| --- | --- | --- | --- |
| [A03-03 损坏玩家状态的宿主拒载与保存保护](../A03-03.md) | `awaiting_human_review` | 11 项关联JUnit；开发/重混淆专服各11/11；客户端各1/1启动smoke | 人工审核；真实账号登录、完整世界重进与双客户端状态一致性 |
| [D02-01 计时制造会话规则](../D02-01.md) | `awaiting_human_review` | 19/19关联JUnit；仅独立规则，无真实宿主接线 | 人工审核；真实Container、库存提交、网络和存档另验 |
| [E04-02 工作格同物品合并修理报价](../E04-02.md) | `awaiting_human_review` | 18/18关联JUnit；仅独立报价规则 | 人工审核；真实工作格、库存和任意NBT另验 |

本版已运行 `spotlessApply`、`python scripts/verify_delivery.py unit --timeout 600`、`server-dev --timeout 300`、`server-obf --timeout 300`、`client-dev --timeout 240`、`client-obf --timeout 240`。全量JUnit为413/413，失败、错误、跳过均0；两种专服各11/11，两种客户端smoke各1/1，所有跑次 `source_unchanged=true`。Python验证工具11/11通过；文档检查为48份、223个本地链接、1个锚点、0错误。完整命令、报告、日志和JAR副本在归档 `evidence/build/reports/delivery/`，同版新跑次位于 `evidence/build/reports/delivery/runs/`。

主JAR `mitenewera-fba7748-main+fba77482f4-dirty.jar` SHA-256 为 `8f52482815a8bfa44439eeefb0ada1638adf3bd9481c0f6ec68484d7f9613edd`；开发JAR SHA-256 为 `2805fe3c8502f97c3f16abb1ddf5713c7e67a9e6f92e1f2092771cfe4fc865ac`。开发/重混淆客户端和专服均以同一主JAR内容运行，staging源与副本哈希一致。人工审核尚未执行；AI复核不计人工通过，父任务及阶段不放行。
