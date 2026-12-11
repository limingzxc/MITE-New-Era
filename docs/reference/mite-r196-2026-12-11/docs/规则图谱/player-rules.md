# 玩家生存与成长规则索引

本章保留 98 条带玩家、实体、物品或世界行为意义的规则与条件。相对原版描述仅作为差异背景，真正的目标行为以 MITE 一侧和条件说明为准。仅移除研究审计和非玩法差异；源代码定位与反编译/字节码字段不属于游戏设计文档。

[返回游戏设计目录](../README.md)

<a id="DIFF-S-001"></a>
## DIFF-S-001 — 两条食物库存替代原版食物值和浮点饱和度

**系统：** 生存与成长

**原版背景：** 原版 foodLevel 初值20、foodSaturationLevel初值5；食物回复值上限20，饱和度最多等于食物值

**R196规则：** 改为整数 satiation/饱食度与 nutrition/营养值，创建时两者均取等级上限；isHungry只看S==0，isStarving只看N==0，hasFoodEnergy看S+N!=0

**条件与例外：** 不能把nutrition译成原版隐藏饱和度；S>0、N==0仍会饿伤

<a id="DIFF-S-002"></a>
## DIFF-S-002 — 等级决定生命和两条食物容量

**系统：** 生存与成长

**原版背景：** 玩家生命默认20，食物值上限20，不随经验等级递增

**R196规则：** 生命与S、N上限均为max(min(6+trunc0(L/5)*2,20),6)：初始6，5级8，35级20。玩家getMaxHealth直接返回等级生命上限

**条件与例外：** Java整数除法向零取整；负等级上限仍至少6；玩家Health Boost属性不直接改变此getter

<a id="DIFF-S-003"></a>
## DIFF-S-003 — 经验曲线改写并允许负等级

**系统：** 生存与成长

**原版背景：** 每级经验条容量L<15为17、15..29为17+3(L-15)、L>=30为62+7(L-30)；扣级低于0会清零

**R196规则：** 非负累计门槛为5L²+15L，正常表到200级；负经验按max(-ceil(-XP/20),-40)得到等级，总经验最低-800；创造模式负经验显示0级

**条件与例外：** 0→1需要20XP。-1XP为-1级，-30XP为-2级。未宣称极大整数溢出已受到保护

<a id="DIFF-S-004"></a>
## DIFF-S-004 — 经验降级会截短生命与食物，升级不补满

**系统：** 生存与成长

**原版背景：** 经验级别变动不改变玩家常规生命/食物上限

**R196规则：** 降级重新钳制当前生命及S、N；升级可扩大上限但addExperience入口强制suppress_healing=true，不补生命或食物

**条件与例外：** 不是每升一级都播放升级声：生命上限实际增加且声音间隔等条件满足才播放

<a id="DIFF-S-005"></a>
## DIFF-S-005 — 等级参与采掘和近战倍率

**系统：** 生存与成长

**原版背景：** 正常挖掘和基础近战计算没有按玩家经验等级的这组倍率

**R196规则：** 采掘乘1+0.02L；正等级近战乘1+0.005L，负等级近战乘1+0.02L。技能启用时，缺Fighting只取消正等级奖励；负等级惩罚仍生效

**条件与例外：** 近战先处理暴击，再处理此倍率，附魔等后续仍独立；Archery与箭散布见DIFF-E-046

<a id="DIFF-S-006"></a>
## DIFF-S-006 — 13项技能以位集合保存

**系统：** 技能

**原版背景：** 原版玩家/命令注册路径无MITE职业技能集合；经验级主要用于附魔和砧

**R196规则：** 注册Fighting、Archery、Mining、Food Preparation、Masonry、Farming、Tinkering、Carpentry、Blacksmithing、Brewing、Fine Arts、Enchanting、Fishing。技能ID为位；候选组合任一组全部位满足即可

**条件与例外：** 只在世界启用技能时相应门控生效；不是使用次数累加的熟练度

<a id="DIFF-S-008"></a>
## DIFF-S-008 — 静止玩家也有基础饥饿并周期强制扣营养

**系统：** 代谢

**原版背景：** 原版FoodStats本身不逐tick增加耗竭；耗竭>4才结算一次，先扣浮点饱和度再扣食物

**R196规则：** 服务端每次更新加0.002*环境倍率hunger；非创造另加0.0005的仅营养进度。hunger>=4结算一次，通常先扣S，但仅营养进度达到4且N>0时强制扣N并清该进度

**条件与例外：** 不是每次hunger结算都同时扣两条库存；创造、内部专服账号等有豁免

<a id="DIFF-S-009"></a>
## DIFF-S-009 — 雨水、浸水、寒冷和营养不良增加基础消耗

**系统：** 代谢

**原版背景：** 原版基础耗竭更新没有湿度或营养素倍率

**R196规则：** 倍率=1+wetness+malnourishment；雨0.25/雷雨0.5、脚部水0.25/上身水0.5取较大值；普通雨+脚部水额外0.125；冻结群系湿度翻倍，足够热群系清湿度；营养不良另加0.5

**条件与例外：** 不是完整体温系统

<a id="DIFF-S-010"></a>
## DIFF-S-010 — 营养归零的饥饿伤害改用较慢进度

**系统：** 代谢

**原版背景：** 原版食物值<=0每80次更新尝试1点饥饿伤害；按难度保留血量

**R196规则：** N==0即启动starve_progress，每次+0.002，达到1尝试1点饥饿伤害后减1；即使S>0也启动。困难可致死

**条件与例外：** 浮点累加不应强写精确500 tick；难度条件代码保留，但正常世界困难强制生效

<a id="DIFF-S-011"></a>
## DIFF-S-011 — 自然回血由营养、卧床及附魔共同定速

**系统：** 代谢

**原版背景：** 原版foodLevel>=18且未满血，每80次更新回血1并增加3耗竭

**R196规则：** 只要N>0，进度每次增加(0.0004+N*0.00002)*(营养不良?0.25:1)*(卧床?4:1)*再生附魔倍率；满足回血条件且>=1则回血1、加1hunger、进度减1

**条件与例外：** 血满/其他不满足shouldHeal条件时清进度；不是满饱食才回血。自然再生布尔规则被本体固定true

<a id="DIFF-S-012"></a>
## DIFF-S-012 — 蛋白、必需脂肪和植物营养素长期存量

**系统：** 代谢

**原版背景：** 原版FoodStats与食物只有回复值/饱和系数，不保存这三类玩家营养存量

**R196规则：** 三类库存上限160000，非创造每次FoodStats更新各减1；食品补对应营养，种子另补2000脂肪；营养不良判定取蛋白或植物营养素<1

**条件与例外：** 不能仅因脂肪为0就认定isMalnourished为真；重生复制长期存量

<a id="DIFF-S-013"></a>
## DIFF-S-013 — 糖累积胰岛素抵抗并采用迟滞恢复

**系统：** 代谢

**原版背景：** 原版食物没有糖响应、胰岛素抵抗数值或相应等级

**R196规则：** 食物响应=int(sugar*4.8)，数值钳到0..192000，非创造每更新减1；轻/中/重阈值48000/96000/144000。降档保留上一档直到更低边界，0才完全清状态

**条件与例外：** 不是每tick直接按阈值重新分类；跨越阈值向上立即加重

<a id="DIFF-S-014"></a>
## DIFF-S-014 — 中重度糖抵抗降低食物收益并引发恶心中毒

**系统：** 代谢

**原版背景：** 原版同一食物收益不随长期糖摄入历史改变

**R196规则：** 中/重度不能代谢糖：sugar>0且<1000时饱食收益减1，否则减sugar/1000。摄入正响应且已抵抗时加400tick恶心；重度另加max(int(响应/48),100)tick中毒

**条件与例外：** 本次食物先按摄入前状态求饱食收益，再增加抵抗，所以下一口才用新档位收益；未给getSatiation结果另加0下限

<a id="DIFF-S-015"></a>
## DIFF-S-015 — 摄入受水下、恶心、双库存及缺营养特例限制

**系统：** 饮食

**原版背景：** 原版canEat仅检查always-edible或foodLevel<20，并排除disableDamage；没有水下/恶心前置拒绝

**R196规则：** 先拒绝头在水中且不能水下呼吸、或恶心；再检查可摄入与always-edible；缺蛋白/植物营养素时可吃对应食物补缺，否则按S、N容量优先判定；最后检查饮食诅咒

**条件与例外：** Always Edible跳过容量，仍受身体状态与诅咒；脂肪不足不提供容量特许；详细分支见旧SURV-010

<a id="DIFF-S-016"></a>
## DIFF-S-016 — 爬梯与疾跑的消耗改变

**系统：** 行动

**原版背景：** 原版上爬仅记统计不加该项耗竭；地面疾跑约0.1/格，普通行走0.01/格

**R196规则：** 上爬按上升距离/10加hunger；地面疾跑改0.05/格，行走仍0.01/格；游泳仍0.015/格

**条件与例外：** 另有基础代谢，不能仅凭疾跑单项减半宣称总食物消耗减半

<a id="DIFF-S-017"></a>
## DIFF-S-017 — 无食物能量会减速、阻止疾跑并削弱采掘

**系统：** 行动

**原版背景：** 原版疾跑要求foodLevel>6或可飞行；该食物状态不在getWalkSpeed或采掘力量内施加MITE的倍率

**R196规则：** 疾跑条件改S+N!=0或可飞行；两者皆空时步行和空中移动因子乘0.75，采掘力量另除5；方块放置也可因无能量被拒绝

**条件与例外：** 不应把isHungry(S==0)等同无能量；N>0仍可疾跑

<a id="DIFF-S-018"></a>
## DIFF-S-018 — 玩家出水后逐步恢复空气

**系统：** 行动

**原版背景：** 原版不在水中时直接setAir(300)

**R196规则：** 玩家出水每次恢复10，钳0..300；非玩家仍直接300。不能屏息诅咒另把玩家setAir输入上限限制90

**条件与例外：** 露头一下不再立即补满气；水下呼吸、无空气需求和伤害权限仍先检查

<a id="DIFF-S-020"></a>
## DIFF-S-020 — 死亡经验球按总XP三分之一且有本人归属

**系统：** 死亡与重生

**原版背景：** 原版死亡经验为min(等级*7,100)，球没有MITE的死亡者用户名归属规则

**R196规则：** 死亡经验值为trunc0(总XP/3)，只对>0部分生成球；球绑定死亡用户名且age=-18000，其他用户名不能拾取，拾取还要求视线/延迟条件

**条件与例外：** 负经验不生成负球；回收可用于偿还负债；经验球通用拾取见DIFF-E-053

<a id="DIFF-S-021"></a>
## DIFF-S-021 — 重生保留长期营养、糖抵抗与技能

**系统：** 死亡与重生

**原版背景：** 原版新建重生对象和clone流程没有这些MITE长期状态

**R196规则：** 重生明确复制蛋白、脂肪、植物营养素、抵抗数值/档位、技能及当日学习记录；正常死亡不复制旧FoodStats，生命再按最终上限钳制

**条件与例外：** 死亡不自动治疗营养不良或糖抵抗，也不能通过死亡绕开一天一技能；固定false的keepInventory分支不是正常选项

<a id="DIFF-S-023"></a>
## DIFF-S-023 — 白天可卧床，床需遮蔽且身体状态合格

**系统：** 睡眠

**原版背景：** 原版sleepInBedAt在白天拒绝，检查距离与附近EntityMob，没有MITE的户外/营养/中毒/挖掘者检查链

**R196规则：** 卧床先检查活着/未卧床/surface，再依次检查附近敌人、户外、N==0、上方不通行、中毒、附近敌人挖掘；通过后卧床并设置重生点

**条件与例外：** 卧床不等于sleeping，cannot_sleep不直接禁止进床；S==0,N>0仍可卧床

<a id="DIFF-S-024"></a>
## DIFF-S-024 — 睡眠分四状态，受时间窗口与血月限制

**系统：** 睡眠

**原版背景：** 原版多人睡眠以isPlayerSleeping等标志判断，进入后约100tick满足fully asleep；世界直接跳至下一个清晨

**R196规则：** 使用fully_awake/falling_asleep/sleeping/waking_up；调整日内时间<4000或>=21000，非血月且非锦标赛，所有参与活玩家在床且至少1名才启动。客户端100更新后发送sleeping

**条件与例外：** 忽略死者及内部专服账号、锦标赛特权者；不能仅因所有玩家卧床就跳时

<a id="DIFF-S-025"></a>
## DIFF-S-025 — 睡眠快进仍模拟代谢、恢复与袭击

**系统：** 睡眠

**原版背景：** 原版世界睡眠跳时不逐个跳过tick调用每位玩家FoodStats

**R196规则：** runSleepTicks每模拟tick更新活玩家FoodStats；无能量或不再睡眠就中断；每tick有1/1000入口尝试现有怪寻路或新怪靠近，成功可唤醒。实际模拟次数推进世界总时

**条件与例外：** 1/1000只是尝试门槛，非成功袭击概率；1000以上实际睡眠清正负药水，完整且>=6000给wellRested成就

<a id="DIFF-S-026"></a>
## DIFF-S-026 — 普通卧床与快进的饥饿唤醒不同

**系统：** 睡眠

**原版背景：** 原版卧床更新不以MITE营养/食物能量两个指标分别唤醒

**R196规则：** 普通更新在床无效、附近敌人/挖掘者、N==0等情况下强制下床；快进函数自身用S+N==0中断。温和唤醒先waking_up，客户端计数降到0才fully_awake

**条件与例外：** N==0但S>0不能互换为无能量；一个函数的隔离判定不代表整个tick没有其他中断

<a id="DIFF-S-027"></a>
## DIFF-S-027 — 中毒间隔变长但移除留1生命保护

**系统：** 药水

**原版背景：** 原版毒每max(25>>a,1)tick触发，只有health>1才造成1点magic伤害

**R196规则：** 毒每max(100>>a,1)tick触发1点专用poison伤害，不再检查health>1

**条件与例外：** 最终仍经过免疫、防御和伤害入口；只说明毒可继续伤害低生命目标，不把所有目标都推成必死。触发以剩余duration取模

<a id="DIFF-S-028"></a>
## DIFF-S-028 — 饱和效果回复两条新库存

**系统：** 药水

**原版背景：** 原版Saturation调用addStats(a+1,1)：回复食物值并按原版规则加饱和度

**R196规则：** 改为创建临时食品，给予a+1饱食度与a+1营养；不补三类长期营养素

**条件与例外：** 瞬时治疗/伤害的4<<a和6<<a、亡灵反转主干保留，不能写成全部药水重做；防御等差异另在实体域

<a id="DIFF-S-029"></a>
## DIFF-S-029 — 女巫诅咒具有延迟、生效和识别阶段

**系统：** 诅咒

**原版背景：** 原版女巫以饮药、投掷药水战斗，玩家和世界没有对应的16项延迟诅咒登记

**R196规则：** 存活女巫对无已生效/待生效诅咒玩家建立记录，以用户名+女巫UUID标识，延迟6000世界tick；生效与效果已知分开，行为查询可识别效果

**条件与例外：** 随机类型受女巫种子和用户名影响；一次只容1条待/已生效诅咒

<a id="DIFF-S-030"></a>
## DIFF-S-030 — 杀施咒女巫或喝消咒瓶解除

**系统：** 诅咒

**原版背景：** 原版牛奶解除药水效果，没有世界女巫UUID绑定的诅咒解除事务

**R196规则：** 施咒女巫死亡按UUID移除其诅咒；注册的消咒瓶饮用完成清全部药水，并按用户名移除诅咒，返玻璃瓶

**条件与例外：** 禁饮对消咒瓶留例外，水下/恶心前置限制仍适用；玩家普通死亡不在此处移除世界诅咒

<a id="DIFF-S-031"></a>
## DIFF-S-031 — 诅咒1：装备加速损耗

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 生存玩家持有装备本次损伤乘2，之后仍进入材质/附魔等损伤管线

**条件与例外：** 创造分支先返回；不等于所有耐久自然每tick减2

<a id="DIFF-S-032"></a>
## DIFF-S-032 — 诅咒2：不能屏息

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 玩家setAir输入>90时限90

**条件与例外：** 只确证setAir上限；不从decreaseAirSupply空if推断额外倍率

<a id="DIFF-S-033"></a>
## DIFF-S-033 — 诅咒3：不能疾跑

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 客户端setSprinting(true)被改false并识别诅咒

**条件与例外：** 操作层阻断，不能把它写成常驻速度药水

<a id="DIFF-S-034"></a>
## DIFF-S-034 — 诅咒4：不能吃动物

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 有animalProduct标签的摄入物拒绝

**条件与例外：** 混合食品可能同时有动物与植物标签

<a id="DIFF-S-035"></a>
## DIFF-S-035 — 诅咒5：不能吃植物

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 有plantProduct标签的摄入物拒绝

**条件与例外：** 不是只按物品名或食谱是否出现肉判断

<a id="DIFF-S-036"></a>
## DIFF-S-036 — 诅咒6：不能饮用

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** isDrinkable摄入物拒绝，消咒瓶显式豁免

**条件与例外：** 消咒瓶仍须通过身体状态检查

<a id="DIFF-S-037"></a>
## DIFF-S-037 — 诅咒7：末影人敌意

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 非诱饵末影人shouldAttackPlayer的1/3随机分支见诅咒就返回true

**条件与例外：** 不是每次更新必定敌对，后续常规凝视分支仍存在

<a id="DIFF-S-038"></a>
## DIFF-S-038 — 诅咒8：笨拙

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 最低制作品质有效等级减20，制造经验成本翻倍，基础制造周期翻倍

**条件与例外：** 工时之后仍受等级/台倍率及最少25限制；跨见DIFF-P-006

<a id="DIFF-S-039"></a>
## DIFF-S-039 — 诅咒9：植物缠身

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 脚部藤蔓时横向/前进输入乘0.2，其他plants材质乘0.4

**条件与例外：** 仅对应足部材质条件，非所有移动永久减速

<a id="DIFF-S-040"></a>
## DIFF-S-040 — 诅咒10：不能穿甲

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 生效时掉全部已穿甲，右键装备与护甲槽准入拒绝

**条件与例外：** 已穿戴和后续准入两条路径都必须实现

<a id="DIFF-S-041"></a>
## DIFF-S-041 — 诅咒11：不能开箱

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** BlockChest.canOpenChest拒绝

**条件与例外：** 不因上方通畅而绕过，详见DIFF-P-068

<a id="DIFF-S-042"></a>
## DIFF-S-042 — 诅咒12：不能睡眠

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** falling_asleep阶段改回fully_awake或waking_up

**条件与例外：** 允许先卧床；阻止完成sleeping

<a id="DIFF-S-043"></a>
## DIFF-S-043 — 诅咒13：恐惧蜘蛛

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 蜘蛛族canBeAttackedBy以nextInt(4)>0且攻击者有诅咒时拒绝

**条件与例外：** 3/4分支拒绝，剩余分支仍走父类，非无条件全免疫

<a id="DIFF-S-044"></a>
## DIFF-S-044 — 诅咒14：恐惧狼

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 狼canBeAttackedBy以nextInt(4)>0且攻击者有诅咒时拒绝

**条件与例外：** 3/4分支拒绝，其余交父类

<a id="DIFF-S-045"></a>
## DIFF-S-045 — 诅咒15：恐惧苦力怕

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** 苦力怕canBeAttackedBy以nextInt(4)>0且攻击者有诅咒时拒绝

**条件与例外：** 3/4分支拒绝，其余交父类

<a id="DIFF-S-046"></a>
## DIFF-S-046 — 诅咒16：恐惧亡灵

**系统：** 诅咒

**原版背景：** 原版对应交互没有MITE这项诅咒门控；普通行为由引用处实现

**R196规则：** Entity.canBeAttackedBy对亡灵目标以nextInt(4)>0且攻击者有诅咒时拒绝

**条件与例外：** 该方法注明仅应客户端调用；不能误写服务端无条件免疫

<a id="DIFF-S-047"></a>
## DIFF-S-047 — 快捷栏箭矢才算准备好的箭

**系统：** 交互与操作

**原版背景：** 原版弓检查inventory.hasItem普通箭，可消耗整个背包中的箭

**R196规则：** getReadiedArrow只找快捷栏中首个数量>0的ItemArrow；弓以该材质箭创建弹体并消耗相应快捷栏格

**条件与例外：** 背包深处的箭起初不算已备箭；但耗尽快捷箭且无其他快捷箭时，consumeArrow直接从主栏9..35补同itemID整栈，无普通autoStock时间窗。匹配不再核subtype/tag/数量；若还有其他材质快捷箭则不补原ID而使用下一首箭。材质伤害与回收在实体域

<a id="DIFF-S-048"></a>
## DIFF-S-048 — 消耗后可自动切换类似物或补货

**系统：** 交互与操作

**原版背景：** 原版InventoryPlayer没有MITE的类似物匹配/消费后补货事务

**R196规则：** 自动换物按整个主栏的最高相似度选取，快捷栏从当前槽环绕优先只用于同分；同ID100、其他相似度钳0..99，沙砾到铲有特例1。若最高候选在主背包，须autoStockEnabled且当前槽空才搬整栈并发送两单槽包；否则可直接切快捷格

**条件与例外：** autoStock时间窗为上次使用记录3000ms中排除最初250ms；非立即调用只记录pending且返回false，立即快捷切换不受该窗口限制。全背包高分可覆盖快捷栏低分，当前槽本身为最高候选时早退，不继续找第二名；滚动换槽清自动采掘/使用状态

<a id="DIFF-S-050"></a>
## DIFF-S-050 — 自动使用模式限摄入物

**系统：** 交互与操作

**原版背景：** 原版使用动作由使用键状态驱动，没有MITE自动摄入模式

**R196规则：** 只有EnumItemInUseAction.isIngestion物品可设自动使用；与自动采集互斥；实际Minecraft更新仍经过可摄入/物品使用流程，持物类型改变或补货失败可清模式

**条件与例外：** 不能推广为所有物品都能自动右键；自动进食不跳过容量、水下、恶心或诅咒

<a id="DIFF-S-051"></a>
## DIFF-S-051 — 常规难度强制困难并允许两类生成

**系统：** 世界与服务器设置

**原版背景：** 原版setDifficultyForAllWorlds尊重传入难度，只有极限模式强制3；专服另读怪物/动物配置

**R196规则：** 所有非空WorldServer直接difficultySetting=3并setAllowedSpawnTypes(true,true)，忽略传入参数；专服也写difficulty=3

**条件与例外：** 具体自然刷怪仍受其世界/群系条件

<a id="DIFF-S-052"></a>
## DIFF-S-052 — 游戏规则布尔读取固定，keepInventory强制关闭

**系统：** 世界与服务器设置

**原版背景：** 原版getGameRuleBooleanValue从存储GameRuleValue取值，存档/命令设定会影响对应布尔行为

**R196规则：** 布尔读取改走override：keepInventory=false；doFireTick、mobGriefing、doMobSpawning、doMobLoot、doTileDrops、commandBlockOutput、naturalRegeneration、doDaylightCycle全部true；未识别项报错后true

**条件与例外：** 字符串读写与NBT仍存在；保存或界面显示的字符串不能当实际布尔效果。旧文档keepInventory=true分析只是被阻断的分支

<a id="DIFF-S-053"></a>
## DIFF-S-053 — 专服常规游戏模式和地形类型固定

**系统：** 世界与服务器设置

**原版背景：** 原版专服从gamemode和level-type等设置选择默认模式/世界类型

**R196规则：** 非开发模式强制默认SURVIVAL；level-type使用固定LARGEBIOMES字符串。open锦标赛另固定seed=2

**条件与例外：** 此条限定DedicatedServer初始化入口；不把所有遗留创造API都说成删除

<a id="DIFF-S-054"></a>
## DIFF-S-054 — 非卧床下线可能触发按世界时段重连限制

**系统：** 世界与服务器设置

**原版背景：** 原版登录校验没有MITE这组下线世界时段等待记录

**R196规则：** 存活且非卧床等豁免条件者下线记录用户名、世界tick、调整小时及次日允许tick；登录在惩罚启用且有记录时检查，累计离线<=600tick可放行，最晚重连小时也可放行，否则依允许时段等待

**条件与例外：** 死亡/卧床下线/open锦标赛/指定特权者豁免；可命令关闭惩罚。记录为进程列表，此条不宣称服务器重启后持久化

<a id="DIFF-S-056"></a>
## DIFF-S-056 — 技能普通新世界入口受抑制，存档仍可保留开关

**系统：** 启用状态

**原版背景：** 原版没有对应职业世界选项与职业存档位

**R196规则：** 该输入声明professions_suppressed=true；建世界职业按钮最终drawButton=false，专服读取professions后强制false。已有世界仍从are_skills_enabled NBT读取，getter不覆盖；开发模式skills on可改世界标志

**条件与例外：** S-006/007等是条件启用功能，不能说本体普通开局必须选职业；也不能仅因新世界入口关闭就说全部技能永不可达或已移除

<a id="DIFF-S-057"></a>
## DIFF-S-057 — 遗物书首次阅读给经验并记录读书集

**系统：** 交互与操作

**原版背景：** 原版成书右键只打开书界面，不按参考索引首次奖励经验

**R196规则：** ItemReferencedBook服务端右键把reference_index加入个人已读列表；未读才给xp_reward，9本正常生成书各100；读齐1..9触发enlightenment。遗物签名和世界唯一生成见世界/生产域

**条件与例外：** 同参考索引不因拿到另一物品对象重复奖励；此条只证实当前玩家对象与存档读书集，不假设所有重生分支保留此列表

<a id="DIFF-S-058"></a>
## DIFF-S-058 — 方块、近战与交互触及分开并考虑高差

**系统：** 交互与操作

**原版背景：** 原版方块触及生存4.5/创造5；实体交互包服务端另用可见36或不可见9的距离平方门槛

**R196规则：** 方块触及生存基值2.75+物品对方块的奖励，创造5；实体近战基值1.5、交互2.5，再加高差修正和物品奖励，最后交目标adjustPlayerReach进一步调整

**条件与例外：** 高差<-0.5或>0.5分别向上下修正，斜率0.5并钳-1..1；射线实际可达还要判碰撞与视线，不能直接当球形攻击半径；工具族见DIFF-E-060

<a id="DIFF-S-059"></a>
## DIFF-S-059 — 专服新增六类锦标赛配置与限时

**系统：** 锦标赛（条件启用）

**原版背景：** 原版专服没有MITE的tournament-type和对应目标/赛区/时间配额

**R196规则：** 通过专服配置校验入口可设open/pickaxe/diamond/nether/score/wonder；前五类赛区半径384，wonder2048；score限12世界日、wonder432，超过限日时安排200tick关闭。所有类型阻止睡眠快进

**条件与例外：** 必须配置和校验才启用，不是一般生存世界默认规则；枚举声明本身不足，已核startServer/setTournamentType实际消费

<a id="DIFF-S-060"></a>
## DIFF-S-060 — 初生保护与赛事胜利事务

**系统：** 锦标赛（条件启用）

**原版背景：** 原版有出生点建设保护，但没有MITE这项新生时间限制的PVP安全区和镐赛事胜利判定

**R196规则：** 具有安全区赛事，距出生点平方<1024且ticksExisted<1000时，玩家来源伤害返回null。领取铜/银/金镐会检查pickaxe赛事；符合当前赛事首次胜利者标记胜利、disableDamage=true，设置500tick关闭倒计时

**条件与例外：** 不是安全区永久PVP无敌；每个重建对象ticksExisted语义按对象计；目标公告不等于所有比赛目标均有已核入口

<a id="DIFF-S-061"></a>
## DIFF-S-061 — 积分赛累积资源和首次击杀，非重复刷同种分

**系统：** 锦标赛（条件启用）

**原版背景：** 原版积分板没有这套内置锦标赛资源与首次击杀评分公式

**R196规则：** score模式维护一次鱼300、各指定生物首次击杀100..1000、采集粒铜/银/金/秘银/艾德曼每个100/200/300/500/900、矿铜/银/金/铁/秘银/艾德曼900/1800/2700/2700/4500/8100，再加当前经验

**条件与例外：** 生物击杀是bool置位，4级slime才计large slime；资源计数由实际采集调用而非仅持有背包。负经验可降低总分

<a id="DIFF-S-062"></a>
## DIFF-S-062 — wonder个人时间配额随离线世界时间补回

**系统：** 锦标赛（条件启用）

**原版背景：** 原版没有每人在线时间配额与此类用尽后的世界tick重连门槛

**R196规则：** wonder使用allotted_time，默认配置432000；在线每更新减1、0时踢出并记录tick；离线读档加(worldTime-lastTime)/3且至多配置上限。用尽后72000世界tick内拒重登

**条件与例外：** 以世界推进计时，不直接按墙钟一小时保证；指定锦标赛特权者0时回20而不被踢

<a id="DIFF-S-063"></a>
## DIFF-S-063 — 神圣砂岩金字塔成为服务器共同目标

**系统：** 锦标赛（条件启用）

**原版背景：** 原版砂岩只有普通/雕纹/平滑亚型，没有神圣砂岩金字塔赛事结算

**R196规则：** 砂岩增加metadata3神圣亚型。wonder放置后追顶并检查规定高度每层外圈均神圣砂岩且群系为沙漠，成功标完成并触发服务器结算

**条件与例外：** 当前算法只验外圈不要求填满内部；高度用配置getter；神圣砂岩破坏掉沙、不能丝采，生产放置条件见DIFF-P-089

<a id="DIFF-S-064"></a>
## DIFF-S-064 — 普通运行的创造与冒险模式入口被重定向

**系统：** 世界与服务器设置

**原版背景：** 原版EnumGameType按指定ID/名字选模式，isCreative和isAdventure分别检查对应枚举

**R196规则：** 非开发模式getByID/getByName一律SURVIVAL，isCreative要求CREATIVE且开发模式，isAdventure恒false，isSurvivalOrAdventure在非开发模式恒true

**条件与例外：** 枚举和创造相关代码仍留在包内，不能因文件存在宣称普通玩家可用；直接修改capabilities或第三方补丁不在本结论范围

<a id="DIFF-S-065"></a>
## DIFF-S-065 — 力量和虚弱从原版属性运算改为对基础攻击值的比例

**系统：** 药水

**原版背景：** 原版PotionAttackDamage重写修饰量：力量为1.3*(a+1)、operation2；虚弱为-0.5*(a+1)、operation0

**R196规则：** PotionAttackDamage不再重写修饰量，使用Potion的amount*(a+1)；注册力量+0.4、虚弱-0.4，均operation1

**条件与例外：** operation1按属性基础值参与加成，与原版最终相乘或平坦减值不同；先核对属性计算再比较具体武器伤害，不直接简写为最终伤害固定±40%

<a id="DIFF-S-066"></a>
## DIFF-S-066 — 缓慢变20%并和蛛网、自由行动统一计算

**系统：** 药水

**原版背景：** 原版缓慢注册为movementSpeed -0.15*(a+1)、operation2；蛛网的原版运动分支独立

**R196规则：** 缓慢注册改-0.2；通用速度汇总slow=-0.2*(a+1)，speed=+0.2*(a+1)，在网另减0.75；负总修正乘1-抗麻痹，最终因子钳0..4。玩家步速/空中因子与水中移动调用该计算

**条件与例外：** 属性更新对速度药水有特殊处理，避免把注册修饰与此因子重复乘；自由行动抗性见DIFF-E-102

<a id="DIFF-S-067"></a>
## DIFF-S-067 — 右键统一分派并能区分吃、放置和投掷

**系统：** 交互与操作

**原版背景：** 原版客户端按目标先交互实体/方块，再尝试手持物使用，食物与其他用途未走MITE这组显式摄入过滤

**R196规则：** 依次尝试方块激活、实体交互，然后按hasIngestionPriority决定先摄入还是先onItemRightClick；只执行首个成功动作。种子/种植食物/蘑菇块优先用途，水碗/水瓶先用途，鸡蛋按Ctrl决定优先吃或投掷。自动使用过滤仅允许摄入

**条件与例外：** 身体与容量检查仍消费canIngest；过滤在客户端和服务端共同分派；不是所有物品Ctrl都反转用途，只有具体覆盖按参数处理

<a id="DIFF-S-068"></a>
## DIFF-S-068 — 吃喝完成后有一秒客户端再摄入间隔

**系统：** 饮食

**原版背景：** 原版使用动作完成后没有MITE的ingestion_unlock_ms单独锁

**R196规则：** EAT/DRINK结束时设置ingestion_unlock_ms=当前毫秒+1000；本地客户端checkForIngestion在未到时取消这次右键摄入

**条件与例外：** 使用墙钟毫秒，非20tick统一计时；是客户端输入间隔，不能当成服务端强校验或药水效果时长

<a id="DIFF-S-069"></a>
## DIFF-S-069 — 普通运行禁用一组原版管理作弊命令

**系统：** 世界与服务器设置

**原版背景：** 原版CommandHandler依据canCommandSenderUseCommand权限执行注册命令

**R196规则：** 非开发模式额外始终拒绝time/gamemode/difficulty/defaultgamemode/toggledownfall/weather/xp/effect/enchant/gamerule/clear/give这组命令；即使permission_override也须通过!permission_always_denied。开发模式清除该禁用

**条件与例外：** 专用MITE查询命令与learn是此前分流；xp无参数可走MITE查询，不等于原版XP授予命令仍可用。不能把所有命令一概说禁用。 开发模式解除分派拒绝后，不代表原命令执行体恢复，见DIFF-S-070

<a id="DIFF-S-070"></a>
## DIFF-S-070 — 多项管理命令在开发模式也只有提示或空实现

**系统：** 命令、管理与存档

**原版背景：** time、difficulty、defaultgamemode、give、effect、enchant、gamerule、xp、tp、op的processCommand会校验参数并执行原版事务；weather能更改雨雷时间，toggledownfall切换下雨

**R196规则：** 上述十项processCommand直接返回“Command not available”通知；time的setTime/addTime为空。weather无条件抛用法异常，toggledownfall只调用报错助手不改天气。ServerCommandManager仍注册这些命令

**条件与例外：** DIFF-S-069的非开发权限拒绝是第一层；开发模式只清该拒绝，不会恢复这些已删去的实现。tp/op虽不在S-069列表中，执行体也已禁用。gamemode、clear及自定义MITE指令须分别判断，不能概括全部命令失效。defaultgamemode的setGameType helper仍有实现，但本类processCommand不调用它

<a id="DIFF-S-072"></a>
## DIFF-S-072 — 部分命令坐标范围改为当前目标世界边界

**系统：** 命令、管理与存档

**原版背景：** spawnpoint显式XZ限制为[-30000000,30000000]；playsound和spreadplayers中心使用同一固定水平范围。相对坐标及整数绝对坐标加0.5由公共解析器处理

**R196规则：** spawnpoint使用目标玩家世界的floor(min_entity_pos_xz)..floor(max_entity_pos_xz)；playsound使用目标玩家世界的min_block_xz..max_block_xz；spreadplayers先解析参与玩家，再用首个玩家世界的实体边界校验中心。World边界由provider的block_domain_radius产生：块[-R,R-1]，实体[-R,R-0.0001]

**条件与例外：** spawnpoint的Y仍0..256；playsound的Y仍不设此边界。这里只说明这三条命令的中心/输入检查，spreadplayers整套落点算法与跨维度多人后效未在本条闭合。CommandBase解析相对坐标与半格中心公式保持，范围改为实参传入，不意味着游戏取消所有坐标限制

<a id="DIFF-S-073"></a>
## DIFF-S-073 — 位置同步与脱困命令分开处理客户端和服务端

**系统：** 命令、管理与存档

**原版背景：** 原版命令分派没有syncpos、ground或pushout这三项MITE指令；通用tp命令可执行传送

**R196规则：** syncpos给当前玩家发送服务端X/眼部Y/Z，客户端只将自己位置设到该值。ground按(int)posY截断，若小数部分>.9f则加1；脚下不是空气/可通过方块时，以服务端setPositionAndUpdate放到该整数Y。pushout仅在床2格范围或开发模式设置try_push_out_of_blocks，后续服务端更新中执行一次推出再清标志

**条件与例外：** 这些分支在普通注册命令权限判断之前处理，但要求实际玩家。syncpos不改服务端权威位置；ground不搜索安全传送目的地；pushout只请求现有推出算法，不保证一定脱困。负Y时(int)向零截断，不能改成floor

<a id="DIFF-S-074"></a>
## DIFF-S-074 — 玩家NBT包含版本化校验并触发服务器异常标记

**系统：** 命令、管理与存档

**原版背景：** ServerPlayer保存/读取playerGameType，InventoryPlayer按槽读写物品；没有MITE的LMRN/nanotime和此玩家加权校验

**R196规则：** 写入LMRN=196及nanotime=calcChecksum(196)。读入若LMRN<81、校验不一致，或非开发模式缺LMRN，则setTreacheryDetected。物品校验为(itemID*stackSize + [R>80的quality.ordinal*17] + [R>120且is_artifact时531])*3；背包主栏和护甲各非空栈求和。玩家校验按序加入背包*2、生命*3、维度*5、经验*7、S*11、N*13、位置X*17/Y*19/Z*23、重生经验*29、模式ID*31，再乘657、作Integer.MAX_VALUE-abs及abs

**条件与例外：** 生命处先转float再转int，位置每一步转double相加后转int；保留Java溢出/窄化顺序。物品校验不包含damage、subtype、tag、槽序和全部玩家状态，不能称为完整存档防修改证明。开发模式仅在缺LMRN时跳过；已有错误校验仍标记。缺LMRN旧档是否被外层迁移不由此单方法保证

<a id="DIFF-S-075"></a>
## DIFF-S-075 — 校验异常后延迟停服并抑制多条保存入口

**系统：** 命令、管理与存档

**原版背景：** 原版服务器tick定期保存，停止时保存玩家和世界；没有MITE的treachery_detected状态与此倒计时

**R196规则：** 首次标记时设置treachery_detected=true，计数为400（仅原计数为0时设置）。主服务器每tick先检查计数是否为200并警告，随后递减，<=0请求停止；saveAllWorlds、saveAllPlayerData、WorldServer.saveAllChunks、世界地图和卸载区块保存等入口受此标记阻断。正常定期保存仍为900 tick，新增任一世界有scheduled block changes时跳过这一轮

**条件与例外：** 400为服务器tick计数而非墙钟保证；单人暂停时不调用父tick。不能说所有写盘都被关闭：playerLoggedOut仍直接writePlayerData，SaveHandler.writePlayerData没有此全局检查。正常停止流程跳过部分保存后清标记再flush；未运行验证关闭/异常进程时的最终文件状态

<a id="DIFF-S-077"></a>
## DIFF-S-077 — 专服白名单强制启用并支持星号，OP文件不再读写

**系统：** 命令、成就与状态持久化

**原版背景：** white-list配置决定是否启用；whitelist on/off可切换，名单按姓名匹配

**R196规则：** whiteListEnforced在管理器构造时固定为是否专服，whitelist执行体删除on/off但补全仍提示；名单含*则所有姓名通过白名单。时读文件失败后补入*并写文件。DedicatedPlayerList.loadOpsList只clear，saveOpsList为空，内容不读入也不持久保存新增OP

**条件与例外：** 白名单只是一层登录过滤，封禁/容量/赛事限制另查；已存在的空名单不会自动加入*。普通基类addOp的内存集合仍可操作，不能说所有OP权限判断均删除。名单读入trim/lowercase，专服登录也规范化姓名

<a id="DIFF-S-078"></a>
## DIFF-S-078 — 自定义命令按普通、指定账号与开发赛事账号分层

**系统：** 命令、成就与状态持久化

**原版背景：** 注册命令统一进入canCommandSenderUseCommand校验；没有MITE的账号名单及提前分流的查询、诱饵和开发事务

**R196规则：** version/versions/villages/day/mem/load/chunks/commands/skills等查询及部分玩家命令在注册权限校验之前分流。isUserPrivileged允许开发模式、赛事特殊账号或忽略大小写的Vuce/Roninpawn/ShadowKnight1234。该层允许decoy及grace切换掉线惩罚；大量改状态/清地形/刷怪命令另要求开发模式或赛事特殊账号

**条件与例外：** 指定三账号只通过外层，不能因此使用内层heal/level/clear等。赛事特殊账号由赛事启用与username镜像等于zevimrgv同时决定；一般OP不自动通过这个名单。permission_override只在末尾注册命令判断使用，不改变这些前置账号条件。hunger对选中的牲畜会直接清空food，属于普通玩家分支；查询名不保证无状态副作用

<a id="DIFF-S-079"></a>
## DIFF-S-079 — 成就树扩为62项并改换进度链

**系统：** 命令、成就与状态持久化

**原版背景：** AchievementList字面量注册27项，含buildSword；mineWood直接接openInventory，钻石/附魔主链采用原版父项

**R196规则：** 字面量注册62项，保留26个原名称、新增36个，移除buildSword；增加捡木棍→燧石刃→木材，工作台→木铲→金属粒→金属工作台等链，钻石接秘银锭，附魔接钻石并增加emeralds第二父项

**条件与例外：** 图谱父项首先用于可见/解锁提示；服务端addStatForThisWorldOnly授予成就时不校验父链。物品合成/拾取/事件的真实授予条件必须读入口，不应从成就名称推断。注册、引用完整目录不等于每条调用链已运行验证

<a id="DIFF-S-082"></a>
## DIFF-S-082 — 钻石与下界赛事有目标文案却没有直接胜利调用

**系统：** 命令、成就与状态持久化

**原版背景：** 原版没有MITE赛事枚举、目标文案或checkForTournamentWinner事务

**R196规则：** diamond/nether虽可设为当前类型、含目标与胜利文案，其拾钻石/入下界成就入口未调用该方法。wonder另由金字塔完成路径结算，score由时限路径处理

**条件与例外：** 这是对本输入可达直接调用入口的边界审计，不能把目标文案写成已启用的自动获胜规则。没有静态调用不是对反射/外部补丁的任意证明；本结论限定固定Jar，没有FML或外部注入

<a id="DIFF-S-083"></a>
## DIFF-S-083 — 穿戴与探索成就按实际代码条件判断

**系统：** 命令、成就与状态持久化

**原版背景：** 没有MITE的wearLeather/wearAllPlateArmor/wearAllAdamantiumPlateArmor/explorer/seaworthy成就

**R196规则：** 任一护甲槽皮革即可wearLeather；四槽都是ItemArmor且材质分别属于铜/银/金/铁/秘银/艾德曼/远古金属即wearAllPlateArmor，未额外判断isChainMail；四槽艾德曼即更高项。explorer要求主世界距世界出生点平方>=1e8且<4e8；seaworthy每10 tick在骑船时检测脚下dy=-4..-1、XZ各±8全部为水

**条件与例外：** 不能把plate名称解释成必需非锁链：代码此处只检查材质。探索圈为距离平方判定，使用getDistanceSqToWorldSpawnPoint(false)的水平语义；海船检测是四层17×17水材质，未检查海洋群系。其余成就触发入口见完整目录

<a id="DIFF-S-085"></a>
## DIFF-S-085 — 统计值格式接口改为long，时间显示拆成整数单位

**系统：** 命令、成就与状态持久化

**原版背景：** IStatType.format接受int；时间统计选择大于半单位的最大单一单位并用小数显示，StringUtils.ticksToElapsedTime只显示分钟:秒

**R196规则：** 格式接口和StatBase转为long。simple整数、距离km/m/cm阈值>.5和float乘.1保留；时间按630720000/1728000/72000/1200/20 tick依序整除取余，拼接非零年/日/时/分/秒，0..19 tick显示空串。StringUtils另在>=1小时时显示小时:两位分钟:两位秒

**条件与例外：** 这是统计展示差异，不把一年/日换算写成游戏世界昼夜长度。long格式化不意味着所有统计项都存long，实际StatList/玩家NBT仍按项分别byte/int/long。负值按Java除法和正数分段条件处理

<a id="DIFF-S-088"></a>
## DIFF-S-088 — 消咒瓶饮用同时清除全部药水效果

**系统：** 逐成员续查与接口边界

**原版背景：** 原版牛奶完成时清除全部药效，没有MITE诅咒登记

**R196规则：** 新增消咒瓶32tick完成，服务端先clearActivePotions再从WorldServer移除该用户名所有诅咒记录，然后走super完成消耗并产生玻璃瓶

**条件与例外：** clearActivePotions没有正负面筛选，因此有益效果同样移除；客户端不直接改世界诅咒表，后续玩家状态同步由WorldServer.checkCurses承担。其可饮用恒true不跳过玩家摄入诅咒等上游政策

<a id="DIFF-S-089"></a>
## DIFF-S-089 — 便携方块和采掘瞬时门槛加入坐标版强度计算

**系统：** 玩家两大类逐成员续查

**原版背景：** 原版持工具强度取Inventory，再按效率附魔、药水、水下和离地调整；没有此坐标版便携方块强度下限

**R196规则：** MITE空块强度0、硬度0强度1；portable方块以4*硬度为强度并作为最终下限。持物强度<1时回退无物；蛛网非有效工具*.2，无能量额外÷5，再乘等级倍率

**条件与例外：** relativeHardness空块/负硬度/强度<=0为-1、硬度0为0；硬度/强度<.0029296875截0；relativeStr对负/零/正分别0/512/倒数，getDamageVsBlock最后÷512。不把本地伤害量直接当最终破坏时间

<a id="DIFF-S-090"></a>
## DIFF-S-090 — 近战材质、液体和缴械接入Damage结果分支

**系统：** 玩家两大类逐成员续查

**原版背景：** 原版基础属性伤害加附魔，暴击与击退后以boolean attackEntityFrom确认命中；没有MITE这组银、棍锤、缴械和吸血分支

**R196规则：** raw基础属性<=0立即0；暴击、等级倍率后，银对亡灵*1.25、棍/战锤对骷髅*2，再加附魔；液体且总伤害>1改1+(d-1)*.5。服务端对EntityLiving的disarm在提交Damage之前掉持物并设40tick

**条件与例外：** 正等级近战奖励仅技能禁用或FIGHTING，负等级惩罚始终生效。onMeleeAttacked无论result是否null均调用；眩晕、吸血、追加击退、crit、thorns和武器hitEntity以result非空且负面生效为门。攻击全调用图仍unresolved，具体附魔消费者未在此宣告闭合

<a id="DIFF-S-091"></a>
## DIFF-S-091 — 床位保存床前精确位置并在脱床后请求服务端推出

**系统：** 玩家两大类逐成员续查

**原版背景：** 原版wakeUpPlayer按床附近空坐标选择并用sleeping/sleepTimer维护床状态

**R196规则：** getIntoBed在server保存床前XYZ并以Y=床+.7626和方向定位；getOutOfBed传床前Vec3偏好给BlockBed，候选匹配原块位时恢复精确XYZ，否则移候选块中心；清bed并置awake，server请求下一tick推出

**条件与例外：** 候选匹配Y使用floor(床前Y+.95)；床还在且找不到空位时回床上方，床消失则用床坐标。EntityPlayer.inBed要求bed非null且服务端仍为床，客户端只查字段。庇护/饥饿/意识推进仍见既有睡眠规则

<a id="DIFF-S-093"></a>
## DIFF-S-093 — 服务器出生保护从构造60tick改为重生回调60tick

**系统：** 玩家两大类逐成员续查

**原版背景：** 原版ServerPlayer字段initialInvulnerability初值60；伤害入口对保护期和专服PVP跌落例外作判断

**R196规则：** MITE构造initialInvulnerability=0，afterRespawn才设60，每server tick递减。保护期outOfWorld可穿过；专服且PVP开启且damageType为fall也跳过保护。玩家责任来源和责任者箭射手仍受PVP友伤门

**条件与例外：** EntityPlayer另在床上受伤先唤醒、爆炸伤害*1.5；server portal_grace_ticks>0时玩家主动近战入口早退。传送宽限不是该hurt入口的全来源免疫，也不是新登录自带60tick保护

<a id="DIFF-S-095"></a>
## DIFF-S-095 — 维度传送增加世界访问标志和末地疗龙请求

**系统：** 玩家两大类逐成员续查

**原版背景：** 原版ServerPlayer传送完成迁移并重设经验、生命和食物同步缓存；End->End分支记录征服

**R196规则：** MITE进入下界/地下世界写已访问标志；目标末地无玩家时设heal_ender_dragon=true，迁移后重置XP/health/nutrition缓存；onTransferToWorld设600tick portal_grace并发signal

**条件与例外：** heal_ender_dragon只是请求标志，本法不生成或复活龙。End->End仍移除玩家并记录征服/GameEvent；runegate和实际传送由配置管理器/NetServerHandler共同消费

<a id="DIFF-S-096"></a>
## DIFF-S-096 — 服务器区块流送增加邻区块、照明和耗时门

**系统：** 玩家两大类逐成员续查

**原版背景：** 原版每tick最多取5个loadedChunks，直接打包并发TileEntity描述包与跟踪通知

**R196规则：** MITE仅在目标及半径1/2邻区块存在时出队；不在block domain的区块出队后丢弃；启用防照明瑕疵时先checkLighting。每批最多5个，取完一个后若耗时>10ms或server load>.8即停

**条件与例外：** 剩余发送顺序仍MapChunks、TileEntity描述包、EntityTracker通知。这里只闭合该tick局部分支；邻区块定义、照明修复和完整流送时序需世界/网络域继续核对

<a id="DIFF-S-097"></a>
## DIFF-S-097 — 背包合并与存在查询区分品质、神器和标签

**系统：** 背包逐成员续查

**原版背景：** 原版hasItemStack用isItemEqual，仅ID与旧damage字段；堆叠搜索另看subtype/tag

**R196规则：** MITE真正storeItemStack忽略数量但比较独立subtype、damage、quality、artifact及tag；hasItemStack和canCompletelyMergeWithExistingItemStacks则忽略数量/tag而保留其余比较

**条件与例外：** 容量预判不核可堆叠与背包64上限，且忽略tag，不能当实际合并保证。hasItemStack(null)可与空槽匹配true；普通有效非null输入另看具体比较条件

<a id="DIFF-S-098"></a>
## DIFF-S-098 — 空背包槽直接复制整栈，显式加包或掉落入口才先拆栈

**系统：** 背包逐成员续查

**原版背景：** 原版普通stackable物品插入空槽先造数量0的栈，再按物品上限和背包64累加

**R196规则：** MITE storePartialItemStack遇空槽直接copy整个输入并返回0；已有槽合并仍限物品max与64。新增addItemStackToInventoryOrDropIt先复制输入，再按max递归拆完整栈，最后添加或掉落剩余

**条件与例外：** 直接调用addItemStackToInventory的异常超量输入可能整栈占一空槽；不能把有拆栈的包装保证推广到所有调用。该包装不修改调用方原对象数量

<a id="DIFF-S-100"></a>
## DIFF-S-100 — 护甲损伤从每件固定四分之一改为随机消耗总额度

**系统：** 背包逐成员续查

**原版背景：** 原版damageArmor把amount/4至少1，对每件ItemArmor统一整数损伤

**R196规则：** MITE int(amount)至少1作总额度；随机抽四个护甲槽，抽到ItemArmor则单件装备时用全额，多件时取1..剩余额度损伤并合并EntityDamageResult；抽空槽或非护甲也随机消耗额度

**条件与例外：** creative、无可损伤穿戴物、unblockable拒；客户端只诊断而不直接返回。ItemStack另处理耐久附魔、装备加速损耗诅咒、穿戴物防破损及酸/消化/火/岩浆例外；此条不把抽样额度当最终耐久损失

<a id="DIFF-S-101"></a>
## DIFF-S-101 — 消化与酸液可逐件损伤背包物，护甲概率乘五

**系统：** 背包逐成员续查

**原版背景：** 原版InventoryPlayer没有按DamageSource逐件抽取背包物损伤/销毁的API，只有damageArmor耐久接口

**R196规则：** takeDamage主栏每件按chance抽取；includeWorn时护甲chance*5。耐久物传scaledDamage给ItemStack；非耐久物rand*10<amount时扣1，末件清槽并移除world unique，耐受来源的容器另加包或掉落

**条件与例外：** client或creative拒；pepsin/acid核物品耐受。循环上界实时读取stackSize，破坏会缩短迭代；概率与amount不夹值。任成功对酸/消化播steam。非耐久物的其他来源没有通用isHarmedBy过滤，调用来源完整性仍须外部核查

<a id="DIFF-S-102"></a>
## DIFF-S-102 — 单件转换接口写当前槽，传入槽仅用于读取与提示

**系统：** 背包逐成员续查

**原版背景：** 原版InventoryPlayer没有此消耗一件并产生容器或残留物的统一转换API

**R196规则：** MITE convertOneItem读取传入slot_index的物品并减1，但清槽或替换写的是this.currentItem；ASM两处GETFIELD ud.c确认。产物可全合并时先清耗尽当前槽，再addOrDrop，否则直接替换当前槽

**条件与例外：** 因此记录API实际行为与潜在边界，不声称已观察到错槽。client诊断早退

<a id="DIFF-S-103"></a>
## DIFF-S-103 — 物品使用首tick向服务器询问，服务器仅回取消

**系统：** player-review-item-effects

**原版背景：** 原版EntityPlayer tick在使用倒计时0时只由服务端onItemUseFinish，未见此confirm_or_cancel信号握手

**R196规则：** MITE当前持栈与itemInUse同引用才继续；先倒计时--，0时两端各自finish；未完成且local首tick时发confirm_or_cancel。服务器仅在自身itemInUse为null时回同信号，客户端收到后stopUsingItem(false)

**条件与例外：** 服务端仍在使用时保持沉默，不发送正确认；此信号不带物品身份/倒计时。客户端摄入资格失效可stopUsingItem()；EntityPlayer基类不读取inform_server，但EntityClientPlayerMP覆写在true时发stopped_using_item，因此不能把参数忽略推广为动态调用无效果。只接受直接握手和S109已穷尽声明的finish/stop效果，不证明网络乱序整体闭合

<a id="DIFF-S-104"></a>
## DIFF-S-104 — 客户端容器槽变更先锁定，经服务器回信下一tick解锁

**系统：** 玩家tick直接链续查

**原版背景：** 原版Slot.onSlotChanged只通知inventory，Container没有新增锁槽tick握手

**R196规则：** MITE客户端非空槽变更setLocked(true)，同时container.slot_was_locked_this_tick=true；EntityPlayer.tick调Container.onUpdate发slot_locked并清flag，server回unlock_slots，client在当前openContainer标unlockNextTick，下一次容器onUpdate遍历解锁。服务端非空槽变更也直接发unlock_slots

**条件与例外：** Slot基类的canTakeStack与普通isItemValid拒绝锁定槽；Container.onUpdate先发锁信号再处理已安排解锁。握手没有窗口ID，针对接收时当前openContainer；唯一onUpdate覆写ContainerRepair先updateRepairOutput再super，修理结果/取物完整事务仍独立开放

<a id="DIFF-S-105"></a>
## DIFF-S-105 — 铁砧不再扣原版等级费用，修理受品质技能与砧硬度约束

**系统：** player-review-containers

**原版背景：** 原版铁砧累计等级费用，>=40非创造拒输出，取出需足够等级并扣除；砧按12%随机损坏阶段

**R196规则：** MITE删除费用字段/扣级，输出槽canTake只看有栈；普通Container.slotClick在铁砧输出且repair_fail_condition!=0时拒。修理按可制作品质/修理技能与金属砧硬度写失败码1/2；材料修复按物品repairCost，链甲用maxDamage*2/armorRepairCost

**条件与例外：** 品质/硬度失败仍可能显示结果，最终普通点击在Container门拒；输出槽自身canTake不核失败码/锁。组合修复只相同ID/subtype/quality/artifact且首件有损伤、第二件无附魔；耐久求和封顶，无原版12%额外耐久。取出材料修理按实际修复量给TileEntityAnvil累计damage，组合/附魔/消咒/改名不走本损伤段

<a id="DIFF-S-106"></a>
## DIFF-S-106 — 容器中键可直接丢物并区分输出槽整栈

**系统：** player-review-containers

**原版背景：** 原版中键模式3仅创造且鼠标空时复制满栈；普通丢弃主要模式4或窗口外点击

**R196规则：** MITE非创造中键button2/mode3、有效槽且有栈时先handleMiddleMouseClick：须可取，shift或精确SlotEnchantment/ContainerRepairINNER2类整栈，否则1；仅server生成无随机方向掉落

**条件与例外：** 取完槽为空或槽精确类SlotFurnace才调用pickup；精确getClass检查不自动包括子类。进入分支前仍有铁砧失败码门；不把中键取物视为所有Slot子类权限已核

<a id="DIFF-S-107"></a>
## DIFF-S-107 — 槽加入大型物品与炉子输入资格，锁定时普通放取受阻

**系统：** player-review-containers

**原版背景：** 原版Slot.isItemValid与canTakeStack基类恒true，普通构造不携带容器/大小标志

**R196规则：** MITE Slot保存container、accepts_large_items、locked；默认四参构造允许大型物。ItemBlock除火把/树苗/花/草/蘑菇/按钮/睡莲/藤蔓外算大型，门/船/床也算；非null放入先核炉输入的玩家资格与有无配方，再核未锁且大小允许

**条件与例外：** null放入先true，不受locked；canTake基类只!locked。客户端非空变槽锁定、server非空变槽回unlock；其余槽类覆写可不同。SlotRepair允许大型物；消耗槽还要求附魔书/消咒瓶/无附魔可损伤物或repairItem

<a id="DIFF-S-108"></a>
## DIFF-S-108 — 容器合并比较与快捷制作分派改变

**系统：** player-review-containers

**原版背景：** 原版容器点击/合并主要比较ID、亚型与tag，shift输出可调用transferStackInSlot；空槽合并不核Slot.isItemValid

**R196规则：** MITE Container.slotClick增加holding_shift并final；mode1对SlotCrafting不走普通transfer，改普通槽点击和其回调；空槽放入被拒记录slot_that_did_not_accept_item，普通点击尾调用slot.onSlotClicked。mergeItemStack空槽新增isItemValid，已有栈仍不核可放入/锁

**条件与例外：** 普通同栈相加比较保留quality/artifact/damage/tag；从不可放槽向鼠标合并及mergeItemStack忽略damage但保留subtype/quality/artifact/tag。merge空槽仍整栈复制、未另按slot上限拆分；这些实际边界不由槽锁握手修补

<a id="DIFF-S-109"></a>
## DIFF-S-109 — 使用完成改为服务端转换当前持物，食物覆写另施后效

**系统：** player-review-item-effects

**原版背景：** 原版完成回调返回ItemStack，EntityPlayer用返回引用或数量差替换当前槽；食物onEaten直接减栈并加foodStats，具体奶桶/药水各自返空容器

**R196规则：** MITE完成回调void，两端可走完成外壳和objectUseStats；Item基类仅server且非创造convertOneOfHeldItem，产物由虚getItemProducedOnItemUseFinish决定。ItemFood/ItemBlock/ItemBowl/ItemBucketMilk/ItemPotion/消咒瓶各自先按server门处理食品、药效、清药或消咒，再进基类转换；ItemBow完成为空，放箭在停止回调

**条件与例外：** 完整声明扫描固定13个完成声明、3个停止声明：蛋先触发吃蛋成就再调ItemFood；奶桶直接FoodStats.addFoodValue，碗奶经EntityPlayer.addFoodValue，不能合写成同一路径。ItemBlock仅可摄入才加值，红蘑菇毒200tick/混乱1200tick等级4。消咒瓶清药并WorldServer移咒，药水逐effect复制；完成效果与消耗的创造门不同，不能从不耗物推断所有后效跳过。Inventory转换当前槽并先发补货请求，server/client物理返物、散落和时序未在这里做游戏运行验证。EntityClientPlayerMP完成另设置摄入/使用延迟；其停止覆写inform_server=true会发stopped_using_item，基类虽不读参数也不能说虚调用无影响

<a id="DIFF-S-120"></a>
## DIFF-S-120 — 药水属性施加跳过玩家速度，非玩家缓慢另受自由行动缩减

**系统：** player-potion-integrated-commands

**原版背景：** 每个存在的属性实例先删除旧修饰符，再无条件应用amount×(amplifier+1)、相同UUID与operation的新修饰符

**R196规则：** 先删除旧修饰符；若实体为EntityPlayer且药水对象恰为moveSlowdown或moveSpeed，直接跳过重新添加。其他实体对名称恰potion.moveSlowdown且free_action>0的药水，乘float计算的1-free_action×0.8/总等级，再写入amount

**条件与例外：** 玩家的速度由另一条汇总路径消费，不能把这里跳过理解为速度药水无效。名称判断与前面的对象身份判断不同；修饰量未在此钳到非负或0..1。自由行动正常最大级时保留20%负修饰，异常等级仍按原式。完整运动与装备更新生命周期另行核查

<a id="DIFF-S-121"></a>
## DIFF-S-121 — 周期药水先拒绝客户端，瞬时作用保留独立入口

**系统：** player-potion-integrated-commands

**原版背景：** performEffect没有全方法客户端早返；饥饿调用原addExhaustion，饱和分支独立检查!isRemote。affectEntity以亡灵状态反转治疗伤害并按距离强度四舍五入

**R196规则：** performEffect入口onClient即return；再生仍1生命，毒改专用poison且取消留1门，凋零/治疗伤害转Damage结果事务。饥饿在服务端增加0.025f×(a+1)，饱和使用临时食品补a+1两库存。affectEntity没有新增同样的onClient门，保持(int)(scale×(4或6<<a)+0.5)，只迁移Damage封装

**条件与例外：** 不能把performEffect的端侧门推广到affectEntity。getEffectInterval为再生max(50>>a,1)、毒max(100>>a,1)、凋零max(40>>a,1)、饥饿1、其他-1；isReady检查duration%interval。Java右移/左移按低5位计数，不假定任意异常amplifier都按指数数学外推。get(id)直接数组访问，越界抛异常，空槽返回null

<a id="DIFF-S-124"></a>
## DIFF-S-124 — 命令辅助坐标包装改显式边界，补全布尔与候选列表局部等价

**系统：** player-potion-integrated-commands

**原版背景：** 三参坐标包装固定传-30000000/30000000。布尔只接受大小写精确true/1和false/0；候选按最后词忽略大小写前缀过滤、原迭代顺序

**R196规则：** 三参包装移除，新增五参包装把min/max原样传现有func_110665_a。布尔分支合流、List/Set接口转具体ArrayList以及compareTo去synthetic保持同样的返回和异常

**条件与例外：** 共同底层解析器对绝对整数加0.5、相对坐标需要非NaN基准、范围min/max都0时跳过检查。包装变更本身不改这些公式；空候选参数数组仍越界，null等原异常未新增防护。compareTo仍cast ICommand再按名称compare

<a id="DIFF-S-125"></a>
## DIFF-S-125 — 分散玩家命令先解析目标再校验中心，布局迭代算法保持

**系统：** player-potion-integrated-commands

**原版背景：** 长度>=6后先解析中心X/Z固定范围，再距离/范围/队伍开关，最后解析选择器或用户名。布局最多10000轮

**R196规则：** 先解析args2距离、args3范围、args4队伍开关和args5起目标；无目标先PlayerNotFound。再用第一个目标世界的实体边界floor值校验args0/1。聚散、边界夹回、安全地面检查、按队伍共用位置、setPositionAndUpdate与最近距离统计保持原本顺序

**条件与例外：** 多个参数同时错误时首个报错可能改变；NaN基准继续拒绝~相对中心。仅校验中心，中心±range没有在入口追加世界边界夹回。所有目标仍沿第一个目标世界求落点；同team（含null）共用位置，X仍先floor转float再+0.5，而Z使用double+0.5。不能把局部算法等价推成世界地面或传送事务等价
