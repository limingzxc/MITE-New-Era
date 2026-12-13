# C01-05：完整燧石与砂砾元数据源码事实

原研究库：`D:/laji/mite-r196-mechanics-audit/sources/MITE-1.6.4-R196/net/minecraft/`。本次只读核对，不修改原参考资料。

| 来源 | 事实 |
| --- | --- |
| Item.java:181 | 完整flint显式setMaxStackSize(16)，碎片的64栈不适用于完整燧石 |
| BlockGravel.java:75–91 | 世界metadata0=Gravel、1=Village Road、2=Nether Gravel；合法0..2；getItemSubtype返回2→2，0/1→0 |
| Block.java:1650–1651 | createStackedBlock通过getItemSubtype构造物品；道路丝触取物也应归普通0 |
| Block.java:1549–1555 | 放置携带物品子类型；合法可获得砂砾物品为0和2 |

| 源码 | SHA-256 |
| --- | --- |
| Item.java | 76df343fab4ec40b23338ae12dd26e2645997448654b92071db03d00014660c3 |
| BlockGravel.java | 5c7ce9ce959362d7d31321c8530f1d49556b62c45437e098f83ad14ba2c14cef |
| Block.java | b07cb2f78414721f1ee356decdc7067ee462a130c7b7651bc46f9c2afb5e3a42 |

1.7.10默认ItemBlock未启用砂砾子类型，getMetadata继承Item的0；仅设置hasSubtypes不足以保留再放置的2。Block.createStackedBlock在有子类型时直接保留原meta，必须对砂砾道路1规范化；damageDropped影响原生取物和失败落地方块物品。窄补丁只改Blocks.gravel，原生丝触事件和物品产生流程仍由宿主执行。

项目决定：非法metadata归0；保留原minecraft注册身份、砂砾64栈和原版占位显示。无世界生成/掉落树/道路物理或下界材质等价结论。新世界边界内测试合法栈；不为既有超16燧石存量提供迁移器。
