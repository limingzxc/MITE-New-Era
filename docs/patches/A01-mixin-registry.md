# Mixin 补丁登记

此登记将设计规划中的“目标方法、注入点、侧/阶段、失配行为与测试边界”落实到当前技术样本。规则引用仅表示移植技术任务，不表示玩法行为已实现。

| 补丁 ID | 目标方法/描述符 | 注入点 | 阶段/侧 | 配置匹配与失配 | Forge 钩子影响 | 适用验证 |
| --- | --- | --- | --- | --- | --- | --- |
| A01-SRV-001 | `net.minecraft.server.MinecraftServer.run()V` | HEAD，记录 `server-run-head`，Mixin `require=1` | Early / 专服与集成服服务端 | 配置 required=true 且注入点 require=1；目标/注入点失配应由启动错误报告 | 无 Forge 事件拦截或行为改写 | A01-01 JVM 配置/诊断断言；开发/重混淆专服启动各3/3通过，含server probe；待人工审核 |
| A01-CLI-001 | `net.minecraft.client.Minecraft.startGame()V` | HEAD，记录 `client-startGame-head`，Mixin `require=1` | Early / 仅客户端 | 配置 required=true 且注入点 require=1；目标/注入点失配应由启动错误报告 | 无 Forge 事件拦截或行为改写 | A01-01 JVM 配置/诊断断言；开发/重混淆客户端真实显示/主菜单smoke各1/1通过；待人工审核 |
| A02-NET-001 | `net.minecraft.network.PacketBuffer.writeItemStackToBuffer(ItemStack)V` | 将 `ItemStack.getItemDamage()I` 调用重定向至 aux 编码桥，Mixin `require=1` | Early / common（客户端及服务端） | 配置 required=true 且重定向 require=1；失配应由启动错误报告。桥仅读取 `ITransportAuxItem` 标记者并检查 signed-short 范围；普通物品仍取原 `getItemDamage()` | 不替换读路径，不改包长度/格式；未改变 Forge 事件 | A02-01 标记/普通栈边界单测；双端 S2F/S30→C0E→S32 仍待运行宿主验证 |
| A01-FAIL-001 | `net.minecraft.server.MinecraftServer.mitenewera$missingRequiredTarget`（故意不存在） | HEAD，`remap=false`、`require=1` | Early / 仅显式演练的专服 | 唯一 early loader 在 `mitenewera.verifyMixinFailure=true` 且物理 SERVER 时追加；默认/客户端不选择。期望启动因缺失目标明确失败 | 不进入正常游戏；不改变正常列表 | 列表选择回归；本批隔离专服以指定probe/缺失目标/InvalidInjectionException明确失败，预期失败验证通过；待人工审核 |

## 已知限制

- 两个 A01 注入是可移除的启动观测点，不改变玩法状态；`required=true` 用于尽早报告核心注入失配，不等于已证明开发/重混淆运行均可启动。
- A02 patch 只动写端 aux 值。读端保持 vanilla 的 short aux 解码和后续 NBT 解码；已有注册物品、包codec及隔离容器宿主检查；实际双端handler/交易、拾取和重连仍无证据，不能宣称协议闭环通过。
- late loader 与配置已经注册，当前没有 late mixin。没有第三方适配版本或具体契约，不加载任何 late patch。
- Mixin `target` 显式配置为 `@env(DEFAULT)`。本批开发/重混淆客户端与专服及required指定失配已有同版宿主记录，见 [交付索引](../acceptance/README.md)；人工核对仍待执行。
- `mixins` 及其子包保留给真正的 Mixin 类；运行时诊断在 `diagnostics`，宿主断言在 `testing`，枚举和 early/late loader 在 `core`，避免普通类加载触发 Mixin 保留包限制。历史重复 `mixins.EarlyMixinsLoader` 已移除，仅使用 `gradle.properties` 指向的 `core.EarlyMixinsLoader`。
- 故障演练只用于单独的隔离启动；不能在正常客户端或正式专服设置该属性。`@Dynamic` 仅说明编译期故意缺失的目标，不放宽运行期 `require=1`。

本批审核对象、完整补丁/源码/JAR及日志哈希统一绑定 [交付索引](../acceptance/README.md) 中的 `2026-12-12-runtime-staging-review`。早期失败跑次保留为历史，不计本版通过。
