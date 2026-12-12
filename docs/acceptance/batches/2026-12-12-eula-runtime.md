# 2026-12-12 EULA 后专服验证批次

用户明确接受 Minecraft EULA 后，为两个隔离测试服务器写入接受标记，并运行开发/重混淆专服以及 required Mixin 指定失配演练。标记仅在本机 `run/host-tests-*` 隔离测试目录，不修改工作树源码，也不会替日常游戏实例接受条款。

| 模式 | 命令 | Asia/Shanghai 时间 | 实际结果 |
| --- | --- | --- | --- |
| `server-dev` | `python scripts/verify_delivery.py server-dev --timeout 300` | 2026-12-12 12:24:30～12:25:19 | exit0；A01/A02/A03 宿主断言3/3，失败/错误/跳过0；source_unchanged=true；XML与完整日志在 `build/reports/delivery/runs/20261212T042430.561518Z-server-dev/` |
| `server-obf` | `python scripts/verify_delivery.py server-obf --timeout 600` | 2026-12-12 12:25:47～12:26:13 | exit0；A01/A02/A03宿主断言3/3；source_unchanged=true；`runObfServer` staging验证当前重混淆MITE主JAR和唯一UniMixins副本SHA一致；XML/日志在 `build/reports/delivery/runs/20261212T042547.693421Z-server-obf/` |
| `mixin-failure` | `python scripts/verify_delivery.py mixin-failure --timeout 300` | 2026-12-12 12:26:39～12:26:52 | Gradle exit1为预期；指定 probe、缺失目标及 `InvalidInjectionException` 全命中；不产生成功宿主报告；source_unchanged=true；日志在 `build/reports/delivery/runs/20261212T042639.554460Z-mixin-failure/` |

以上三项实际行为清单均为 `5959d6cc0b8b9c1161f660dee871f15fa769caa0e225fd348ac7c8d3b4a602f3`，JAR、报告、日志哈希和完整UTC时间见各自 `result.json` 以及 `build/reports/delivery/run-manifest.json`。三项只验证隔离宿主启动断言、Mixin加载/指定失配；不涵盖真实玩家登录、网络生命周期、双客户端、游戏世界交互或人工画面审核。

之前的 [并行规则开发记录](2026-12-12-parallel-rules.md) 如实记录当时 EULA 前置未满足、专服尚未运行；其归档报告不会被覆盖或重写。当前host XML已经进入本地构建输出，可用于后续完整审阅归档；远端CI仍未运行，人工审核仍待用户或明确指定审核人。
