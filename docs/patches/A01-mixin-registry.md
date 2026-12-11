# Mixin 补丁登记

此登记将设计规划中的“目标方法、注入点、侧/阶段、失配行为与测试边界”落实到当前技术样本。规则引用仅表示移植技术任务，不表示玩法行为已实现。

| 补丁 ID | 目标方法/描述符 | 注入点 | 阶段/侧 | 配置匹配与失配 | Forge 钩子影响 | 适用验证 |
| --- | --- | --- | --- | --- | --- | --- |
| A01-SRV-001 | `net.minecraft.server.MinecraftServer.run()V` | HEAD，记录 `server-run-head`，Mixin `require=1` | Early / 专服与集成服服务端 | 配置 required=true 且注入点 require=1；目标/注入点失配应由启动错误报告 | 无 Forge 事件拦截或行为改写 | A01-01 JVM 配置/诊断断言；`runServer` 专服启动待验证 |
| A01-CLI-001 | `net.minecraft.client.Minecraft.startGame()V` | HEAD，记录 `client-startGame-head`，Mixin `require=1` | Early / 仅客户端 | 配置 required=true 且注入点 require=1；目标/注入点失配应由启动错误报告 | 无 Forge 事件拦截或行为改写 | A01-01 JVM 配置/诊断断言；`runClient` 开发客户端启动待验证 |
| A02-NET-001 | `net.minecraft.network.PacketBuffer.writeItemStackToBuffer(ItemStack)V` | 将 `ItemStack.getItemDamage()I` 调用重定向至 aux 编码桥，Mixin `require=1` | Early / common（客户端及服务端） | 配置 required=true 且重定向 require=1；失配应由启动错误报告。桥仅读取 `ITransportAuxItem` 标记者并检查 signed-short 范围；普通物品仍取原 `getItemDamage()` | 不替换读路径，不改包长度/格式；未改变 Forge 事件 | A02-01 标记/普通栈边界单测；双端 S2F/S30→C0E→S32 仍待运行宿主验证 |

## 已知限制

- 两个 A01 注入是可移除的启动观测点，不改变玩法状态；`required=true` 用于尽早报告核心注入失配，不等于已证明开发/重混淆运行均可启动。
- A02 patch 只动写端 aux 值。读端保持 vanilla 的 short aux 解码和后续 NBT 解码；目前没有实际注册物品、容器操作或双端运行结果，不能宣称协议闭环通过。
- late loader 与配置已经注册，当前没有 late mixin。没有第三方适配版本或具体契约，不加载任何 late patch。
- Mixin `target` 显式配置为 `@env(DEFAULT)`。重混淆 JAR、客户端、专用服务器及必要冲突诊断仍需宿主运行记录。
