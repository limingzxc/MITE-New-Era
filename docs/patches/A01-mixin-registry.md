# Mixin 补丁登记

以 [Mixins 枚举](../../src/main/java/com/github/limingzxc/mitenewera/core/Mixins.java) 和 [Early 加载器](../../src/main/java/com/github/limingzxc/mitenewera/core/EarlyMixinsLoader.java) 为准。当前均为 Early，未标侧的补丁在两端加载，Late 暂无补丁。[配置](../../src/main/resources/mixins.mitenewera.early.json) 使用 `@env(DEFAULT)`、`required=true`。除表内另注外，注入和重定向均要求 `require=1`，目标失配会中止加载。

## 启动与状态

| 补丁 ID | 目标和注入点 | 适用条件及影响 | 验收 |
| --- | --- | --- | --- |
| A01-SRV-001 | `MinecraftServer.run()` HEAD | 服务端组，仅记录 `server-run-head` | [A01-01](../acceptance/A01-01.md) |
| A01-CLI-001 | `Minecraft.startGame()` HEAD | 客户端组，仅记录 `client-startGame-head` | [A01-01](../acceptance/A01-01.md) |
| A01-FAIL-001 | `MinecraftServer.mitenewera$missingRequiredTarget` HEAD，`remap=false` | 仅隔离专服设置 `mitenewera.verifyMixinFailure=true` 时故意触发缺失目标错误 | [A01-01](../acceptance/A01-01.md) |
| A02-NET-001 | `PacketBuffer.writeItemStackToBuffer(ItemStack)` 重定向 `getItemDamage()` | 仅 `ITransportAuxItem` 另取有符号 short 范围的 aux，保留包格式和读路径 | [A02-01](../acceptance/A02-01.md) |
| A02-CLIENT-001 | 客户端 `NetHandlerPlayClient.handleConfirmTransaction(S32PacketConfirmTransaction)` HEAD，`require=1` | 仅 `mitenewera.pairScenario=a02-durability` 记录真实窗口号、action 与 accepted 值；不更改处理结果 | [A02-01](../acceptance/A02-01.md) |
| A03-CLONE-001 | `EntityPlayer.clonePlayer(EntityPlayer,boolean)` HEAD、`extendedProperties` 写入重定向及 RETURN | 预检并分离本模组玩家状态，通过 `Entity` 访问器写入副本。保留其他属性对象和 Forge Clone 事件，启用经验桥时刷新经验显示字段 | [A03-02](../acceptance/A03-02.md) |
| A03_PLAYER_STATE_NBT_GUARD | `Entity.readFromNBT` HEAD、RETURN 和 `writeToNBT` HEAD | 在 Forge 扩展属性异常捕获范围外检查本模组玩家状态，拒绝隔离状态的读写 | [A03-03](../acceptance/A03-03.md) |

## 玩家实验开关

经验桥由 `mitenewera.enableProgressionBridge` 控制，代谢、移动与战斗费用共用 `mitenewera.enableFoodStatsBridge`。自 [E06-02](../acceptance/E06-02.md) 起两端默认开启，隔离对照可分别显式设为 `false`。普通新档无需启动参数，服务端和客户端须同版且配置相同。

| 补丁 ID | 目标和注入点 | 启用后的影响 | 验收 |
| --- | --- | --- | --- |
| B04_REPRESENTATIVE_FOOD | 在 ItemSeeds 覆盖继承的 onItemRightClick、onEaten、getItemUseAction、getMaxItemUseDuration | 双端 EARLY，仅代谢桥开启时对小麦种子生效。保留 onItemUse 播种优先，其他种子调用父类 | [B04-05](../acceptance/B04-05.md) |
| B04_REPRESENTATIVE_FOOD | `ItemFood.onItemRightClick(ItemStack,World,EntityPlayer)` 和 `onEaten(ItemStack,World,EntityPlayer)` 返回 ItemStack，HEAD 可取消 | 仅代谢桥启用时接管苹果、面包、熟牛肉及蘑菇煲的进食开始，蘑菇煲另有完成入口 | [B04-02](../acceptance/B04-02.md)、[B04-03](../acceptance/B04-03.md) |
| B04_REPRESENTATIVE_FOOD | `ItemSoup.onEaten(ItemStack,World,EntityPlayer)` 返回 ItemStack，HEAD 可取消 | 双端 EARLY，仅代谢桥开启时接管蘑菇煲。B04-07-D01 暂将宿主单份蘑菇煲视作普通植物食物，服务端确认消耗后在原槽返碗。中断及创造模式均不返碗 | [B04-07](../acceptance/B04-07.md) |
| B01-XP-001 | `EntityPlayer.addExperience(int)` HEAD | 取消原版增量，仅服务端修改 rawXp | [B01-02](../acceptance/B01-02.md) |
| B01-XP-002 | `EntityPlayer.addExperienceLevel(int)` HEAD | 取消独立等级写入，服务端记录非零请求 | [B01-02](../acceptance/B01-02.md) |
| B01-XP-003 | `EntityPlayer.readEntityFromNBT` RETURN | 由玩家状态重建原版经验字段 | [B01-02](../acceptance/B01-02.md) |
| B01_CLIENT_EXPERIENCE | 客户端 `NetHandlerPlayClient.handleSetExperience` HEAD | 经验桥启用时忽略窄字段的原生包，使用完整快照 | [B01-03](../acceptance/B01-03.md) |
| E03_DEATH_EXPERIENCE | `EntityPlayerMP.onDeath` 首次取服务端管理器前、`EntityLivingBase.onDeathUpdate` 查询掉落开关及 `EntityXPOrb.onCollideWithPlayer` 发布事件处，各 1 处 | 经验桥启用时冻结死亡值、代替玩家掉球分支，拾取在事件前后校验归属和视线 | [E03-03](../acceptance/E03-03.md) |
| B01-CAP-001 | `EntityLivingBase.getMaxHealth()` HEAD | 仅玩家按等级返回生命上限 | [B01-02](../acceptance/B01-02.md) |
| E05_PLAYER_HEALTH_HUD | 仅客户端 `GuiIngameForge.renderHealth(II)V`，`@ModifyVariable` 首个 float STORE，`ordinal=0`，`remap=false` | 经验桥启用后按玩家实际生命上限绘制心槽 | [E05-01](../acceptance/E05-01.md) |
| B07_FOOD_STATS_METABOLISM | `FoodStats.onUpdate(EntityPlayer)` HEAD | 仅服务端改由 `FoodStatsBridge` 更新，取消原版代谢 | [B07-01](../acceptance/B07-01.md) |
| B05_PLAYER_EFFECT_TICKS | `PotionEffect.onUpdate(EntityLivingBase)` 中唯一的 `Potion.isReady(II)Z` | 开启代谢桥时由服务端结算玩家中毒、凋零、再生和饥饿。宿主负责减时、过期和同步，其他效果及非玩家沿用原路径 | [B05-02](../acceptance/B05-02.md) · [B05-03](../acceptance/B05-03.md) |
| B06_MOVEMENT_COST | `NetHandlerPlayServer.processPlayer(C03PacketPlayer)` 重定向 `addMovementStat` 并在 `handleFalling` 前注入，各 1 处。`EntityPlayer.addMovementStat(DDD)V` 重定向 `addStat` 和 `addExhaustion`，分别 5 和 4 处 | 启用时，移动包只在通过碰撞校验后按起点与落点差统计一次，回退不记距离。服务端按宿主选定分支收费并抑制原版移动消耗。关闭时保留原调用位置 | [B06-02](../acceptance/B06-02.md) |
| B06_SERVER_JUMP_COST | `NetHandlerPlayServer.processPlayer(C03PacketPlayer)` 的 `EntityPlayerMP.jump()` 调用，以及 `EntityPlayer.jump()` 中 2 个 `addExhaustion(F)` 调用 | 仅通过服务端接地→离地正向位移分支调用；启用时以共享 hunger 成本替代原版疲劳，其他跳跃调用和关闭开关路径保留宿主行为 | [B06-03](../acceptance/B06-03.md) |
| B06_MOVEMENT_ENERGY、B06_SPRINT_ENERGY、B06_SERVER_JUMP_COST | `EntityPlayer.onLivingUpdate()V` HEAD、修改 `setBaseValue(D)` 入参及 RETURN。客户端 `EntityPlayerSP` 构造 RETURN 和 `onLivingUpdate()V` 内读取 `getFoodLevel()`。服务端 `processEntityAction(C0BPacketEntityAction)` 中的两次 `setSprinting(Z)` | 代谢桥开启后按双食物快照限制移动与疾跑。首包前客户端暂按空能量。疾跑请求两处均须命中，其余各一处 | [B06-09](../acceptance/B06-09.md) |
| B06_ROWING_COST | `EntityBoat.onUpdate()V` 首次 GETFIELD `EntityLivingBase.moveForward:F` 前注入，ordinal 0，require 与 allow 均为 1 | 仅代谢桥开启且服务器乘客与船相互绑定时计费，不改输入、船速、移动统计或 Forge 事件 | [B06-07](../acceptance/B06-07.md)、[B06-08](../acceptance/B06-08.md) |
| B06_PLACEMENT_COST | `ForgeHooks.onPlaceItemIntoWorld(ItemStack,EntityPlayer,World,int,int,int,int,float,float,float)boolean`，HEAD 可取消，RETURN 观察返回值，均不重映射 | 代谢桥启用时服务端拒绝无能量的正硬度放置，允许后保留 Forge 事件，仅成功计费 | [B06-05](../acceptance/B06-05.md)、[B06-06](../acceptance/B06-06.md) |
| E02_COMBAT_COST | `EntityPlayer.attackTargetEntityWithCurrentItem` 内的目标 `attackEntityFrom` 和 `addExhaustion`，以及 `damageEntity` 内的 `addExhaustion`，各重定向 1 处 | 受击返回假时在返回处计近战费，返回真时替代原版消耗。玩家失血分支按来源值计费。保留 Forge 事件与宿主受击、伤害和装备处理 | [E02-02](../acceptance/E02-02.md) |

## 物品、容器与采集

| 补丁 ID | 目标和注入点 | 适用条件及影响 | 验收 |
| --- | --- | --- | --- |
| C01-REPAIR-001 | `ContainerRepair.updateRepairOutput()` HEAD | 任一输入实现 `IRejectVanillaRepair` 时清空输出与费用并取消原版铁砧处理 | [C01-02](../acceptance/C01-02.md) |
| C02_FURNACE_OUTPUT_PICKUP | `Container.slotClick(int,int,int,EntityPlayer)` HEAD | 仅原生炉与圆石炉输出槽 2、非拖拽普通左右键、光标已持匹配普通栈时按剩余容量领取。保留 `decrStackSize` 和 `onPickupFromSlot` | [C02-01](../acceptance/C02-01.md) · [D04-01](../acceptance/D04-01.md) |
| D04_KILN_OUTPUT | `TileEntityHopper.func_145891_a(IHopper)Z` HEAD | 仅服务端原生方块漏斗正上方为圆石炉时接管拉取，沿用宿主冷却、红石门控及插入函数。其余来源与漏斗矿车沿用原路径 | [D04-01](../acceptance/D04-01.md) |
| C01_GRAVEL_ITEM_METADATA | `Block.harvestBlock` 重定向 `dropBlockAsItem`；`Block.damageDropped(int)`、`Block.createStackedBlock(int)`、`Item.getMetadata(int)` HEAD | 砂砾物品映射由 `GravelMetadata` 统一处理，metadata 2 保留，metadata 1 映射为 0；其他方块沿原路径 | [C01-05](../acceptance/C01-05.md) |
| C03_BLOCK_HARDNESS | `ForgeHooks.canHarvestBlock`、`canToolHarvestBlock` HEAD（不重映射），`Block.getBlockHardness(World,int,int,int)` RETURN，均可取消且 `allow=1` | 前两处限登记矿石，第三处限当前坐标的雪层、藤蔓和[单格草及双格高草](../acceptance/C04-03.md) | [C03-08](../acceptance/C03-08.md) · [C03-09](../acceptance/C03-09.md) |
| C03_MINING_COSTS | `ItemInWorldManager.onBlockClicked` 首次裂纹与第二处 `tryHarvestBlock`、`cancelDestroyingBlock` HEAD、`updateBlockRemoving` 两处相对硬度查询 | 启用代谢桥后，对普通代表块及铜镐采铜的有效连续推进或成功一击收费。提前请求与等包路径均在宿主进度首次达标后停费。铜镐另验准入与损耗 | [C03-03](../acceptance/C03-03.md)、[C03-05](../acceptance/C03-05.md)、[C03-07](../acceptance/C03-07.md) |
| C04_GRAVEL_ORDINARY_DROP | `Block.getDrops` HEAD（`remap=false`）；`BlockGravel.getItemDropped(int,Random,int)` HEAD；经 `Block.harvestBlock` 调用的 `dropBlockAsItem` 重定向 | 原版砂砾只在合格的服务端玩家采集上下文消费一次随机结果。保留 Forge 可修改或取消的掉落事件 | [C04-02](../acceptance/C04-02.md) |
| C04_GATHER_FINISH | `ItemInWorldManager.uncheckedTryHarvestBlock` HEAD 可取消及 0.7 常量，`cancelDestroyingBlock` HEAD。各处 `require=1`、`allow=1` | 砂砾、单格普通草和双格高草要求完整进度，取消时撤销同坐标的待完成请求，拦截停止后的完成包。其余方块保留宿主阈值 | [C04-02](../acceptance/C04-02.md) · [C04-03](../acceptance/C04-03.md#打草时长复审) |
| C04_TALL_GRASS_SEEDS | 包装 `ItemInWorldManager.tryHarvestBlock` 内的 `Block.harvestBlock`，保留第一个工具栈。`BlockTallGrass.getDrops` HEAD 可取消，`remap=false`。各处 `require=1`、`allow=1` | 只在真实生存采收单格普通草时给出一次候选，跳过剪取，保留 Forge 破坏和掉落事件，嵌套查询不重复抽样 | [C04-03](../acceptance/C04-03.md#打草时长复审) |
| C07_OWNED_TOOL_DAMAGE | `ItemStack.damageItem(int,EntityLivingBase)` 与 `attemptDamageItem(int,Random)` HEAD；`EntityPlayer.attackTargetEntityWithCurrentItem` 中只重定向铜镐破裂后的 `stackSize` 读取 | 铜镐只由 `CopperWear` 服务端结算，无持有者的请求被拒绝。宿主不会在破裂后再次清除 Forge 监听器替换的物品 | [C07-02](../acceptance/C07-02.md) |
