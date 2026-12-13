# Mixin 补丁登记

此登记将设计规划中的“目标方法、注入点、侧/阶段、失配行为与测试边界”落实到当前技术样本。规则引用仅表示移植技术任务，不表示玩法行为已实现。

| 补丁 ID | 目标方法/描述符 | 注入点 | 阶段/侧 | 配置匹配与失配 | Forge 钩子影响 | 适用验证 |
| --- | --- | --- | --- | --- | --- | --- |
| A01-SRV-001 | `net.minecraft.server.MinecraftServer.run()V` | HEAD，记录 `server-run-head`，Mixin `require=1` | Early / 专服与集成服服务端 | 配置 required=true 且注入点 require=1；目标/注入点失配应由启动错误报告 | 无 Forge 事件拦截或行为改写 | A01-01 JVM 配置/诊断断言；开发/重混淆专服启动各3/3通过，含server probe；待人工审核 |
| A01-CLI-001 | `net.minecraft.client.Minecraft.startGame()V` | HEAD，记录 `client-startGame-head`，Mixin `require=1` | Early / 仅客户端 | 配置 required=true 且注入点 require=1；目标/注入点失配应由启动错误报告 | 无 Forge 事件拦截或行为改写 | A01-01 JVM 配置/诊断断言；开发/重混淆客户端真实显示/主菜单smoke各1/1通过；待人工审核 |
| A02-NET-001 | `net.minecraft.network.PacketBuffer.writeItemStackToBuffer(ItemStack)V` | 将 `ItemStack.getItemDamage()I` 调用重定向至 aux 编码桥，Mixin `require=1` | Early / common（客户端及服务端） | 配置 required=true 且重定向 require=1；失配应由启动错误报告。桥仅读取 `ITransportAuxItem` 标记者并检查 signed-short 范围；普通物品仍取原 `getItemDamage()` | 不替换读路径，不改包长度/格式；未改变 Forge 事件 | A02-01 标记/普通栈边界单测；双端 S2F/S30→C0E→S32 仍待运行宿主验证 |
| A01-FAIL-001 | `net.minecraft.server.MinecraftServer.mitenewera$missingRequiredTarget`（故意不存在） | HEAD，`remap=false`、`require=1` | Early / 仅显式演练的专服 | 唯一 early loader 在 `mitenewera.verifyMixinFailure=true` 且物理 SERVER 时追加；默认/客户端不选择。期望启动因缺失目标明确失败 | 不进入正常游戏；不改变正常列表 | 列表选择回归；本批隔离专服以指定probe/缺失目标/InvalidInjectionException明确失败，预期失败验证通过；待人工审核 |
| C01-REPAIR-001 | `ContainerRepair.updateRepairOutput()V` | HEAD，带取消，`require=1`；任一输入为 `IRejectVanillaRepair` 时清空输出/费用 | Early / common | required配置；按显式物品类型保护，不按NBT猜测身份 | 保护物品提前拒绝尚未实现的铁砧修理/附魔/命名；普通物品原路径保留 | C01-02 单元与真实容器夹具；当前结果见验收卡 |
| B01-XP-001 | `EntityPlayer.addExperience(int)V` | HEAD，带取消，`require=1`；显式启用且服务端时调用权威经验入口 | Early / common | 默认关闭，`mitenewera.enableProgressionBridge=true` 仅实验；失配启动失败 | 替换该经验入口；等级写入口、死亡和HUD仍另验 | B01-02 同版专服夹具；范围见验收卡 |
| B01-CAP-001 | `EntityLivingBase.getMaxHealth()F` | HEAD，带返回取消，`require=1`；显式启用且玩家时返回等级容量 | Early / common | 非玩家及默认关闭仍走原路径 | 实验玩家容量来自rawXp，不改怪物属性 | B01-02 真实玩家容量边界与升级/降级夹具 |
| B01-XP-002 | `EntityPlayer.addExperienceLevel(int)V` | HEAD，带取消，`require=1`；实验启用时独立等级写入取消并WARN | Early / common | 默认关闭；拒绝正负等级写入 | 仅保护权威字段；费用产物路径尚未改道，不可作为可玩进度链 | B01-02 真实正负level写入不改权威 |
| B01-XP-003 | `EntityPlayer.readEntityFromNBT(NBTTagCompound)V` | RETURN，`require=1`；扩展属性已加载后重建原版经验投影 | Early / common | 默认关闭；启用时rawXp唯一来源 | 不从原版经验字段回算 | B01-02 真实Entity NBT读回打乱的原版字段 |
| A03-CLONE-001 | `EntityPlayer.clonePlayer(EntityPlayer,boolean)V` | HEAD预复制本模组状态；仅重定向扩展属性map赋值以建立副本，`require=1` | Early / common | 默认即保护本模组状态独立；不改其他mod属性对象身份 | 保留原版Clone事件和其他属性init；原版生命复制前准备等级容量 | A03-02 真实clonePlayer与第三方属性哨兵；当前结果见验收卡 |

## 已知限制

C01-05 追加：common/Early 的 `item.MixinItem_GravelMetadata` 对实际声明于 `Item.getMetadata(int)` 的方法HEAD注入，仅原版砂砾物品返回2→2、其他→0；`block.MixinBlock_GravelItemMetadata` 对 `Block.damageDropped(int)` / `createStackedBlock(int)` 的HEAD仅对原版砂砾映射世界0/1/2到物品0/0/2。三个注入均`require=1`、可取消。Forge新增 `Block.getDrops(World,int,int,int,int,int)` 的RETURN使用`remap=false`、`require=1`，只将原版砂砾的原燧石候选damage恢复0，保留宿主抽样、数量、事件和其他物品。完整flint16及hasSubtypes在正式preInit配置；本轮没有接管随机掉落树。版本与验证见 [C01-05](../acceptance/C01-05.md)。

C02-01 追加：`inventory.MixinContainer_FurnaceOutputPickup` 在 common/Early 对 `Container.slotClick(int,int,int,EntityPlayer)` HEAD 注入，`require=1`、可取消，并 shadow 原生拖拽状态。仅 exact `ContainerFurnace` 的 exact `SlotFurnace` 输出2、无拖拽会话、普通左右键、已持匹配普通非耐久可堆叠物品时接管；左整/右半按鼠标容量截断。实际取出仍调用原生 `decrStackSize` 和 `onPickupFromSlot`。制造/铁砧、子类输出和其他模式交回宿主；两端一致行为、实际夹具结果及边界见 [C02-01](../acceptance/C02-01.md)。

A03-03 追加：`player.MixinEntity_PlayerStatePersistenceGuard` 在 common/Early 对 `Entity.readFromNBT(NBTTagCompound)V` 的 HEAD 预检本模组玩家状态、RETURN 检查失败隔离；在 `Entity.writeToNBT(NBTTagCompound)V` 的 HEAD 拒绝隔离实体输出，三个注入均 `require=1`。该边界位于 Forge 逐 IEEP 捕获异常之外，只验证本模组玩家状态，不接管其他实体或其他模组数据。真实开发/重混淆宿主及保存夹具结果以 [A03-03 验收卡](../acceptance/A03-03.md) 为准。

- 两个 A01 注入是可移除的启动观测点，不改变玩法状态；`required=true` 用于尽早报告核心注入失配，不等于已证明开发/重混淆运行均可启动。
- A02 patch 只动写端 aux 值。读端保持 vanilla 的 short aux 解码和后续 NBT 解码；已有注册物品、包codec及隔离容器宿主检查；实际双端handler/交易、拾取和重连仍无证据，不能宣称协议闭环通过。
- late loader 与配置已经注册，当前没有 late mixin。没有第三方适配版本或具体契约，不加载任何 late patch。
- Mixin `target` 显式配置为 `@env(DEFAULT)`。本批开发/重混淆客户端与专服及required指定失配已有同版宿主记录，见 [交付索引](../acceptance/README.md)；人工核对仍待执行。
- `mixins` 及其子包保留给真正的 Mixin 类；运行时诊断在 `diagnostics`，宿主断言在 `testing`，枚举和 early/late loader 在 `core`，避免普通类加载触发 Mixin 保留包限制。历史重复 `mixins.EarlyMixinsLoader` 已移除，仅使用 `gradle.properties` 指向的 `core.EarlyMixinsLoader`。
- 故障演练只用于单独的隔离启动；不能在正常客户端或正式专服设置该属性。`@Dynamic` 仅说明编译期故意缺失的目标，不放宽运行期 `require=1`。

本批审核对象、完整补丁/源码/JAR及日志哈希统一绑定 [交付索引](../acceptance/README.md) 中的 `2026-12-12-runtime-staging-review`。早期失败跑次保留为历史，不计本版通过。
