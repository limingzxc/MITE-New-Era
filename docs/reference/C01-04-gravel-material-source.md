# C01-04：砂砾普通材料的源码事实摘录

日期：2026-12-13。此页补充[原参考包的砂砾规则](mite-r196-2026-12-11/docs/differences/02-采集生产方块与自动化差异.md)，仅证明八种普通物品的身份和栈上限；完整材质、经验、配方、环境伤害与掉落接线另验。

原研究库只读路径：`D:/laji/mite-r196-mechanics-audit/sources/MITE-1.6.4-R196/net/minecraft/`。下列为本轮实读事实，不将旧整数 ID 当作移植接口。

| 原源码与行 | 原字段 / 材质 | 新稳定注册名 |
| --- | --- | --- |
| Item.java:277 | silverNugget / Material.silver / ItemNugget | mitenewera:silver_nugget |
| Item.java:279 | mithrilNugget / Material.mithril / ItemNugget | mitenewera:mithril_nugget |
| Item.java:280 | adamantiumNugget / Material.adamantium / ItemNugget | mitenewera:adamantium_nugget |
| Item.java:451 | chipFlint / Material.flint / ItemShard | mitenewera:flint_fragment |
| Item.java:452 | shardObsidian / Material.obsidian / ItemShard | mitenewera:obsidian_fragment |
| Item.java:447 | shardEmerald / Material.emerald / ItemShard | mitenewera:emerald_shard |
| Item.java:448 | shardDiamond / Material.diamond / ItemShard | mitenewera:diamond_shard |
| Item.java:449 | shardNetherQuartz / Material.quartz / ItemShard | mitenewera:quartz_shard |

`ItemNugget.java:15` 和 `ItemShard.java:14` 均显式执行 `this.setMaxStackSize(64);`，随后均设置材料创意页。碎片栈64来自此源码事实，不以当前实现反推，也不由“矿粒64”泛化。`Item.java:181` 的完整 flint 明确为16，本次未修改原版 flint；下一项真实砂砾接线须单独处理。

| 文件 | SHA-256 |
| --- | --- |
| Item.java | 76df343fab4ec40b23338ae12dd26e2645997448654b92071db03d00014660c3 |
| ItemNugget.java | 84229c55fa3e4be0647ae09314051fb9f7f293f1d0042a1f3b324ce3b12cff50 |
| ItemShard.java | afc48d5c88dad4b155539f49d56981c25fbb2be4f69843f74f2ea227ad8255a5 |

项目决定：名称映射如上；八项仅保存普通材料身份/64栈事实，不构造包含未知工具数值的完整 MaterialDefinition；普通无耐久 Item、原版纹理占位、中英名称、材料创意页与命令获取属于本子项接入。配方、兑换和XP收益均未开放；原作素材与完整物品等价不在本页结论内。
