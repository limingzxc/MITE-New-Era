# 世界、农业与维度规则索引

本章保留 141 条带玩家、实体、物品或世界行为意义的规则与条件。相对原版描述仅作为差异背景，真正的目标行为以 MITE 一侧和条件说明为准。仅移除研究审计和非玩法差异；源代码定位与反编译/字节码字段不属于游戏设计文档。

[返回游戏设计目录](../README.md)

<a id="DIFF-W-001"></a>
## DIFF-W-001 — 日序和昼夜

**原版背景：** 原版isDaytime用skylightSubtracted<4，月相读取worldTime

**R196规则：** MITEa=(t%24000+6000)%24000；严格5000<a<19000为白天；日序=(t+6000)/24000+1

**条件与例外：** Java整数除法；doDaylightCycle本体强制true；特殊月的N=t/24000+1是另一日桶

<a id="DIFF-W-002"></a>
## DIFF-W-002 — 月相和特殊月

**原版背景：** 原版月相=(t/24000)%8，无特殊月日期谓词

**R196规则：** MITE月相=(t/24000+1)%8；蓝月N%128=0，血月N%32=0且非蓝；丰收/月犬为对应谓词提前192000tick。亮度血.6/丰收1/蓝1.1/普通相位*.5+.75

**条件与例外：** 血/蓝月实例只主世界；夜间查询排白天；天气只把>.75的亮度向.75插值

<a id="DIFF-W-003"></a>
## DIFF-W-003 — 按日天气事件

**原版背景：** 原版雨/雷独立倒计时，雨期12000..23999，晴期12000..179999

**R196规则：** MITE主世界以创建时刻+维度*938473+日序作种子；day<2无事件；最多3轮且每轮nextInt(4)==0继续，持续6000..17999；避特殊月；血月13000tick全程风暴；间距<=6000合并

**条件与例外：** 不是血月整夜恒定雷雨；事件类型与风暴子区间另存

<a id="DIFF-W-004"></a>
## DIFF-W-004 — 群系注册和气候

**原版背景：** 原版14/15注册蘑菇岛/岸，沙漠2.0、山地.2、沙滩.8

**R196规则：** MITE不再注册14/15；沙漠1.6、山地.4、沙滩1；新增23沙漠河1.4/0、24丛林河1/.9、25沼泽河.8/.9、26地下1/0

**条件与例外：** 旧蘑菇岛类仍保留；完整两端注册表达式在JSON；温度不是摄氏度

<a id="DIFF-W-005"></a>
## DIFF-W-005 — 蘑菇岛停生与特色河流

**原版背景：** 原版全海邻域1/100转蘑菇岛，蘑菇河转岸，其他主要普通河

**R196规则：** MITE蘑菇判断两分支均原值；沙漠/丛林/沼泽河分23/24/25；冰原仍冰河，海洋保留。 沼泽/丛林内部额外河流抽样仍分别1/6、1/8，但输出改为25/24特色河流

**条件与例外：** GenLayerBiome纬度辅助函数未在getInts被调用；新增z参数透传不代表启用纬度筛选

<a id="DIFF-W-006"></a>
## DIFF-W-006 — 自然花草装饰

**原版背景：** 原版红花附加1/4，沼泽花次数-999，丛林4，无浆果灌木

**R196规则：** MITE红花沼泽1/3其他1/2并筛群系亚型；沼泽花1、丛林6；森林灌木次数2/10随机进位；平原1/400额外限高10..14大树；甘蔗装饰温度>=.3

**条件与例外：** 装饰入口种子重置=(chunkX+chunkZ*65536)+worldSeed*2^32；完整表在JSON；红棕蘑菇表面/地下抽样分离

<a id="DIFF-W-007"></a>
## DIFF-W-007 — 矿物频率与尺寸

**原版背景：** 原版泥20/32、砾10/32、煤20/16、铁20/8、金2/8、红石8/7、钻1/7、青金1/6，次数/生成器尺寸

**R196规则：** MITE主世界频率泥200砾200煤50铜40银10金20铁60秘银10虫石5红石10钻5青金5，每次先1/10才尝试；尺寸32/32/16/6/6/4/6/3/3/5/3/3。地下无泥煤，新增艾德曼5；offset非0除砾外次数*8且艾德曼再*2

**条件与例外：** 不是最终矿块数；全部两端构造/调用表达式在JSON；resource_multiplier固定1

<a id="DIFF-W-008"></a>
## DIFF-W-008 — 矿脉几何替换

**原版背景：** 原版沿线段插值椭球填目标石材

**R196规则：** MITE随机六邻递归，每节点最多16次扩展；scale反复乘(.7+.6u)直到nextInt(2)!=0，封顶4；深度增强range>16时乘1.5-relativeHeight；尺寸截断/最大32，1/2小脉额外取消或放大3

**条件与例外：** 地下砂砾要求下支撑；泥暴露天空按沙漠转沙否则草

<a id="DIFF-W-009"></a>
## DIFF-W-009 — 矿物高度分布

**原版背景：** 原版多数在注册区间均匀，青金nextInt(16)+nextInt(16)

**R196规则：** MITE范围泥32..128、砾24..128、煤16..96、铜0..128、银0..96、金0..48、铁0..64、秘银0..32、艾德曼/虫石/红石0..24、钻0..32、青金8..40；泥砾煤拒绝抽样偏高，金属等偏低；铜半数.4+.6u半数偏低，青金双float平均

**条件与例外：** 最终min+int(relative*(max-min+1))；地下通常nextInt(256)，offset非0艾德曼必取nextInt(16+offset)，其他BlockOre有.75机会走低层

<a id="DIFF-W-010"></a>
## DIFF-W-010 — 虫石高度装饰

**原版背景：** 原版山地额外7次size8虫石，群系基类只委派

**R196规则：** MITE所有主世界群系装饰后扫描16×16高度，size=max((sum-8192)/256/8,2)，尝试size-1，Y在[0,max(64,最高点))；移除山地专项但保留3..8次Y4..31绿宝石

**条件与例外：** 另有007常规虫石矿脉，两入口不是最终产量

<a id="DIFF-W-011"></a>
## DIFF-W-011 — 洞穴频率和大隧道

**原版背景：** 原版nextInt(15)门控、节点三层nextInt(40)

**R196规则：** MITE频率平原/沼泽.8、冰山1.2、峻岭1.4其他1；门控nextInt(int(15/f))，节点三层nextInt(30)再*f；最早版本>=166时Y24..32大隧道概率1/2而非1/10，Y16..40有额外放大

**条件与例外：** 正常入口recursiveGenerate；xrecursiveGenerate保留但无正常调用，不能当现算法；本轮已补节点材料、静水护沙与延期下落，见078

<a id="DIFF-W-012"></a>
## DIFF-W-012 — 峡谷降频及海洋排除

**原版背景：** 原版1/50源区块峡谷，无群系门控

**R196规则：** MITE最早版本>=139为1/100，旧存档1/50；禁海洋；seed1源块(-6,31)强制

**条件与例外：** MapGenBase同时门控源/目标块；本轮已逐分支对照局部几何并补可切沙砂岩/清沙柱077

<a id="DIFF-W-013"></a>
## DIFF-W-013 — 新增大洞网

**原版背景：** 原版提供器只调用普通洞穴/峡谷和结构

**R196规则：** MITE最早版本>=139调用洞网；非海洋、距原点>=1000时1/200候选；64×48×64；距>=1500有1/8菌丝；水/熔岩各nextInt(3)>0许可，菌丝禁液体；seed1块(-14,29)强制及固定内部种子

**条件与例外：** 候选正向3x3排邻/反向4x4查找和缓存见076；壳层/内腔/平滑/菌丝切片及稳固顶块见073..075，正常调用已确证

<a id="DIFF-W-014"></a>
## DIFF-W-014 — 湖泉抽样与菌丝保护

**原版背景：** 原版主世界独立1/4水湖、1/8熔岩候选，装饰器50水泉+20熔岩泉

**R196规则：** MITE4轮各1/6湖候选且村庄阻止，后轮降Y；Math.random()*32与Y-16选液体，低层95%熔岩、沙漠地表跳水；统一70泉，邻3×3有天然菌丝跳过；洞网菌丝/禁液体/.67随机再阻止

**条件与例外：** 泉按允许水熔岩筛选，Y加underworld_y_offset；湖用Math.random并非纯世界种子决定

<a id="DIFF-W-015"></a>
## DIFF-W-015 — 有限坐标域

**原版背景：** 原版World读取域约±30000000，提供器无MITE域检测

**R196规则：** MITE非下界R524288、下界65536；方块[-R,R-1]、实体最大R-.0001；越域提供空Chunk；符文艾德曼域min(R/2,40000)，秘银再/8

**条件与例外：** 不等于传送遗留±29999872钳制；全部越界写入和UI残余待核

<a id="DIFF-W-016"></a>
## DIFF-W-016 — 新增地下维度

**原版背景：** 原版provider只有-1/0/1

**R196规则：** MITE -2 Underworld、群系26、无自然出生/重生/天空，天体角.5；石头和低水128层源地形经Chunk路径偏移120，实际高度256；每块16次地牢Y=nextInt(32)+140

**条件与例外：** World地下offset固定120，旧offset0床岩分支不当当前唯一地形；本轮源噪声/真实256层填充/四基岩层见079/080

<a id="DIFF-W-017"></a>
## DIFF-W-017 — 地下菌丝斑点场

**原版背景：** 原版菌丝来自蘑菇岛/扩散，无ChunkPostField

**R196规则：** MITE地下创建type1、半径24、每候选区块.0625概率的post场；以当前块为中心扫描±2共5x5区块，seed=Chunk坐标哈希*hashed_type*hashed_world_seed，每块先nextInt再抽概率和两个rand(16)局部坐标。每地表柱按post整数坐标距离平方<=580筛选，重置post种子选Y=(rand(16)或rand(72))+24+120，最多向上搜索rand(5)+1次。找到空气下双层实心不透明标准块后把顶层转菌丝，标天然菌丝；再1/16试巨菇，失败放棕菇

**条件与例外：** 范围是硬阈值24²+4，没有按距离连续衰减。每post的起始Y/搜索高度固定，逐柱重置同post随机种子；装饰成功后立即进入下一post。post列表仅在中心区块变化或初次生成时重建。半径24及.0625不是最终面积率；生成空间还依赖地形。 Chunk坐标哈希为int((17*31+chunkX)*31+chunkZ)，保留Java溢出；hashed_type取Random(type)先nextInt后nextLong，世界哈希来自WorldInfoShared.random_seed_hashed

<a id="DIFF-W-018"></a>
## DIFF-W-018 — 下界地幔和资源

**原版背景：** 原版下界上下随机床岩、石英16次size13

**R196规则：** MITE底部转mantleOrCore；最早>=139加2次size8金矿metadata2，>=0加2..8次size8虫石metadata3，Y10..117；16次枯灌木及保证1次棕菇候选；保留石英16次

**条件与例外：** 公共矿脉几何已换；完整调用表达式在JSON，床岩/地幔作用另核

<a id="DIFF-W-019"></a>
## DIFF-W-019 — 矿井只在丘陵山地

**原版背景：** 原版nextDouble<可配chance默认.01，再nextInt(80)<最大块坐标绝对值

**R196规则：** MITE固定nextFloat<.005、群系canHaveMineshafts为山地丘陵列表，再原距离检查；chance字段保留但正常入口不用

**条件与例外：** 无轨洞蛛1/23、布局/网/轨/笼本地规则逐case对照相同，别当新增；新增日期火把见071，箱消费见024/025

<a id="DIFF-W-020"></a>
## DIFF-W-020 — 村庄日序和进度门槛

**原版背景：** 原版村庄网格32最小8，无60日/进度前置

**R196规则：** MITE网格40最小20；锦标赛禁；day<60禁；village_conditions<16禁，位16由制作铁镐/铁战锤完成；不是要求四种作物全部收齐

**条件与例外：** 条件是数值<16；共享进度保存和同步；已生成村庄不因此删除

<a id="DIFF-W-021"></a>
## DIFF-W-021 — 要塞默认距离16倍

**原版背景：** 原版distance32，默认3个，首环候选半径(1.25+u)*32区块

**R196规则：** MITE两个构造器32*16=512，仍3个；首环候选10240..18432方块，再112方块范围寻群系调整

**条件与例外：** 平坦参数distance可覆盖默认；不宣称新等级或Boss开门门槛

<a id="DIFF-W-022"></a>
## DIFF-W-022 — 村庄田地改死作物

**原版背景：** 原版nextInt(5)，胡萝卜/马铃薯各1，余麦

**R196规则：** MITE nextInt(6)，死胡萝卜/死薯/死洋葱各1、余3死麦；大/小田同表

**条件与例外：** 死株已注册且结构入口实际引用；不直接提供正常种子

<a id="DIFF-W-023"></a>
## DIFF-W-023 — 地牢分维度资源和刷怪池

**原版背景：** 原版单池，Skeleton1/4、Zombie1/2、Spider1/4

**R196规则：** MITE地下独立古代金属池，箱8轮；地下5/6 Longdead、1/6 LongdeadGuardian；主世界danger按Y或0..3抽，映射Zombie/Ghoul/Skeleton/Spider/Wight/DemonSpider/兜底Hellhound

**条件与例外：** 保留(int)max(1-Y/64,0)*4先转int顺序；完整池表达式在JSON；敌人行为另域

<a id="DIFF-W-024"></a>
## DIFF-W-024 — 结构箱池和箱型

**原版背景：** 原版各结构固定权重表，随机抽取写随机槽

**R196规则：** MITE多池加入材质工具/货币；沼泽小屋新增4..8轮箱；铁匠铁箱3..8轮；完整两端池、权重、数量/机会表达式在JSON

**条件与例外：** 权重不是最终掉率；部分池本身相同但消费/调用变化仍保留，不按类名算新池

<a id="DIFF-W-025"></a>
## DIFF-W-025 — 战利品过滤和唯一遗物书

**原版背景：** 原版公共箱抽取无MITE日期/签名过滤

**R196规则：** MITE每轮最多4次候选；y<48排锄/鱼竿；主世界斧锄鹤嘴锄day>=10、镐锭币>=20；锦标赛排锭粒斧镐币；遗物需day>=40及bookcase成就条件，最多10次抽1..9未签名书；成功清共享机会数组

**条件与例外：** 沙漠.1、丛林.25、图书馆.5机会有前置，不是无条件掉率；遗物占一轮且签名去重；普通物品随机耐久，随机槽可覆盖

<a id="DIFF-W-026"></a>
## DIFF-W-026 — 黑曜石门三层路由

**原版背景：** 原版普通门碰撞setInPortal，无逐门目的metadata，主世界/下界往返

**R196规则：** MITE去bit8后0=主世界、1=地下-2、2=下界-1；bit8符文门；下界门到地下；非符文底座接底床岩时主世界到地下、地下到下界，否则主世界；主世界metadata0回出生点

**条件与例外：** 底框minY<=8且底框任一格下方isBottomBlock；符文角石优先

<a id="DIFF-W-027"></a>
## DIFF-W-027 — 维度坐标换算

**原版背景：** 原版去下界除8、去主世界乘8，无地下层

**R196规则：** MITE只在维度变化时：来自-1则XZ*8，去-1则XZ/8；0与-2互传不缩放，同维度不缩放；保留±29999872钳制

**条件与例外：** 8倍不能套到地表/地下；权威换算在服务端管理器

<a id="DIFF-W-028"></a>
## DIFF-W-028 — 回程门匹配和自动造门

**原版背景：** 原版128半径找普通门，无门时16半径近点造门

**R196规则：** MITE搜索排符文门并匹配metadata；造门参考Y来自下界或地下到地表为1，其他height-1，故偏底/顶可用点；排天花床岩支撑；写回程metadata；fallback仍Y>=70且<=height-10

**条件与例外：** 按XYZ评分不是保证贴边；末地5x5平台保留；PortalPosition构造等价、只读反射getLong无正常传送消费者，不单独解释为缓存新机制。Teleporter方向/速度与全部失效边界仍待核

<a id="DIFF-W-029"></a>
## DIFF-W-029 — 符文门地址及落点

**原版背景：** 原版无四角符文地址或同维度符文传送

**R196规则：** MITE四角同秘银或同艾德曼；四metadata移位0/4/8/12成种子；0地址(0,0)，其他Random(seed)在材料域正方形抽XZ；艾德曼排R/2内，最多4次避海洋；预载3×3区块

**条件与例外：** 下界向上找双格避熔岩，地下254向下安全支撑，地表256向下；失败清64/65返64；仅服务端无骑乘玩家；入口不消耗角石

<a id="DIFF-W-030"></a>
## DIFF-W-030 — 末地入口保留与无人末地治疗标志

**原版背景：** 原版服务端无骑乘撞末地门直接travelToDimension(1)，末地再次去1触发胜利离场；bossDefeated限制已有

**R196规则：** MITE保留即时入口/胜利离场；无其他玩家的末地入场新增heal_ender_dragon=true；新增地下/下界访问进度记录

**条件与例外：** 不当新增等级/Boss开门前置；治疗执行和龙奖励由实体领域另核；门框碰撞重写不等于开门条件改变

<a id="DIFF-W-031"></a>
## DIFF-W-031 — 作物气候、光照与群植

**原版背景：** 原版光>=9、3×3耕地加成与交叉减半，无气候倍率

**R196规则：** MITE适温.8..1.2，偏离每差1衰减到0；全局*.25；生长光恰15；干土rate0；粪肥*1.5；四邻同种0个*.5，1个无延伸*.75、有延伸或>1个*1；最终nextInt(int(25/rate)+1)==0

**条件与例外：** 原3×3加成与交叉减半先保留；邻格湿润判断仍metadata>0含肥位；新基类实际由作物/瓜茎继承

<a id="DIFF-W-032"></a>
## DIFF-W-032 — 耕地干湿和雪冰供水

**原版背景：** 原版水/雨直接湿度7，否则每更新减1，干且无作物变土

**R196规则：** MITE水仍±4/y..y+1，新增±1同/上层雪雪块冰供水；雨每次+1；无水仅rand<max(温度-.15-高湿*.5,0)才干1；干且上方空、附近无作物/茎才变土

**条件与例外：** 高湿rainfall>.85；chance不封顶；湿度低3位、肥位8分开

<a id="DIFF-W-033"></a>
## DIFF-W-033 — 病害和血月感染

**原版背景：** 原版作物metadata0..7，无病害位

**R196规则：** MITEbit8病害；p=.0005*max((1-deltaT)*(高湿1.5或1),0)*(1-light/16)，deltaT相对1..1.2；薯概率翻倍；病株1/64死，否则半数试±1三维感染活作物

**条件与例外：** 血月夜另.25且要求非专用服，无上方标准不透明体或室外；不能套到专用服

<a id="DIFF-W-034"></a>
## DIFF-W-034 — 旱死和独立死株

**原版背景：** 原版缺水无死作物独立方块

**R196规则：** MITErate0且无邻水5%旱死：成熟按旱掉后移除、未熟换死株保低3位；病死成熟成长-1；死株无随机tick、不施肥、掉落0

**条件与例外：** 235..238注册且作物/村庄调用证实；非法metadata分支不当生存机制

<a id="DIFF-W-035"></a>
## DIFF-W-035 — 土壤粪肥与骨粉治疗

**原版背景：** 原版骨粉作物+2..5至7

**R196规则：** MITE作物dyePowder仅治病；粪肥土壤bit8并查菌丝条件，成功成长1/256消耗肥位；碗/瓶灌1格至7，桶灌3×3耕地；下界水蒸发；瓜茎骨粉保留+2..5但需活、未熟、rate>0

**条件与例外：** 返回true不直接代表物品消耗数量；容器回收看物品入口

<a id="DIFF-W-036"></a>
## DIFF-W-036 — 收获与洋葱毒薯

**原版背景：** 原版成熟麦另抽种子，胡萝卜/薯沿旧额外掉落抽样

**R196规则：** MITE熟麦基础1，胡萝卜/薯/新洋葱2或25%为3；无额外麦种子抽样；成长0返1种，1..6通常0，病株通常0；薯病株/中途收获改毒薯。有效工具harvesting分数*.5加到掉落chance

**条件与例外：** 只玩家/旱/雪/自掉原因入口掉；成熟自掉排除；新洋葱234已注册

<a id="DIFF-W-037"></a>
## DIFF-W-037 — 瓜茎结果减速和死亡

**原版背景：** 原版光>=9，通过生长随机即成熟结果，无死位

**R196规则：** MITE光>=15；南瓜适温.6..1、西瓜1..1.4且高湿*1.2，公共*.25等；成熟主随机通过再半数取消；结果成功10%死位8，旱死5%

**条件与例外：** 四邻已有同果仍阻；死茎停止；粪肥消耗1/256；种子掉落完整消费残余待核

<a id="DIFF-W-038"></a>
## DIFF-W-038 — 树苗变慢并需气候

**原版背景：** 原版光>=9时1/7标记/长树，无群系门槛

**R196规则：** MITE1/28；需hasRainfall；橡温>=.4、桦>=.5、丛林仅丛林/丘陵/河；云杉仅降水门槛；仍bit8两步

**条件与例外：** hasRainfall需enableRain且rainfall>0；玩家树苗与自然树入口分开

<a id="DIFF-W-039"></a>
## DIFF-W-039 — 叶掉枝果和破叶表

**原版背景：** 原版树苗通常1/20、丛林另率、橡叶苹果并fortune修分母

**R196规则：** MITE放置bit4叶掉0；沼泽先半数取消；顺序1%苗、失败5%枝、失败橡叶.5%苹果或丛林橙子、丛林叶.5%香蕉；自然叶新增随机主动落枝果

**条件与例外：** 主动需chance_in_100及nextInt(500)==0，快进再chance_in_32；公共chance修正不能省

<a id="DIFF-W-040"></a>
## DIFF-W-040 — 蓝莓灌木再生采摘

**原版背景：** 原版无蓝莓灌木

**R196规则：** MITE注册249，森林/丘陵且见天可放；自然簇64候选并满果；右击蓝莓后果龄归0；rate=.1*温度修正*.25，光15；骨粉+1..2果龄

**条件与例外：** 非创造放置归0；世界入口BiomeDecorator实际调用，新类不是仅存在

<a id="DIFF-W-041"></a>
## DIFF-W-041 — 可可需自然叶冠

**原版背景：** 原版可可1/5成长、附着丛林木，无自然叶冠检查

**R196规则：** MITE1/40成长；上方必须可可或未放置丛林叶，且向上1..3格必须有未放置丛林叶；仍附木metadata3

**条件与例外：** 上方可可不代替1..3叶冠条件；掉落chance1.5不当固定1.5个豆

<a id="DIFF-W-042"></a>
## DIFF-W-042 — 甘蔗温光约束

**原版背景：** 原版顶空计龄至15长高、最多3，无温光门槛

**R196规则：** MITE先rand<=temperature-.2，再20%通过，需本格光15；顶部canOccurAt见天；到16长高归0；仍底邻水最多3

**条件与例外：** 温度<=.2常规不长；随机更新不换算每分钟

<a id="DIFF-W-043"></a>
## DIFF-W-043 — 仙人掌限沙漠和坐标高度

**原版背景：** 原版顶部每更新计龄，固定3高

**R196规则：** MITE顶部先50%衰减killcount返回，再90%取消；通过后非沙漠自掉移除；最大高度RNG.int_3[坐标索引]+1，计龄15长高；另沙下击杀计数

**条件与例外：** 完整碰撞/击杀计数伤害及装备交互仍待核

<a id="DIFF-W-044"></a>
## DIFF-W-044 — 红棕蘑菇环境与粪肥

**原版背景：** 原版通常1/25扩散、暗<13或菌丝可留，骨粉直接试巨菇

**R196规则：** MITE metadata0..3成长；棕偏室内/光<=13、红偏室外；巨菇施肥用粪肥；可把合格湿肥耕地/泥草转菌丝

**条件与例外：** 红棕扩散/成熟和完整施肥仍待审；巨菇默认种类、空间预检与几何已逐分支补核087

<a id="DIFF-W-045"></a>
## DIFF-W-045 — 菌丝阴暗生态

**原版背景：** 原版低光遮挡变泥，光>=9向邻泥扩散

**R196规则：** MITE上覆水转泥；75%更新取消；光>13或室外时白天且无有效雨或冰冻转泥；暗处1/256且附近蘑菇<=2可长棕菇；扩散泥/草/耕地，需光<=13、合法、非室外、无液体

**条件与例外：** 完整农业施肥转菌丝条件残余待核；天然菌丝抑制泉另见014

<a id="DIFF-W-046"></a>
## DIFF-W-046 — 多花亚型与花盆

**原版背景：** 原版红花玫瑰单种，花盆旧固定metadata

**R196规则：** MITE红花0/1/2/5/7/8=rose/orchid/allium/tulip/dahlia/daisy；按群系筛候选；新248花盆放非玫瑰有效亚型，0和玫瑰仍旧盆；替换先出旧植物再消耗1新植物

**条件与例外：** null槽不是可取得花；注册/生成/交互证据齐；完整类型表在JSON

<a id="DIFF-W-047"></a>
## DIFF-W-047 — 雪冰温度融化与覆盖门槛

**原版背景：** 原版主要方块光超过阈值融化

**R196规则：** MITE非冰冻或超原光阈值可融，但上方雪/雪块/冰阻止；雪1..8层逐层减、最后移除；冰melt转水

**条件与例外：** canMelt不是降雨门槛；全部碰撞/掉落形态重写仍需核

<a id="DIFF-W-048"></a>
## DIFF-W-048 — 牲畜踩草和草籽

**原版背景：** 原版草地无踩计数；高草1/8种子且fortune加数量

**R196规则：** MITE草metadata0..15踩数，effect=clamp((n-3)*.05,0,.5)，牛*2，>=.2以effect*2踩上方植物；高草仅玩家采普通草亚型chance.2掉1种，蕨不走此路

**条件与例外：** 草恢复/蚯蚓工具fortune/骨粉花草残余待核；所有随机移除不都给种子

<a id="DIFF-W-049"></a>
## DIFF-W-049 — 植物公共合法性与踩踏

**原版背景：** 原版BlockFlower基础土壤/光检查，各植物各写邻居处理

**R196规则：** MITE新增BlockPlant光区间/天光豁免/合法支撑/onTrampledBy；作物瓜茎浆果实际继承GrowingPlant，失支撑和踩踏走不同BlockBreakInfo原因

**条件与例外：** 接口新增本身不是新植物种；每个子类仍有重写，默认条件不可替代子类

<a id="DIFF-W-051"></a>
## DIFF-W-051 — 沙洲替换清理上方失支撑植物

**原版背景：** 原版WorldGenSand替换泥草为沙后不主动检查上方植物

**R196规则：** MITE每次替换后读上方块并调用isLegalOn，不合法则setBlockToAir(...,2)

**条件与例外：** 这是世界生成清理而非玩家收获掉落入口；沙洲椭圆范围和原随机半径保留

<a id="DIFF-W-052"></a>
## DIFF-W-052 — 神庙小屋布点稀疏

**原版背景：** 原版MapGenScatteredFeature间隔32、最小8，允许沙漠/丘陵/丛林/丘陵/沼泽

**R196规则：** MITE默认最大40、最小20，候选格随机范围由24改20；仍相同群系和坐标种子常数14357617；小屋结构新增箱见024

**条件与例外：** distance参数可覆盖最大间距；地图种子随机状态与其他结构分别保留，不直接将格距比当最终数量比

<a id="DIFF-W-054"></a>
## DIFF-W-054 — 花亚型群系约束

**原版背景：** 原版单红花无亚型气候筛选

**R196规则：** MITE亚型2仅沼泽，沼泽排其他；亚型1需温度>平原.8；5/7需>=森林丘陵.7；丛林禁8；亚型2簇8次，平原/丛林其他64次，其他16次

**条件与例外：** 候选只从非null types抽；完整表006/046

<a id="DIFF-W-055"></a>
## DIFF-W-055 — 奖励箱与命令入口关闭

**原版背景：** 原版enableBonusChest置true，enableCommands置true，areCommandsAllowed读标志

**R196规则：** MITEenableBonusChest强制false，enableCommands不再赋true，areCommandsAllowed直接inDevMode；构造新增技能开关并从WorldInfo复制

**条件与例外：** 保留WorldGeneratorBonusChest类及其生成实现不能证明普通建世界可选奖励箱；外部加载器/开发模式另算

<a id="DIFF-W-056"></a>
## DIFF-W-056 — 瓜果与木头爆炸掉落

**原版背景：** 原版西瓜普通基础3+nextInt(5)瓜片并fortune追加封顶9；南瓜/木头沿普通方块掉落

**R196规则：** MITE西瓜普通4瓜片、爆炸1西瓜种；南瓜爆炸1南瓜种；木头爆炸走1根树枝chance参数1.5

**条件与例外：** chance参数由公共掉落器消费，不当固定1.5根；其他收获上下文由BlockBreakInfo控制

<a id="DIFF-W-057"></a>
## DIFF-W-057 — 服务端世界勘测图

**原版背景：** 原版WorldServer无WorldMap服务端导出/勘测子系统；物品地图沿原MapData更新

**R196规则：** MITE主世界且server-side mapping启用时创建WorldMap，逐步落盘；addSurvey采块ID/metadata/液体深度/高度/群系位；每调用最多1024像素；done_by_map不按圆边界筛，普通探测有半径和外缘棋盘稀疏

**条件与例外：** 新增类由WorldServer.tick和ItemMap调用证实；这是勘测/输出系统，不是地形生成器；默认大小和外部开关由服务器配置决定；旧XXXXXXXXXXXXXXXX方法不当实际入口

<a id="DIFF-W-058"></a>
## DIFF-W-058 — 普通树冠角落缺口移除

**原版背景：** 原版abs(dx)==r且abs(dz)==r时按随机或顶层条件跳过角叶

**R196规则：** MITE条件改成dx==r且-dx==r且dz==r且-dz==r，r>0时不成立，正常树冠角落不再走随机缺口分支

**条件与例外：** 白桦WorldGenForest仍保留abs角落，不套用

<a id="DIFF-W-059"></a>
## DIFF-W-059 — 自然刷怪调度分层与蓝月补充动物

**原版背景：** WorldServer每tick调用findChunksForSpawning；怪物/环境/水生类别按全局开关尝试，animal另受worldTotalTime%400==0控制

**R196规则：** WorldServer改调performRandomLivingEntitySpawning：Y<60与Y>=60怪物每tick独立按.10*m和.17*m抽样；环境/水生只在timeOfDay%400==0尝试；普通动物只在蓝月夜每400tick尝试，score锦标赛也可。m非主世界固定.25；主世界临时减半/翻倍/停生计数分别随机触发

**条件与例外：** 无玩家或CommandHandler.spawning_disabled立即返回。减半计数现存时每tick减1乘.5，否则1/24000设1..4000；翻倍类似设0..1999；停生类似设rand(2000)+rand(2000)。三个计数可重叠；血月或当前雷暴把m<1提升回1，非主世界在这些计数前已返回.25。动物的蓝月入口不再次读取spawnPeacefulMobs；最终仍有容量与地点检查。 临时计数抽样使用本Spawner私有new Random而非world.rand；敌对两层尝试使用Math.random。锦标赛动物入口还受arena内坐标检查

<a id="DIFF-W-060"></a>
## DIFF-W-060 — 玩家局部密度与要塞接近度限制刷怪区块

**原版背景：** 所有世界玩家周围半径8区块纳入同一候选表，外围只计数不出生；无玩家局部IMob密度门控

**R196规则：** 仍使用17x17候选表，但ghost、Zevimrgv锦标赛、死亡或health<=0玩家跳过。敌对候选还检查玩家32x8x32扩展框IMob数；主世界限值先int(8*(1+(64-footY)/32))并至少8，夜间血月最低12/满月最低10；非主世界基数8。再int(d+d*要塞接近度)，已有数量>d才跳过该玩家

**条件与例外：** 此条件只阻该玩家贡献候选块，其他玩家仍可贡献。要塞接近度=max(1-当前位置到最近要塞XZ距离/出生点到该要塞XZ距离,0)，后者<2000或无要塞时0；容量计数包含外缘块，实际生成跳外缘

<a id="DIFF-W-061"></a>
## DIFF-W-061 — 自然敌对容量拆为地下与地表两池

**原版背景：** 各类别用countEntities(class)>名义上限*候选块数/256跳过，无Y60两池

**R196规则：** 敌对按已加载IMob的方块Y<60与>=60分池计数，>=容量即拒绝；名义50*候选块数/256，地下池再*2。地下尝试首抽Y>=60会重抽一次，再不合高度则跳过；地表池拒Y<60

**条件与例外：** 名义常量50见实体DIFF-E-059；两池不是全世界固定100和50上限；新生成会在每块重新检查该池数量。环境/动物/水生改用>=容量；允许动物生成的锦标赛动物池*2。非主世界也沿Y60分类。 随机Y抽样上界从topFilledSegment+15改为+16（nextInt上界不含）；不是提高实际世界高度

<a id="DIFF-W-062"></a>
## DIFF-W-062 — 自然敌对近距黑暗、月相与室外筛选

**原版背景：** 自然出生距任意最近玩家24格之外、距世界出生点至少24格；无MITE蓝月天空亮度和室外月相删选

**R196规则：** 主世界/地下在24格内有活玩家且脚部及上方方块总光均0时，玩家排斥半径降至8；否则24。恶魂另需48格内无玩家。主世界蓝月夜眼部天空亮度>0直接拒绝。白天室外亡灵取消该区块；夜间室外保留候选的随机门为蓝月1/54、血月1/2、满月1/3、新月1/6、其余1/4

**条件与例外：** 世界出生点24格限制仍在；近距放宽要求both blockLightValue==0，与实体自身亮度判定DIFF-E-005叠加。夜间筛掉会continue到下一块，不能把分母当最终刷怪率。 候选中心48格内无活玩家时另半数跳过；主世界y==63且下方ice另有3/4跳过。最近玩家查询始终排ghost/Zevimrgv，must_be_alive=false时不额外排死人

<a id="DIFF-W-063"></a>
## DIFF-W-063 — 出生点改为真实表面高度并排除菌丝

**原版背景：** 非水生需脚下solidTop且非基岩，脚部非正常立方/非液体，上方也不能正常立方；水生需本格/下格液体、上格不正常立方

**R196规则：** 先拒y<1、标准实心整块和熔岩；水生要求本格water，实际落点查询还需下格water；环境类要求air。其他类可站在当前或下格实心/雪/荷叶的实际maxY+.005；落点实际查询再检查支撑：禁bedrock、mantleOrCore、mycelium和巨菇块，动物只准grass，其余可雪/荷叶/半砖/楼梯/顶面平实块

**条件与例外：** 不带resulting_y_pos的预检查可返回true，但实际生成带数组后会再筛支撑，因此不能把预检查当最终可刷。本函数不再统一查头部，上层实体getCanSpawnHere和初始生成的身高检查仍会拒窒息/碰撞；不是所有半砖都保证能刷

<a id="DIFF-W-064"></a>
## DIFF-W-064 — 新生区块动物限额、马狼减抽与初始水生

**原版背景：** 初始区块生成只对animal池抽组，无马/狼额外取消或每块animals_spawned计数

**R196规则：** 主世界populate分别调用animal和aquatic。抽到马80%取消整组、狼50%取消；除Hellhound外按EntityAnimal祖先识别动物，每次通过地点检查后若chunk.animals_spawned>=4则跳过，否则先递增再反射创建/检查头部，因此这是尝试累计上限。水深>3时水生尝试随机内部水层，成功水生refreshDespawnCounter(-9600)

**条件与例外：** 4不是最终一定4只；计数在实例构造失败/头部受阻前已增加。动物组权重和大小仍先从群系表抽；泛型生物实体自身生效条件不在该初始路径重复调用

<a id="DIFF-W-065"></a>
## DIFF-W-065 — 群系生物权重、组大小与维度生态表

**原版背景：** 基类羊12/猪10/鸡10/牛8且均4只组，普通敌对多权10；环境仅蝙蝠。下界岩浆怪权1，末地仅末影人；森林/针叶狼4只组

**R196规则：** 基类牲畜全权10单只组；普通敌对权重放大并新增腐尸/亡魂/地元素/软泥/蜘蛛等；环境增加吸血蝙蝠与Nightwing。森林狼10(1..3)，针叶再恐狼5(1..3)，雪地狼4/恐狼1。丛林豹猫从monster移animal权10且单只、额外黑寡妇权10；平原马组2..6降1..2；沼泽附加史莱姆权1升10。下界恶魂50(1..2)、猪人100(1..4)、岩浆怪10(4)、地元素40(1)；末地末影100(4)、地元素20(1..4)。地下从继承表移除Skeleton/Zombie/Ghoul/Revenant/BoneLord，加洞蛛40(1..2)、Longdead40(1..2)、AncientBoneLord5(1)

**条件与例外：** 完整两端SpawnListEntry、clear和移除表达式已附expression_tables。权重需同一池总权分母及后续getSuitableCreature/实体资格共同消费，不是最终百分比；下界堡垒原四种权重同时*10，分布比例不变，不能据此说堡垒烈焰人比例提高

<a id="DIFF-W-066"></a>
## DIFF-W-066 — 自然候选按深度、血月、岩层与树冠再筛选

**原版背景：** spawnRandomCreature从提供器池一次WeightedRandom选择，不按MITE新怪表作16次条件重抽

**R196规则：** getSuitableCreature最多16次加权候选；主世界Ghoul允许Y<=56、Wight/VampireBat<=48、Revenant<=44、InvisibleStalker/EarthElemental/Blob<=40、Ooze/Nightwing/BoneLord/DemonSpider/PhaseSpider/Hellhound/Shadow<=32、Pudding<=24。血月夜放行Ghoul/Revenant/BoneLord/VampireBat/Nightwing地表；Wight还需冰冻群系，Shadow还需沙漠。Jelly/Blob需上有stone，Ooze/Pudding还需脚下stone；Slime上有stone则拒

**条件与例外：** check_depth只主世界，岩层条件在其他维度仍检查。Creeper室外夜间有天空时3/4拒，rand(40)>=y且再50%换InfernalCreeper；Spider有天空且室外1/4拒；WoodSpider需见天或上有叶/木，且5x2邻木及y+5附近5x5叶；BlackWidow半数拒；附近48格每只Ghast独立80%将候选置null。池中可选不保证最终成功

<a id="DIFF-W-067"></a>
## DIFF-W-067 — 自然生成替身、蝙蝠悬挂与宽体试位

**原版背景：** 候选类直接构造，在一次中心位置执行getCanSpawnHere，无生成前替身或主动搜天花板悬挂

**R196规则：** 地下VampireBat有1/6换GiantVampireBat，任意维度Longdead有1/6换LongdeadGuardian。每次敌对/和平生成调用先随机决定是否帮助蝙蝠向上1..15格找首个非空气且能悬挂块，成功设脚Y=天花Y-height-.01并标记初次悬挂。敌对宽度>=1中心失败后额外试X±.5、Z±.5；主世界PhaseSpider组的每轮尝试上限改64

**条件与例外：** 替身仍走最终实体生成资格与容量；初始世界生成路径不调用替身助手。宽体最终偏移会影响实际实体位置，后续原pos变量的室外检测仍按代码中心。和平候选为VampireBat时1/4把组轮尝试上限由4改4..8，不是必生成该数

<a id="DIFF-W-068"></a>
## DIFF-W-068 — 村庄路面砾石封闭资源抽取

**原版背景：** 村庄道路按群系替换得到砾石或砂岩，统一metadata0

**R196规则：** 道路仍沿地表铺同样方块，但得到gravel时写metadata1，其他方块写0；MITE BlockGravel对metadata1直接走普通自掉，跳过金属粒/燧石等玩家采集抽样。 ComponentVillage.getBiomeSpecificBlockMetadata还把任何原输入gravel置metadata1，所以井边砾石也走该免资源抽样

**条件与例外：** 沙漠替换砂岩不写1；不是道路都变下界砾石，后者是metadata2。普通砾石资源表由生产域负责，本条仅确认结构生成与免抽样连接

<a id="DIFF-W-069"></a>
## DIFF-W-069 — 结构火把按朝向与可用默认元数据放置

**原版背景：** 村庄灯柱四火把以metadata0放在四个原位置；要塞直廊10%火把也传metadata0给随机放置器

**R196规则：** 村庄灯柱同四位置改用coordBaseMode旋转后的显式metadata2/4/1/3；要塞直廊仍每位置10%，改默认元数据放置；公共帮助器通过block.getDefaultMetadata求合法元数据，失败返回false而不写块。 同类朝向处理还见村庄大厅/花园屋/教堂/大屋及要塞交叉房/图书馆/交叉大厅，完整两端火把调用列在expression_tables

**条件与例外：** 已对照村庄/要塞所列构件的全部本地布局：原位置/概率保持，元数据改委派。旋转实际值由World/Block消费；新加火把另见沙漠神庙086，不与本条混同

<a id="DIFF-W-070"></a>
## DIFF-W-070 — 自然南瓜提前抽朝向并用发生合法性

**原版背景：** 每簇64次候选先抽XYZ，地点满足air/grass/canPlaceBlockAt后才抽rand(4)朝向

**R196规则：** 仍64次及同XYZ偏移，每个候选无论地点成功都先抽rand(4)，再用canOccurAt(...,metadata)筛选

**条件与例外：** 这是随机流消费与放置合法性入口差异；未证明南瓜数量单调增减，不把canPlaceBlockAt签名替换本身当独立玩法。即使所有合法性布尔相同，失败地点多抽随机值也会改变同世界种子后续候选位置

<a id="DIFF-W-071"></a>
## DIFF-W-071 — 矿井火把延迟至第10日而保留随机流

**原版背景：** 矿井各支撑段两处火把均固定5%随机摆放，不查世界日期

**R196规则：** 只有getDayOfWorld()>=10才在原两处各5%按默认元数据尝试火把；第10日前仍消费两次nextFloat以保持后续随机流位置，跳过火把放置

**条件与例外：** 段内蜘蛛网四处10%/四处5%、蜘蛛走廊60%填网、铁轨70%、无轨洞蛛候选1/23均两端相同；箱矿车入口已由024覆盖。只影响新生成/本次addComponentParts，既有结构不按日期自动补火把

<a id="DIFF-W-072"></a>
## DIFF-W-072 — 村庄建筑停止自动生成村民

**原版背景：** spawnVillagers在建筑包围盒内按villagersSpawned计数，构造指定职业EntityVillager并spawnEntityInWorld

**R196规则：** 同签名spawnVillagers方法体为空；各建筑仍调用它，但不创建、不定位、不添加村民，也不增加计数

**条件与例外：** 只证明建筑生成入口停止自带村民，不等于所有村民实体/治疗僵尸村民/外部来源被删除；职业选择函数保留不能证明建筑实际带村民

<a id="DIFF-W-073"></a>
## DIFF-W-073 — 洞网壳层与开挖生长

**原版背景：** 主世界只有普通洞穴/峡谷，未调用细胞洞网

**R196规则：** 64x48x64细胞以0为空气/1为墙。壳先全墙，x/z16..47且距中心XZ平方<=256的柱内挖空，抬底时Y24..31否则16..31；菌丝必抬底，其他半数。然后32轮：复制旧细胞，对内部每旧空气随机挖六邻1格，再平滑0..2轮存wall_mask

**条件与例外：** 正常大小索引x+(z<<6)+(y<<12)。优化开挖默认true，按x/z/y顺序每旧空气抽rand(6)，与备用实现相同。外壳随后限制内腔；完整公式附表

<a id="DIFF-W-074"></a>
## DIFF-W-074 — 洞网内腔偏置、27邻平滑和边界修补

**原版背景：** 原版洞穴沿隧道椭球雕刻，无细胞内腔与27邻多数规则

**R196规则：** 内腔先全墙再50%空气；非legacy可独立半数重写<=半体积角贴子块为空气.51/.49偏置。菌丝洞可半数降顶，并将下半部空气偏置设.51..52；普通洞半数再.48偏置，80%随机升底/降顶，余分支半数下半偏置。每轮平滑复制旧值，内部27格含中心墙数<14变空气，否则留墙值（原空气变1）；边界保留。wall_mask非零覆盖后再平滑，最后补六面单层凹洞

**条件与例外：** 升底/降顶厚rand(25)、新区域空气.47。平滑分配三路等概率：a=2,b=8..64,c=0；或a=rand(3),T=8..64,b=rand(T+1),c=T-b，a+c<2时b-=2/c+=2（b可负不执行）；或a=b=0,c=8..64。依次壳a/内腔b/mask后c。子块各边rand(尺寸)+1直到体积<=.5，各轴贴哪端独立随机

<a id="DIFF-W-075"></a>
## DIFF-W-075 — 洞网区块写入、菌丝底坪与稳固顶块

**原版背景：** 原版无洞网切片和菌丝底坪步骤

**R196规则：** 洞网空气落世界Y=cellY+8（8..55），墙细胞保留原地形。菌丝洞找整个网络最低空气h，在cellY=max(h,1)..min(h+6,47)-1中，空气下邻细胞墙时，把当前格依实际上方是否空气写菌丝/石头，再强制下格stone。每柱只对最高洞网空气上方检查一次：若BlockFalling，上上方静水转clay，否则sand转sandstone、其他下落块转stone

**条件与例外：** 不是所有洞网地面铺菌丝。apply(World,x,y,z)另重载把0/1整块写世界，入口为CommandHandler开发命令；正常MapGen调用byte[]重载。巨菇属于后续装饰

<a id="DIFF-W-076"></a>
## DIFF-W-076 — 洞网排邻、缓存与特殊旧种子

**原版背景：** 原版无洞网起点、缓存或legacy种子

**R196规则：** 当前块按X=chunkX-3..chunkX、Z=chunkZ-3..chunkZ返回首个起点。距原点>=1000且1/200候选后，递归排其正X+1..3且正Z+1..3的3x3方阵其他起点；方阵任一块群系禁止也拒。缓存按Chunk哈希并另比坐标，碰撞重建

**条件与例外：** 不是7x7/圆形排斥。seed1块(-14,29)通过群系门后强制种子2617667064333438329；Stub强制菌丝与legacy2375913967323326907。legacy先消费rand(200)、rand(2)、nextLong；正常先nextInt。最早>=139才调用。递归检查暂换this.rand；早返回没有finally恢复，记录实际顺序，不假定无状态独立抽样

<a id="DIFF-W-077"></a>
## DIFF-W-077 — 峡谷可切沙砂岩并清除悬空沙柱

**原版背景：** 只切stone/dirt/grass；Y<10流动熔岩否则空气，无删沙柱

**R196规则：** 可雕刻再加sand/sandstone；游走/形状/水阻/高度裁剪及Y<10熔岩保持。Y>=10挖空后，草面下泥先恢复群系topBlock，否则上格为sand时向上清连续沙柱

**条件与例外：** 清沙仅else-if，不在恢复草面时执行；不删砂岩柱，也不生成下落实体。频率/海洋/seed另见012；其余局部几何数值逐分支保持

<a id="DIFF-W-078"></a>
## DIFF-W-078 — 洞穴保护水托沙与延迟沙柱下落

**原版背景：** 洞节点只切stone/dirt/grass，非底部直接空气，无pending_sand_falls

**R196规则：** 可切sand/sandstone，Y<10仍熔岩。Y>=10先扫描上方沙柱，顶为静水则中断本柱余下雕刻；否则当前sand本身不清，其他块挖空。草面恢复条件未中且上格沙时记录XZ首个落沙起点，向下至Y48找沙下空气并写world.pending_sand_falls。最早>=189构造Chunk前将连续沙柱穿空气/蛛网下落并清原上部；旧版交Chunk延迟执行

**条件与例外：** ASM已核实entry.getValue先读Y再算index；游走与分叉形状常量保持，频率/放大见011

<a id="DIFF-W-079"></a>
## DIFF-W-079 — 地下基础噪声与128层源体积

**原版背景：** 原版没有地下维度；下界噪声填netherrack及低层lava

**R196规则：** 地下用5x17x5噪声网格按4x8x4插值填128层：密度>0 stone，否则Y<24静水，其余空气。主噪声16/16/8 octave，XZ684.412/Y2053.236；第三场/10转混合系数，混两主场/512后减cos(y*pi*6/17)*2垂直偏置，两端4格另减立方*10，顶部3层插值至-10

**条件与例外：** 额外10/16 octave场虽采样并算中间值，最终未进入密度；offset120时replaceBlocksForBiome立即返回，源体积由Chunk移到Y120..247。netherCaveGenerator字段虽实例化但provideChunk不调用。完整公式附表

<a id="DIFF-W-080"></a>
## DIFF-W-080 — 地下256层填充与四组基岩层

**原版背景：** Chunk从源byte数组按同Y写存储，无地下偏移或额外岩层

**R196规则：** offset120时源Y0..127映到120..247，实际0..119和248..255默认stone。每XZ用hashedSeed*ChunkHash取n=1..3，Y<n为mantleOrCore、Y>255-n为bedrock。其余以Y3/32/72/96四组噪声覆基岩；首层B=max(N1a,N1b)+正bump(.25,.125,.125,.09375及额外.125)，B>0且Y-3<=7B；第二层B2=N2-1.5B，第三/四层N3-.375N4+.5及N4-.375N3+.5，正顶侧bump+.25*b+.25，负dy半数+1再取反，以dy<=2B判断

**条件与例外：** 岩层仅源体积范围外，不把Y32简单再加120。完整采样比例和逐层原式附表；负侧使用RNG固定表，不能换world.rand。offset0保留旧源上下床岩分支，当前World地下固定120

<a id="DIFF-W-081"></a>
## DIFF-W-081 — 湖泊保护树干木板并清理失支撑植物

**原版背景：** 湖体液体/边壳校验后上半挖空下半填液，没有树木保护与上方植物合法性清理

**R196规则：** 同4..7椭球和16x8x16掩码先查：相对Y<3且上一格wood则整湖失败；Y>=4当前wood/leaves/planks剔该格；Y==3上格wood也剔该格。放液/空气后按isLegalOn清上格，再向上清以空气为支撑不合法的连续块。最后从湖顶逐格向下，在空气/可通过格上方是竖直wood时补同metadata树干

**条件与例外：** 第一次上格合法性统一传lake_block，即使当前挖空气，按实参保留；补树干限8格窗口，横木不补。不能据此宣称湖完全不破坏树/建筑

<a id="DIFF-W-082"></a>
## DIFF-W-082 — 湖泊结束后按群系重铺冰雪和草面

**原版背景：** 只有水湖在相对Y4调用isBlockFreezable置冰；湖边见天泥转草/菌丝原有

**R196规则：** 所有湖的16x16范围中，冰冻群系先读降水高度-1：静水变冰；非冰平实顶面且上空气则加雪。再扫湖8层上格空气的静水置冰。非冰冻群系把降水高度顶面dirt转grass

**条件与例外：** 不再以本湖液体必须water为外层门，熔岩湖周围也执行；不会把lava变冰。椭球边壳、原草/菌丝恢复与熔岩边石保持

<a id="DIFF-W-083"></a>
## DIFF-W-083 — 自然洞壁蛛网簇

**原版背景：** 主世界提供器无此随机洞壁蛛网阶段，矿井蜘蛛网属于独立结构

**R196规则：** 主世界洞/峡谷/洞网后、结构前及地下基础体积后调用placeRandomCobwebs。rand.nextInt作为RNG表索引，在XZ1..14/Y1..126选空气，六面非空气>=4、至少一面stone且脚下非静/动lava才写web；每成功attempts-=512延长预算

**条件与例外：** 128是初始失败尝试预算，不是最多128网。XZ在字节索引中实际交换轴；Z/Y取同RNG表索引，不能改成三次独立rand

<a id="DIFF-W-084"></a>
## DIFF-W-084 — 泉生成保留洞壁条件但取消立即调度标志

**原版背景：** 要求上下stone、本格air/stone、水平3stone+1air；放液后scheduledUpdatesAreImmediate=true调用一次updateTick再清false

**R196规则：** 同洞壁/写块条件改静态助手，仍直接updateTick一次，但不切scheduledUpdatesAreImmediate；该tick内部追加scheduleBlockUpdate按正常计划排队

**条件与例外：** 静态签名与构造字段移除本身不另算机制。实际流速仍由流体tick及schedule条件消费，不能说泉完全不立即流动。上述正常排队以调用前标志false为前提；若外部已置true，本函数不会主动清除原状态

<a id="DIFF-W-085"></a>
## DIFF-W-085 — 结构基础覆盖荷叶与发射器旋转委派

**原版背景：** 通用结构向下填充仅覆盖air或液体；发射器先旧getMetadataWithOffset再setBlock

**R196规则：** Y>1向下填充再允许waterlily，使基础穿荷叶。发射器同位置/装填次数改World.setBlockWithMetadataAdjustedForCoordBaseMode；结构XYZ换算、范围、壳/内腔、随机填充及上方清理的局部规则保持

**条件与例外：** 只有荷叶覆盖是新条件；旋转帮助器是委派，不能据名字编新增机关。箱型/方向/遗物见024/025，默认元数据与火把见069

<a id="DIFF-W-086"></a>
## DIFF-W-086 — 沙漠神庙新增四支藏宝室火把

**原版背景：** 同藏宝室、TNT/压力板布局，但四墙没有火把

**R196规则：** 在相对(8,-10,10)/(12,-10,10)/(10,-10,8)/(10,-10,12)新增四torchWood，metadata1/2/4/3随结构转向；壳、羊毛、TNT与压力板坐标保持

**条件与例外：** 这里确为新增四调用，区别于069原位置朝向迁移。丛林三粘性活塞保持原(9,-2,8)up及(10,-2,8)/(10,-1,8)侧向位置，改旋转助手；绊线/杠杆/红石坐标及机关数保持。箱池/遗物见024/025

<a id="DIFF-W-087"></a>
## DIFF-W-087 — 默认巨菇限棕与空间检查省角

**原版背景：** 无参构造mushroomType=-1，每次rand(2)选红棕；上部7x7空间四角也预检

**R196规则：** 无参构造置0，仍先消费rand(2)再覆盖为棕；显式有参保留指定种。空间预检radius>0跳过X/Z同为极边的四角；其余空气/叶、底土/草/菌丝、高4..6和帽柄metadata逻辑保持

**条件与例外：** 装饰/地下无参生成器因此棕；红菇显式有参仍可红巨菇，不等于删红巨菇。这里只省预检四角，实际帽切角原本已有

<a id="DIFF-W-088"></a>
## DIFF-W-088 — 群系可行性遇负ID返回失败

**原版背景：** areBiomesViable直接索引biomeList[nArray[i]]，负ID会越界

**R196规则：** 同范围/列表循环增加var11[var12]<0保护，打印日志并return false；其余查询只是getInts额外z透传与日志，正常群系输出差异见005

**条件与例外：** 只负ID异常边界，不当常规概率改变；>=256/null不由此保护。新增z不代表启用纬度

<a id="DIFF-W-090"></a>
## DIFF-W-090 — 大树分枝角由3.14159改精确π

**原版背景：** generateLeafNodeList以randFloat*2*3.14159计算叶节点分枝方位，半径乘法顺序为scaleWidth*(layer*(rand+.328))

**R196规则：** 方位常量换Math.PI（双精度3.141592653589793）；半径乘法改(scaleWidth*layer)*(rand+.328)。其余枝干线扫描、叶层圆边、树干、分枝基座的局部几何规则保持；新增setHeightLimit由平原罕见大树入口消费

**条件与例外：** 两种浮点表达式可使临界floor坐标不同，不据微小常量变化宣称大树整体大小提高。高度设定和恢复见006；无关名称与控制流重排没有另计差异

<a id="DIFF-W-091"></a>
## DIFF-W-091 — 地形装饰增加Y62水面冻结检查

**原版背景：** 主世界populate只在每柱降水高度下格isBlockFreezable时置冰，再尝试降水高度雪；初始动物在这轮之前生成

**R196规则：** 原降水高度冻结之后，若precipitationHeight>63且Y63是air，再检查Y62可冻并置冰；初始动物及新增水生调用移到冰雪循环之后

**条件与例外：** 只是额外候选高度检查，不保证Y62都会冰冻；需isBlockFreezable气候/光照等共同条件。动物/水生初始资格及限额见064，不据调用次序擅推最终总量

<a id="DIFF-W-093"></a>
## DIFF-W-093 — 雾柱为世界种子确定的稀疏坐标场

**原版背景：** 原版setupFog仅按天空光/高度缩短距离，没有雾柱场、雾柱邻近度或对应距离除法

**R196规则：** MITE列表首次/换世界/跨区块重建，扫描观看者区块XZ各-65..65共131×131候选。Random(seed=0)先丢nextInt再nextLong得到hashed_type；每候选以(long)ChunkCoordsHash*hashed_type*world.getHashedSeed重置种子，丢nextInt，再nextInt(4828)==0入表。按候选区块原点(chunkX*16,chunkZ*16)计算水平距离，最近距离初值1024；q=距离>=1024?0:1-距离/1024。当W092算得R<F，R=(float)((double)R/max(sqrt(q),(double)0.01f))

**条件与例外：** 不是生成可碰撞的柱状方块，也不是每次过区块重新独立随机生成；相同世界种子与区块坐标确定资格。距离不含Y，坐标是区块原点而非中心；q越接近1放大越少，雾更浓。0.01f先以float表示再转double；无1024内候选时R放大约100倍，最后仍受W092的farPlane夹取。131×131是候选扫描窗，1/4828是逐坐标伪随机判定，不是实际雾柱最终密度承诺

<a id="DIFF-W-094"></a>
## DIFF-W-094 — 自然雾按偏移日与创建时刻确定并随昼夜渐变

**原版背景：** 原版普通空气距离雾只有高度/天空光及维度覆盖，没有按世界日序/创建时刻选择的自然雾事件

**R196规则：** W092雾柱放大和24下限后，只有R>96、主世界且D=World.getDayOfWorld(totalWorldTime-12000)>7才计算。每次以((long)(D*365024131))*worldCreationTime*672784657L重置同一Random，丢nextInt，再nextInt(7)==0才有事件；随后u=nextFloat，目标B=96f+u*(R-96f)*0.75f。a=getAdjustedTimeOfDay，a<=12000时h=a、分母2000，否则h=24000-a、分母4000；c=clamp((float)(8000-h)/分母,0,1)。c>0再乘W095群系因子b，f=c*b，候选B*f+R*(1-f)仅在f>0且更短时替代R，最后夹到F

**条件与例外：** 不是每tick独立1/7：相同偏移日/创建时刻重复setSeed，抽签与u固定；R变化可改变B。D来自((totalWorldTime-12000+6000)/24000)先long除法后int转换再+1；正常非负时间的日桶在调整后a=12000切换。种子D*365024131先int溢出再转long，之后两次long乘法也按Java回绕，不能提前升long。a为(totalTime%24000+6000)%24000；c在a<=6000或a>=20000为1，在8000<=a<=16000为0，中间分别2000/4000tick渐变。创建时间是WorldInfoShared持久字段，新世界initialize设System.currentTimeMillis，并通过登录/重生包交客户端；并非世界地形种子，缺字段默认0会使种子退化

<a id="DIFF-W-095"></a>
## DIFF-W-095 — 自然雾仅靠近有降水量且不冻结的已加载群系

**原版背景：** 原版setupFog没有湿润群系距离衰减或65×65群系缓存；其雨/雷只在updateFogColor改变雾色

**R196规则：** MITE自然雾的群系因子b=max(1-(float)(distance/32.0),0)。当前位置floor XZ群系rainfall>0且!isFreezing时返回max(到该格中心的水平距离-0.7071,0)；否则扫描XZ各-32..32的65×65格，仅chunkExistsAndIsNotEmpty且rainfall>0、temperature>0.15f的格可入候选。取最近格中心距离（MathHelper.sqrt_double返回float再转double）减0.7071并夹0，无候选返回10000

**条件与例外：** 不要求当天正在下雨，不用enableRain或能否看见天空作资格，非“沼泽专属”。当前格快捷分支用double坐标加0.5，扫描分支先int坐标转float加0.5f再转double，远坐标精度按原式保留。外层缓存最多在世界或totalWorldTime改变时检查；同世界XZ完全不动则不重算distance。内层mask仅换世界或floor XZ变化时重建，原格内移动重用mask但重算距离，因此站定/同格期间新加载区块不自动刷新资格；clearWorldSessionClientData置tick=-1、last_world=null。当前格快捷返回未同步mask中心和contains标志，随后查询可复用旧mask；这里只记录静态缓存控制流，不假定实时全地图最近距离

<a id="DIFF-W-099"></a>
## DIFF-W-099 — 非加载区块查询与时间快进存档标志

**原版背景：** 客户端provideChunk查映射，缺失返回blankChunk；服务端provideChunk依findingSpawnPoint/loadChunkOnProvideRequest决定加载或返回空块。每次saveChunks按needsSaving处理，普通批次24块上限

**R196规则：** 新增getChunkIfItExists：客户端缺失仍返回blankChunk，服务端缺失返回null，均不触发加载。saveChunks保存后同时清should_be_saved_once_time_forwarding_is_completed；unloadQueuedChunks在MinecraftServer.treachery_detected时跳过两项存盘但仍卸载。新增finalCleanup清列表、卸载集并置LongHashMap.hashArray=null

**条件与例外：** 原provideChunk、24块保存节流、100次卸载循环保持。本条仅定义消费端和生命周期，标志设置/检测条件委派Chunk与服务器，不将内部完整性标志当玩家可选存档开关。清理后对象不可再按正常查询使用

<a id="DIFF-W-101"></a>
## DIFF-W-101 — 区块缓存光照改按元数据逐面取邻居最大值

**原版背景：** ChunkCache合成光的邻亮分支硬编码半砖/耕地/两种楼梯并固定取上及四水平面；分类型光Block.useNeighborBrightness为true时也固定取上和四水平面。域外判断使用±30000000

**R196规则：** 两路径都以Block.useNeighborBrightness[id]预筛，再在六个EnumDirection逐面查询block.useNeighborBrightness(metadata,direction)，仅许可面参与max，最大>14提前结束；域改World.isWithinBlockDomain。Y<0/上界光值、光图sky<<20|block<<4组合保持。新增solid/标准不透明立方体/顶平实心判断委派Block公共语义

**条件与例外：** 不是六面一律取最大，底面是否参与由块和metadata决定；公共材料/形状资格仍委派Block。构造缓存跨边格和核心isEmpty判定保持；getBlockId空/域外缓存位置返回air。brightness表本身见098

<a id="DIFF-W-102"></a>
## DIFF-W-102 — 传送门缓存不区分回程metadata并保留方向变换

**原版背景：** placeInExistingPortal以floor(entity.posX/Z)打包long缓存，未缓存时XZ各±128并扫描全高找最近门，放入PortalPosition。过期每100tick清lastUpdateTime<time-600。按门朝向旋转XZ速度/偏航，未知朝向清三轴

**R196规则：** 新入口传来源维度并转metadata；新搜索排Runegate且metadata须精确相等。但缓存键仍只有floor位置XZ，命中时不再检查门块、Runegate或metadata，更新使用时间后直接消费位置。原有朝向检测顺序、两侧空气退让、XZ速度的0/±1矩阵、yaw=传入yaw-旧向*90+新向*90保持。makePortal重设实体Y至顶层或1以形成垂直搜索偏向，fallback仍夹70..height-10并造原4×5框

**条件与例外：** 缓存键不是区块坐标，也不含来源metadata，不能宣称同位置各维度门型完全隔离或缓存会实时验证目标门。失效条件严格<600tick阈值，每100tick处理；同阈值仍保留。来源位及垂直方向既有规则见028；本条补缓存完整边界与等价朝向速度，End5×5底板/3高净空/零速保持

<a id="DIFF-W-103"></a>
## DIFF-W-103 — 雪块变八雪球并逐层融化且覆盖冰雪时暂停

**原版背景：** 雪块掉落snowball数量4；随机tick只检查本格方块光>11，触发掉落并直接变air

**R196规则：** 雪块掉落入口以数量8/亚型0/chance1委派公共掉落实体逻辑；super.updateTick先处理公共更新，随后非冻结群系或上格方块光>11，且上方不是snow/craftedSnow/ice时melt变snow metadata6、flags3；不直接掉雪球。硬度取BlockHardness.blockSnow、cushioning=.8，名称辅助按ReferenceFileWriter状态切换

**条件与例外：** 爆炸共享Block雪材质chance*.4，因此8是尝试数量，不是任意爆炸必得8；公共工具/丝触/掉落入口上游另行委派。snow metadata6随后逐层递减，当前雪块分支本身不连续一次化尽；覆盖冰雪阻止融化

<a id="DIFF-W-108"></a>
## DIFF-W-108 — 南瓜灯遇流体延迟10tick熄灭调度

**原版背景：** 南瓜/南瓜灯无水淹检查；造雪人/铁傀儡模板与对应粒子已有

**R196规则：** 灯形态blockType且当前格仍pumpkinLantern、服务端时，查同层十字（含本格，排四角）和正上方任意BlockFluid，命中调度pumpkin_lantern_flooded到totalTime+10，boolean返回始终false。随机tick/放置/邻变都可调度；普通南瓜不调度

**条件与例外：** 不是立刻变空气，也不保证10tick时仍熄灯，执行时状态复验见WorldServer。onBlockAdded的2雪块/4铁块T模板、消耗/出生坐标与playerCreated保持，仅新增super公共处理和Enum粒子。标准四朝向metadata0..3，支撑要求平实心顶面委派Block；爆炸种子见056

<a id="DIFF-W-109"></a>
## DIFF-W-109 — 仙人掌碰撞按鲁莽运动筛选并将击杀计入底沙

**原版背景：** 仙人掌碰撞直接cactus伤害1，无移动/碰撞资格筛选、沙底击杀计数

**R196规则：** 只服务端；活体getCurrentSpeed>.2f直接进入伤害，否则需站在仙人掌、与实体碰撞或碰撞方块列表非空，皆否则return。调用Damage(cactus.setBlock,1)，结果entityWasDestroyed则向下穿仙人掌到sand，将底沙metadata低3位计数上限7加1；活体受负面影响记录last_tick_harmed_by_cactus

**条件与例外：** 击杀不限生物，实际DamageResult决定是否销毁；道具被毁资格委派EntityItem/Item，不宣称所有金属也销毁。顶部随机tick50%只衰减底沙计数并return；增长/非沙漠凋亡继续见043。沙底不是仙人掌自身龄位，杀数和年龄存于不同方块。isLegalAt四水平固体排除/总高<=3，底托只cactus/sand；初始last_total_world_time==0非法块直接air

<a id="DIFF-W-110"></a>
## DIFF-W-110 — 湿肥耕地保土但仍先踩上方植物

**原版背景：** 坠落randFloat<fallDistance-.5时除mobGriefing例外直接耕地变土，不先调用上方植物踩踏；附近作物仅本柱

**R196规则：** EntityGelatinousCube直接免疫；其他服务器坠落抽中先对上方BlockPlant.onTrampledBy，然后湿度>0或肥位已置则保留耕地，只有干且未肥才继续玩家/mobGriefing检查变土。干土回退前需上方air且±1XZ/上1层内无任意BlockCrops/Stem

**条件与例外：** 保护的是耕地，植物踩踏先发生，不能说湿土上的作物也免疫。合法上覆排BlockBush，允许air/GrowingPlant/棕蘑菇或底部minY>0方块；非法变dirt。供水/肥位/桶3×3见032/035；checkForMyceliumConditions仅检查并授成就，不亲自写mycelium，真正随机写入由Mushroom进行

<a id="DIFF-W-111"></a>
## DIFF-W-111 — 草传播门槛13并优先恢复踩踏与雨天挖蚯蚓

**原版背景：** 光<4且上遮光>2变土；光>=9每次4个候选只把dirt变grass，可能多次成功。草掉土，无蚯蚓

**R196规则：** 草光<4时上覆snowBlock/ice排除暗化死亡；光>=13才4次候选，并先isLegalAt。候选可dirt或grass，光>=4/遮光<=2；遇grass若快进return false，否则踩数>0减1并return，未踩草也return；遇dirt写grass并return。玩家挖且不冻结时fortune最多3，雨中+12后最多14，rand(16-fortune)==0则掉wormRaw替代土，否则土

**条件与例外：** 至多一次变更，候选遇未踩草也提前结束，不是四次全部尝试传播成功。worm概率依两次cap和雨守卫；不附加本类不存在的工具类别限制。骨粉128步随机游走新增半数空点取消、9/10高草、余2/3黄花或红花群系亚型，红花subtype2再80%排除；公共合法性限定后写入

<a id="DIFF-W-112"></a>
## DIFF-W-112 — 叶消退保持四步连木搜索但装饰期不标邻叶

**原版背景：** 破叶标记±1邻叶bit8；随机消退检查±4内原木连通并扩散四次，玩家叶bit4不消退。去叶只掉落+air

**R196规则：** breaking在world.decorating直接return；非装饰标邻叶与四步六面连通算法保持，只重用整型索引。移除叶后上格若BlockUnderminable调用tryToFall。自然主动落物及破叶顺序表见039，保留placed bit4/dirty bit8/subtype低2位

**条件与例外：** 未加载邻域时缓存中心值仍被消费，此局部行为两端保持，不能归为MITE新bug。主动落物随机条件中的++RNG表索引和world.total_time仍按原式；沼泽半取消与placed叶不落；图形opaque接口删除由叶基类/材质公共形状接管，不代表叶不遮光

<a id="DIFF-W-113"></a>
## DIFF-W-113 — 蘑菇扩散与三阶段巨菇生长及湿肥菌丝转换

**原版背景：** 蘑菇rand25==0尝试扩散，计近域同类5上限；骨粉可直接尝试巨菇，失败恢复原块

**R196规则：** 每tick先rand100：0扩散，±4XZ/±1Y同类含本格达5取消，4步随机走点后再测；棕在mycelium目标75%取消。ran1/2仅棕调用巨菇；其余ran3..9棕若脚下湿且肥耕地、室内/合光则把耕地写mycelium。巨菇每次先legal，红需草且室外、棕需菌丝且非室外；growth低2位+1，未满3写metadata flags6并成功，满3暂air生成对应巨菇，失败恢复增长后的metadata

**条件与例外：** manure是唯一fertilize入口，红也可人工阶段增长；自然棕1/2分支并非每次必长。canConvertBlockBelowToMycelium只返回资格不改块，Farmland helper仅授成就；真正写菌丝在随机tick。蘑菇安置/legal/巨菇三套条件不同：红放置需室外但3×3禁止可透且见天空的格，legal自身仍不可直接见天（或无天空），不能简化为露天阳光红菇

<a id="DIFF-W-114"></a>
## DIFF-W-114 — 作物与瓜茎掉落限定原因及幼苗阶段

**原版背景：** 成熟作物追加3+fortune次种子抽样；瓜茎三次rand15<=metadata可掉种子

**R196规则：** BlockCrops仅玩家/旱/雪/自落原因可入掉落，病害0；growth0给1种子，成熟且非自落给matureYield产物，其余0。有效ItemTool且effectiveAgainstBlock时harvesting level fraction*.5加入chance。瓜茎被雪且growth0先返1种，其他仅玩家、活且growth0返1种；成长后或死茎不返

**条件与例外：** chance>1的实际额外数量由公共Block处理，不能当确定每次1+fraction。旱声先于病害0，雪声仅成功有掉；自掉成熟作物排除。茎旱分支即便5%未改块也返回true；成熟随机果实写入后若没10%死位可返回false，boolean不是所有世界变更的完整指示。原3×3生长加成metadata>0（含肥位）保持，公共气候/光见031..037

<a id="DIFF-W-115"></a>
## DIFF-W-115 — 雪层碰撞因实体种类变化且满八层放置换雪块

**原版背景：** 雪碰撞高度为metadata/8，玩家收获掉metadata+1雪球。支撑允许leaves/opaque移动阻挡或满层雪；超光直接air

**R196规则：** depth=(metadata&7)+1，普通实体depth1无碰撞，否则碰撞高(depth-1)/8；EntityItem先depth++，所以道具不沉同样一层。tryPlaceBlock遇depth8直接委派blockSnow放置。雪层hardness=基础*depth，cushion=.2*depth，solid depth>1、blocksFluids depth>5、仅depth8各面实心而depth2..7仅底面实心

**条件与例外：** 仅玩家收获返depth雪球，flooded为0，非法自毁先destroy后因非玩家通常0。可替换规则拒null/同雪/雪块/硬度0；液体可替depth<8，其余仅depth1。itemSubtype只有depth4保metadata3，其余0。无脚下支撑被走过时移除；融化逐层/覆盖见047/103。原版“metadata0零高AABB”与MITE“null碰撞”不同，不把它当完整实体穿透等价

<a id="DIFF-W-116"></a>
## DIFF-W-116 — 藤蔓可多面叠放且快进生长改1/16

**原版背景：** 藤蔓rand4==0启动，依旧9×3×9最多5同藤密度，向上/横向/向下随机扩散；支撑为opaque且normal，剪刀收获单个藤

**R196规则：** tickRate200；增长gate普通RNG.chance_in_4、快进chance_in_16；原方向/密度算法保持，向下air新增固定坐标chance_in_4且上方藤时取消。支撑可alwaysSolidOpaqueStandardCube或BlockLeaves；侧放已有藤合并位，不新增位返回-1；玩家向下续接上藤只有上藤<=1个侧位才可合并，非玩家底面可复制上藤metadata。硬度和createStackedBlock数量按侧位数（0视1）倍增

**条件与例外：** 低4位1/2/4/8对应N/E/S/W放置面；actual支持消退按Direction偏移对应核对。canVineStay会清失去支撑位、无位且顶面不支持则false。dropBlockAsEntityItem无物品直接返回0并在非替换原因先请求destroy；旧剪刀override移除，通用工具/自体掉落由公共Block判断，不凭createStackedBlock就宣称徒手收藤

<a id="DIFF-W-117"></a>
## DIFF-W-117 — 共享世界存档改四维时间数组与版本校验

**原版背景：** WorldInfo自存Time/DayTime、雨雷倒计时布尔值、地形/出生点/Player/GameRules等；复制构造按字段拷贝

**R196规则：** WorldInfo只保shared与dimension_id，维度派生对象共享同一WorldInfoShared；totalTime[4]映射0→0/-1→1/1→2/-2→3，NBT写Time0..3，旧Time或DayTime存在即判旧存档无效。随机种子hash为Random(seed)丢nextInt后nextLong。新建earliest/latest默认196；读入earliest缺失0/低于172、incompatible列表、latest>196或earliestAllowable>196都判无效，latest低于196升级为196

**条件与例外：** initialized真还需world_creation_time/nanotime且checksum一致，checksum按int回绕累加earliest*67+(int)seed*83+(long)creation*561再转int；无效且DedicatedServer会打印原因并System.exit(0)。Player只有DS标志匹配且有标签才读；共享写入保留随机种/地形/出生点/名称/版本/GameRules等，雨雷旧标签不再保存，天气见003。Shared setter时间后world.updateTickFlags；客户端4值包直接复制并更新当前世界标志，不推断其他维度tick即时执行

<a id="DIFF-W-119"></a>
## DIFF-W-119 — 门型只在符文标志改变时刷新且自然门刷怪关闭

**原版背景：** 普通门随机tick在地表、doMobSpawning允许且rand2000<difficulty时尝试猪人；造门仅fire/air内腔，邻变检查黑曜石2×3框。无目的metadata或符文门类型更新

**R196规则：** tryToCreatePortal拒End、内腔额外允许spark；保留忽略四角的2×3/4×5黑曜石框检查，先写metadata0六格再算位置门型重写六格。updateType计算新metadata但仅当前/新值的runegate bit8不同才写，目的位变化但符文性相同不会刷新。随机tick先updateType，再计算候选怪物，随后flag=true无条件把entity_class置null，所有出生分支实际不可达，固定return false

**条件与例外：** 不能把保留的洞蜘蛛/吸血蝙蝠/猪人候选表当已启用门刷怪；它们仍消费前段随机数。邻变原高度3/底顶obsidian/不得XZ十字同时连接/左右门框规则保持，通过后调用updateType；Runestone角不参与建门边检查，但四角统一材质的判型独立执行。类所有目的位/框界/地址/碰撞详见026/029/102，不把bit8清除误写为位与7（仅清bit8）

<a id="DIFF-W-122"></a>
## DIFF-W-122 — 区块光照改逐列底界与可延迟去重队列

**原版背景：** 原版高度图从最高存储段下扫；天光列按不透明度扣减，缺口检查依赖周边已加载，每次enqueueRelightChecks最多推进8个section/列组合

**R196规则：** MITE高度图扫描到y=0并返回首个opacity>0方块的y+1；初次生成有防重复守卫。天光先把高度图以上置15，向下每步至少扣1，顶下的非零opacity额外+1，记录首次降到0的y+1为skylight_bottom。改动opacity时重算该列、相邻四列与自身的光照范围；更新条件不满足则按坐标去重挂起

**条件与例外：** 两类队列初始256条、每条2字节XZ/Y、65536布尔去重位，满时先倍增再查重。canUpdateLightByType通过后客户端每次最多64条、服务端处理全部；处理>63条置modified，清空后容量回256。对角邻区块到达用四个三角列掩码传播；移除旧8次轮询不等于不再重照。hasSky分支决定分配；trusted参数绕过邻块可更新门控

<a id="DIFF-W-123"></a>
## DIFF-W-123 — 降水高度按方块与元数据的遮挡政策计算

**原版背景：** 原版从最高段+15向下找Material.blocksMovement或液体，返回y+1，缓存-999表示未计算

**R196规则：** MITE启用新判定：空气跳过，always_blocks_precipitation立即挡、never直接穿过，其余问block.blocksPrecipitation(metadata)。空区块返回0；普通列未找到遮挡返回-1

**条件与例外：** MITEConstant.useNewPrecipitationHeightDetermination固定true，旧isSolid/isLiquid分支静态不可达。区块方块写入在y>=缓存高度-1使缓存失效；服务端元数据写入也使其失效，客户端元数据写入不做此步骤。扫描while(y>0)，不拿y=0作降水挡板

<a id="DIFF-W-124"></a>
## DIFF-W-124 — 区块实体归属、移除与存档资格不再用单个hasEntities标志

**原版背景：** 原版加入实体置m=true并按floor(y/16)钳制列表；removeEntity只按实体chunkCoordY移除。needsSaving由modified或m结合总时间/600tick判定

**R196规则：** MITE空区块或dead实体不加入；加入时记chunk_added_to与section index。普通removeEntity扫描全部16列表，移除同对象以及双方预期有UUID且精确class/UUID相同的对象；成功清归属并置modified。hasEntitiesForWritingToNBT逐实体问isWrittenToChunkNBT

**条件与例外：** needsSaving：空块false，modified优先true；should_be_saved_once_time_forwarding_is_completed且worldTime-last_total_world_time<100为true（表达式无非负下限）；否则force需worldTime!=lastSaveTime且有可写实体，普通需>=lastSaveTime+600且有可写实体。onChunkLoad仅开发模式跳过已加载/本批次的UUID重复，常规逐实体onChunkLoad后交World.addLoadedEntities；卸载仍逐列表交World。检查重复方法只是诊断不删除，实体资格/世界加载政策委派Entity/World

<a id="DIFF-W-125"></a>
## DIFF-W-125 — 新生区块激活悬空流体并延后沙柱下落

**原版背景：** 原版字节数组构造只把非空气ID装进section，无此流体调度/沙柱待办

**R196规则：** MITE地狱y31表面静态岩浆挂光照，y>31静态岩浆10tick后尝试变流动；砾石metadata2、底部mantle metadata1。非地狱/地下世界分支为发光块预填亮度并在上方空气时挂光照；静态水下方空气或y62水平临空时10tick调度流动，区块边缘还可调度已有邻块的静态水

**条件与例外：** 地下世界几何另见079/080，其构造也预填发光值。待落沙要求8个邻块均已存在且非empty；记录底部仍为沙才找连续沙柱，清掉上方不能悬空的块（deadBush单独保留），只向下穿空气，把沙柱搬至落点并恢复灌木，最后整张pending_sand_falls置null。不加载缺邻块，也不以流体当空气；上述流体调度按执行时BlockChange的原ID门控，未声称必定变更

<a id="DIFF-W-126"></a>
## DIFF-W-126 — 空区块行为并入基类且区块写入拒绝域外

**原版背景：** 原版Chunk.isEmpty恒false，EmptyChunk通过覆写提供空行为；setBlockIDWithMetadata自取旧ID，普通服务端onBlockAdded，包读取无天光底界

**R196规则：** MITE基类缓存is_empty与is_within_block_domain；空块块ID/metadata/光照/高度均0、见天空false、levelsEmpty真，storageArrays与光照待办为null。方块写入拒绝empty或域外并由调用者提供旧ID；相同ID/meta直接false，成功标地图像素dirty，客户端仅两种runestone也调用onBlockAdded

**条件与例外：** 元数据写入的本地守卫只有empty，域界由World调用入口负责；不能把所有Chunk方法说成域内检查。新建section有天光时填15；ID/metadata写入保持tileEntity生命周期。fillChunk在原数据段/biome后有天光时多读256字节skylight_bottom，再generateHeightMap(true)。坐标/biome访问器仅final、内联或引用暴露；getEntityListsForReadingOnly实际直接返回数组并无只读包装

<a id="DIFF-W-127"></a>
## DIFF-W-127 — 区块高位ID分支实际返回半字节

**原版背景：** 原版getBlockID委派ExtendedBlockStorage.getExtBlockID，后者合并低8位与高4位

**R196规则：** MITEgetBlockID直接取blockLSBArray；MSB数组非空时直接返回索引对应的高位半字节，未与低8位组合；getBlockIDOptimized则始终只读低8位

**条件与例外：** 已按结构证据中a(III)I的ASM复核：有MSB分支IRETURN只携带nibble，无<<8或OR。只陈述有MSB数组时的静态行为，不推断R196正常注册块必定触发；普通低ID数组为空时仍返回LSB&255

<a id="DIFF-W-128"></a>
## DIFF-W-128 — 维度时间按非幽灵玩家与访问史推进

**原版背景：** WorldServer.tick每次把总时间+1；doDaylightCycle控制worldTime+1，所有世界都执行

**R196规则：** tick先以shouldTimeProgress决定本次推进0或1；专服主世界始终推进，下界/地下需已访问且主世界、下界、地下任一有非幽灵玩家；末地只需本维度非幽灵玩家。单机全幽灵连接时不推进，主世界在无人连接或前三维任一非幽灵玩家时推进

**条件与例外：** 随机方块tick另要求shouldTimeProgress且服务器有非幽灵连接；专服/单机该函数分支实际返回相同表达式。时间不推进时tick仍执行诅咒、刷怪入口、卸载、快进、延迟变块、计划tick、操作队列、玩家区块/村庄/门缓存等；仅正常tickBlocksAndAmbiance换为setActivePlayerChunks，不能把此条件称为整个世界暂停。显式setTotalWorldTime(long,bool)先把负时间夹0，可选向所有维度客户端发年龄

<a id="DIFF-W-129"></a>
## DIFF-W-129 — 睡眠模拟消耗食物并可被可达怪物打断

**原版背景：** 所有玩家完全睡着且白天循环开启时，worldTime直接跳到下一天边界，随后全部唤醒并清雨雷

**R196规则：** 仅有非幽灵玩家且非血月/锦标赛时，所有有效活玩家在床、调整日内时间<日出前1000或>=睡眠时刻才入睡；全部睡着后逐tick模拟到日出。每睡眠tick更新有效玩家foodStats，缺食物立即唤醒；每1000随机机会先寻附近现存怪，再试造合适怪，路径可到床则搬到末8路径点附近并唤醒

**条件与例外：** 路径终点距床平方<=2；末8点先找视线通路，否则取第一个，实际落Y取支撑碰撞顶。新怪试16次、范围8..48、垂直±3后上下各最多8步，室内亮度<=.1/室外<=.4，排Enderman及五种胶怪。完整睡>=6000给wellRested；睡>=1000清有效床上玩家药水；即使中断也按已循环ticks_slept推进总时间并重算天气。ghost/Zevimrgv/死人不阻止且至少需一名有效在床/睡眠者；睡眠本身不清雨雷

<a id="DIFF-W-130"></a>
## DIFF-W-130 — 重新活跃区块按距离预算补跑随机tick

**原版背景：** 正常活跃区块每存储段抽3个方块随机tick，并以1/16概率结冰/降雪/淋雨；没有按区块离线年龄补跑入口

**R196规则：** MITE以chunk.last_total_world_time补跑，欠账最多768000tick；最近玩家区块距离平方<=2/5/10/20/29/更远时本次预算8000/4000/2000/1000/500/250。主世界欠账>=2000时每最多4000tick切片临时恢复历史世界年龄、天气及天光，逐tick执行1/16冰雪雨及每随机段3抽样

**条件与例外：** last==0、last>=current或no_time_forwarding/禁快进锦标赛/专服主世界时直接同步last，不补跑。欠账>=600标记完成后保存。server_load<.5处理全部activeChunkSet，否则按(int)((load-.29)*10)取模分摊；先设fast_forwarding=true，最后false。补跑内不受shouldRandomBlockTicksBePerformed门控，也不执行雷击/实体/计划tick；模拟完恢复当前年龄与四个雨雷强度/天光。当前事件存在但不storm时没有显式清雷强度，不能概括成每切片完全重置天气

<a id="DIFF-W-131"></a>
## DIFF-W-131 — 新增延迟变块与精确时刻操作队列

**原版背景：** 原计划tick按NextTickListEntry的总时间/优先级排队，去重，每轮最多1000条；检查现方块关联ID再调用updateTick，缺块重排

**R196规则：** 原计划tick局部算法保留，时间改走World.getTotalWorldTime。另加scheduled_block_changes每轮先--倒计时，<=0或flush时匹配原ID后flags3写目标；水静态原ID允许当前动态水，岩浆动态原ID允许当前静态岩浆。另有BlockOperation绝对tick队列，仅tick相等执行，过期直接移除，未来保留

**条件与例外：** 保存前flush变块；操作flush只执行isFlushedOnExit且tick>=当前时间项，过期和非flush项保留。allow_duplicates=false按type/x/y/z/tick由BlockOperation.isDuplicate判重，object不参与本地比较。isBlockScheduledToBecome匹配目标ID且metadata<0可通配，不验证原ID或倒计时。并发修改异常递归重试，后续verifyWMs也可能退出进程。具体operation.perform和isDuplicate政策在BlockOperation，不能按enum名推断动作

<a id="DIFF-W-132"></a>
## DIFF-W-132 — 血月雷击抽样加密且落雪先处理作物

**原版背景：** 每活跃区块雷击抽样nextInt(100000)==0并要求下雨、雷暴、地点合法；落雪直接写snow方块

**R196规则：** 血月24小时桶雷击分母20000，否则100000；要求isPrecipitating(true)和isThundering(true)。正常与快进雪都通过placeSnowfallAt，若当前位置是BlockCrops或BlockStem先以setSnowedUpon的BlockBreakInfo掉落，然后写snow

**条件与例外：** 1/16冰雪雨采样、每段3抽样保持；正常随机tick还受128门控，但冰雪/雷雨采样本地不受该布尔值门控。每块先updateSkylight(false)、处理待落沙；last_total_world_time若0设当前，否则++。实际允许降雪/冻结与雨落方块消费委派World/Block，抽样分母不等于最终雷击发生率

<a id="DIFF-W-133"></a>
## DIFF-W-133 — 服务端诅咒按玩家名与女巫UUID持久排期

**原版背景：** WorldServer无诅咒列表、实现时刻与客户端诅咒状态同步入口

**R196规则：** addCurse拒已死女巫、已诅咒玩家或有待实现诅咒者，以玩家名/女巫UUID/总时间+delay记录。每tick重建在线玩家is_cursed/id/effect_known，扫描第一个同名诅咒，到时标has_been_realized并调用onCurseRealized，发realized/cursed/learned/lifted信号，首次learned另发实体FX

**条件与例外：** 按女巫UUID或玩家名可移除全部对应记录；getCurseForPlayer返回首个同名，playerHasCursePending也仅检查首个同名的!has_been_realized。实际诅咒效果/女巫触发/WorldInfo持久格式归对应类，本条仅关闭服务器调度与同步本地行为。checkCurses末尾校验nanotime!=calcChecksum时发服务器关闭请求

<a id="DIFF-W-134"></a>
## DIFF-W-134 — 存档加入完整性门控与退出前操作刷新

**原版背景：** canSave允许时按saveLevel后saveChunks；initialize只构建集合、选出生点、调用父初始化

**R196规则：** treachery_detected时saveAllChunks直接return；否则canSave门内先flush延迟变块与退出操作再存level/chunks。initialize删除旧world map，是否存在写五处y255空气metadata标记，并写世界创建毫秒和calcChecksum。tick设最低允许release149、无效MITE世界设置treachery；快进发现曾运行版本<105请求关闭

**条件与例外：** verifyWMs只主世界且只检查一次：初值100，有任一五处metadata1即到200；资源缺失而值200或资源存在而值!=200都System.exit(0)。addWM先stone后air再metadata1，本地不是普通可见结构。c()仅返class供资源名。finalCleanup委派ChunkProviderServer；saveLevel的异常声明变化不改变写WorldInfo+mapStorage顺序。未运行任何可能退出游戏的代码，仅静态阅读

<a id="DIFF-W-135"></a>
## DIFF-W-135 — 出生点移回有限实体域并替换奖励箱工具

**原版背景：** 选出生群系后以canCoordinateBeSpawn摆动搜索，直接存所选XZ与平均地面Y；奖励箱有原版木/石工具条目

**R196规则：** 相同搜索后把超出实体域留16格边距的XZ夹回边界，并以getTopSolidOrLiquidBlockMITE(false)重算Y。奖励箱两条旧工具项均换flint hatchet，其余换copper axe/pickaxe，权重和各项数量范围保持

**条件与例外：** 非可重生维度仍直接(0,averageGround,0)。奖励箱最多10处尝试、每处10项随机内容保持，未声称常规新建默认启用bonusChest；其开关仍WorldSettings.isBonusChestEnabled。原搜索计数1000分支没有break，不能说达到1000强制中止

<a id="DIFF-W-136"></a>
## DIFF-W-136 — 实体入世追加出生回调且强制生成绕过世界实体域门

**原版背景：** spawnEntityInWorld允许forceSpawn或玩家绕过chunkExists检查，成功后登记chunk/loaded列表并onEntityAdded；玩家入/离世时立即updateAllPlayersSleepingFlag。没有记录三轴spawn位置和onSpawned步骤

**R196规则：** 普通非force、非玩家实体须同时chunkExists和isWithinEntityDomain(x,z)，force与玩家仍绕过两门。登记chunk/loaded及onEntityAdded之后存floor出生xyz并调用onSpawned；玩家入/离世不再从这些World方法调用睡眠标志更新

**条件与例外：** 先成功登记再回调，若onSpawned抛异常无本方法回滚。force路径并非通用免权限证明；WorldServer覆盖和外部生产者仍各自检查。删除睡眠标志调用应结合WorldServer新睡眠状态流程，不能等同于睡眠被禁

<a id="DIFF-W-137"></a>
## DIFF-W-137 — 缺少周边已加载区块时敌怪仍累积消失计数

**原版背景：** updateEntityWithOptionalForce在force且水平32格checkChunksExist失败时直接return，不执行普通更新或专门消失尝试。区块归属以ai及aj/ak/al坐标字段记录

**R196规则：** 加载检查失败时，IMob且EntityLiving且无ridingEntity/riddenByEntity者仍增加despawn_counter并tryDespawnEntity；普通更新路径在已入chunk时同时增加ticksExisted和despawn_counter。区块归属改引用+section，跨世界引用先remove

**条件与例外：** 无区块分支没有ticksExisted递增或onUpdate，且有骑乘关系者不走该消失尝试。通过加载门后par2=false仍可修复位置/区块关系，但不执行普通tick；是否真能消失继续取决于EntityLiving.tryDespawnEntity

<a id="DIFF-W-138"></a>
## DIFF-W-138 — 世界碰撞扫描采用包围盒格界并加入临时预测盒

**原版背景：** getCollidingBoundingBoxes以floor(min)至floor(max+1)排他循环扫方块，再扩.25扫实体；checkBlockCollision/isAnyLiquid对负min另减1。没有玩家tentative盒或内部账号的实体碰撞排除

**R196规则：** 多项碰撞/材质查询用AABB.getBlockCoordForMin/Max的闭范围扫描。getCollidingBoundingBoxes先方块再附加玩家相交tentative盒；Ghost或赛事指定玩家仅跳过后续实体碰撞，邻域实体中的同类账号也跳过

**条件与例外：** 方块扫描y仍从min_y-1开始，故不是所有查询完全同范围。getHighestCollidingBlockClosestTo按最高bb.maxY，再按方块格中心到给定xz的距离选严格更近，完全平手保留首项。共享碰撞列表会被后续查询清空；Ghost不是死后幽灵玩法，仍返回方块和临时盒

<a id="DIFF-W-139"></a>
## DIFF-W-139 — 流体材质查询与推动分支各自判断

**原版背景：** isAnyLiquid检查扫描格的liquid材质，不精算液面；handleMaterialAcceleration先要求整片checkChunksExist，始终累加匹配流体的velocityToAddToEntity，最后才判断实体是否isPushedByWater

**R196规则：** isAnyLiquid、isAnyLava、isOnlyWater采用AABB整数格范围和材质判断；后者每格都water才true。handleMaterialAcceleration删除整片chunk门，先取isPushedByWater，只有可推动实体才创建/累加流速；匹配材质仍可使不可推动实体返回true

**条件与例外：** 推动函数保留max_y+1>=fluid_top测试和normalize后*.014加motion；这里比较的是扫描整数上界，不可误写成精确AABB表面。材质查询不测试水源metadata/液面，空isOnlyWater遍历可true。块查询在未加载处的效果由World/Chunk入口承担

<a id="DIFF-W-141"></a>
## DIFF-W-141 — 两种顶部方块查询返回层和液体规则不同

**原版背景：** getTopSolidOrLiquidBlock从最高分段向下扫描到y>0，要求material.blocksMovement且不是树叶，命中返回y+1，没有ignore_leaves参数重载

**R196规则：** 既有函数改按isBlockSolid(world坐标)判断，仍排树叶且返回y+1；新增MITE函数可选择忽略树叶，并接受solid或liquid材质，命中直接返回块y

**条件与例外：** 两函数无候选都是-1且不查y=0。函数名相似不能推定返回相同站立高度；新增函数是否忽叶取传参，不是总是忽叶。固体判定仍由Block/metadata负责

<a id="DIFF-W-142"></a>
## DIFF-W-142 — 方块射线迁入策略DDA并保留201次步进上限

**原版背景：** 原版clip/rayTraceBlocks_do_do按液体及无碰撞盒布尔选项，用DDA逐格调用collisionRayTrace；先检查起始格，再以200后减>=0循环，最多201次

**R196规则：** tryRaycastVsBlocks从Raycast读取策略液体选项，先clearImpedance并复制两端，NaN拒绝；起始格及逐格canCollideCheck后调用block.tryRaycastVsBlock，保留最多201次步进和到目标格返回null

**条件与例外：** 严格X<Y且X<Z才走X，余Y<Z走Y，否则Z，负方向边界减格补偿仍保留。本方法只查方块；实体选择、射线偏置及策略特殊规则见E273–279，不能从此方法推出权限或可触及成功。读取originator instanceof Arrow的局部值没有进一步消费

<a id="DIFF-W-143"></a>
## DIFF-W-143 — 世界读写改有限域且块ID读取含高位半字节分支

**原版背景：** 块ID/metadata读写以XZ±30000000及Y0..255界限门控，getBlockId通过provideChunk后Chunk.getBlockID读取完整ID。setBlock写后总调用updateAllLightTypes

**R196规则：** 边界改provider给定radius，XZ[-radius,radius-1]、Y0..255；域外ID/meta读0、写false。getBlockId直接查服务端/客户端LongHashMap，缺块服务端按findingSpawnPoint/loadChunkOnProvideRequest加载或取defaultEmpty，客户端blank；非空section有MSB时只返回nibble，未与LSB合并

**条件与例外：** MSB分支与Chunk127同样按ASM核对；普通LSB返回byte&255。setBlock先取旧ID供Chunk写入，opacity不同时更新两类光，否则lightValue不同时只传播blocklight；此重光在返回var9判定前执行。非空块检查在World入口，metadata写仍由Chunk处理empty；邻变flags1传旧ID，flags2/客户端flags4门控同步保持。Block材质/硬度/metadata政策依赖Block下游，不把所有辅助读写概括为可加载或不可加载

<a id="DIFF-W-144"></a>
## DIFF-W-144 — 光传播拆分天光与方块光并在装饰或缺邻块时延迟

**原版背景：** updateLightByType要求17格周围区块存在，单通道队列32768，清除/重亮按曼哈顿距离<17；computeLightValue把opacity至少1，不透明发光块改1

**R196规则：** 队列增至42875，光计算对非零opacity且在heightMap-1下方额外+1，若>=15且发光则改1否则0；同块用优化LSB读取。传播在!decorating且trusted或周围1圈邻块政策通过时执行，否则加入Chunk去重待办

**条件与例外：** skylight清除按每轴±(max(old,new)+1)盒界，重亮按每轴严格(-18,18)；blocklight清除/重亮按曼哈顿<=max(old,new)+1。Sky仅new<old时清除，Block的else含相等仍先清除再复算。两者重亮入队有length-6保护；清除入队循环没有相同容量保护。跨块切换普通getter/compute，块内使用专用getter/compute；不等于完全去掉邻块依赖。MITEConstant.includeEmptyChunksForLighting的实际值归常量主源，trusted可绕邻块但不绕decorating

<a id="DIFF-W-145"></a>
## DIFF-W-145 — 邻块亮度采样改按方块metadata与六方向政策

**原版背景：** useNeighborBrightness=true时固定取上、东、西、南、北五格最大值，不采下方；普通亮度只用skylightSubtracted

**R196规则：** MITE遍历六EnumDirection，只采用block.useNeighborBrightness(metadata,direction)允许方向，亮度>=15可早停。getSkyBlockTypeBrightness额外要求邻块已存在且非empty；getBlockLightValue_do不加此筛选

**条件与例外：** ignore_rain_and_thunder_for_next_BLV仅在最终读取Chunk亮度时消费并清false，改用skylight_subtracted_ignoring_rain_and_thunder；若先走邻块分支，递归第一条实际Chunk读取会消费，后续用普通天光。SavedSky域外/缺块15、SavedBlock域外/缺块0，Y夹0..255；MITE传Chunk重载不重新找块，假定调用者提供对应非空块

<a id="DIFF-W-146"></a>
## DIFF-W-146 — 自然雪允许覆盖耕地并保持南瓜茎

**原版背景：** canSnowAt需temperature<=.15、Y0..255、blocklight<10、目标空气、snow.canPlaceBlockAt且下方非ice

**R196规则：** 相同气温/光照/高度前提下，若下方tilledField且目标不是pumpkinStem即允许，不要求目标空气；普通空气分支改snow.isLegalAt(metadata0)并排ice。placeNaturallyOccurringSnow先看矩形四角任一freezing，再逐列降水高度处置snow(flags2)

**条件与例外：** 自然初置成功后向下到y>62搜索第一格snow并清掉(flags2)，每列至多清一格；这是去重旧雪而非整列消雪。正常/快进落雪入口WorldServer132先对Crops/Stem执行snowedUpon掉落；自然初置方法没有相同drop步骤。冻结canBlockFreeze原本的源水meta0、边缘自然冻结与light<10逻辑保持

<a id="DIFF-W-147"></a>
## DIFF-W-147 — 室外判定采用有限水平通路与降水高度

**原版背景：** World无isOutdoors通路辅助，见天与降水高度分别查询

**R196规则：** 无天维度false；初调用可先在上方1格通行时递归检查y+1，再在上方2格也通行时检查y+2。同层从自身、四邻、可由已通路抵达的对角/两格/拐角，最后四个3格轴端点，任一位置可通行且precipHeight<=y即true

**条件与例外：** 并非半径3全体位置无条件扫描，也非门/顶盖任意连通洪泛；49布尔mask只为固定路径传播。isAirOrPassableBlock：Y越0..255为true，未加载chunk为false，air true，液体仅include_liquid允许时再走!isSolid。isInSunlight还要求严格白天、canBlockSeeSky且!isPrecipitating(true)，无需isOutdoors

<a id="DIFF-W-148"></a>
## DIFF-W-148 — 最近玩家查询排幽灵且近邻路径与类型筛选独立

**原版背景：** getClosestPlayer按距离找playerEntities；getClosestVulnerablePlayer排disableDamage/不活，蹲行范围*.8、隐身再*.7*max(armorVisibility,.1)；getPathEntityToEntity无32上限

**R196规则：** 普通最近玩家始终排ghost/Zevimrgv，must_be_alive才加dead/health<=0；脆弱玩家额外排grace、用攻击者身体半高原点，可选视线。实体间寻路把max_path_length上夹32；XYZ寻路入口保留原传入上限

**条件与例外：** 新增动物/猎物/类型列表查询在扩张AABB内按最小实体距离，可选LOS/路径；并未再强制球形max_distance。getClosestEntityLivingBase实际调用target.getClass().isAssignableFrom(target_classes[index])（方向按ASM复核），不能改写为targetClass.isAssignableFrom(target.getClass())；Animal条目另排伪动物。getDistanceSqToNearestPlayer/float distance仅<=256格返回距离，否则MAX_VALUE；随机玩家最多100槽，must_alive只检查health不查isDead

<a id="DIFF-W-149"></a>
## DIFF-W-149 — 方块邻近搜索有螺旋顺序与候选截断

**原版背景：** World未提供这些方块邻近/最近候选辅助

**R196规则：** isAdjacentToBlock实际扫描含中心的3×3×3立方；blockTypeIsAbove从y+1向上遇第一非air立即判定是否目标。NearTo按水平正方形螺旋、每列全垂直范围扫描；NearestBlockCoords最多收64候选就从已收中选最近，double入口先转float

**条件与例外：** shortestDistance与nearestCoords在run>=水平width或run>=垂直height且已有候选时提前收尾；不保证任意半径组合下全域最近。坐标距方块中心通过origin-.5实现；相等距离保留先候选。getNearestBlockCandidates只按传max_candidates收螺旋前N项，不排序，返回数量，double入口转float。max_candidates/输出数组大小本地未校验；不把这些工具称无限精确球半径搜索

<a id="DIFF-W-150"></a>
## DIFF-W-150 — 世界构造缓存维度底层方块与客户端身份

**原版背景：** isRemote是可写字段；两个构造器没有世界年龄/创建时间客户端参数，也没有底层块政策字段

**R196规则：** isRemote改final由instanceof WorldClient确定；客户端构造新增creation_time和total_time，服务端构造先实例化变块列表再加载WorldInfo。缓存维度bool，has_skylight仅!hasNoSky且is_overworld；underworld_y_offset仅地下120。底层块主世界bedrock，下界/地下mantleOrCore，末地null；metadata地下0/下界1/其他-1

**条件与例外：** isBottomBlock比对块且meta<0作通配；isCeilingBedrock只y>31且bedrock，无维度检查。域/符文radius从provider缓存并校验，校验仅报错不修正；客户端设置dimension/createTime后登记世界、创建provider、光/天气/RNG/菌丝；服务端加载每维总年龄后相同初始化

<a id="DIFF-W-151"></a>
## DIFF-W-151 — 流体混合按整格源与待变流动计划决定黑曜石

**原版背景：** World未有这两个液体混合辅助；原方块自行处理混合

**R196规则：** 仅WorldServer可调用；lava位置先发mixing FX，若isFullLavaBlock(includeMoving=true)且没有目标lavaMoving任意meta的scheduled变块则写obsidian，否则cobblestone。water辅助只验water材质，发FX并写cobblestone

**条件与例外：** 两者忽略setBlock返回值而返回true，表示通过材质分支而不保证写入成功；整格政策归BlockFluid，排期查询131不检查fromID/tick。douseFire仅服务端且现fire才FX+setAir，dousing_entity非null再causeQuenchEffect。doesLavaFlowQuickly仅下界；doesBlockBlockFluids优先always/never标志，否则metadata政策

<a id="DIFF-W-152"></a>
## DIFF-W-152 — 地狱疣只在地狱生长且禁止室外放置

**原版背景：** 原版疣只检查下方soulSand，每次随机tick在stage<3时1/10增级，无维度或室外放置限制，先尝试生长后父类合法性检查

**R196规则：** MITE换BlockPlant父类，放置先拒world.isOutdoors，再父类metadata/光照/支撑政策；光照允许0..15，下方仅slowSand。随机tick先父类，父类已处理则true；非provider.isHellWorld则掉自身种子并清块；地狱内stage<3才1/40增级

**条件与例外：** tickRate200不表示随机tick每200tick触发；返回bool是否处理不同于原void。成熟产量仍2+rand3+fortune>0时rand(fortune+1)，未熟1；新版通过BlockBreakInfo共用掉落服务，不能仅按同数量公式认定事件/概率实现完全相同。metadata有效0..3，stage图标未变

<a id="DIFF-W-153"></a>
## DIFF-W-153 — 床在不适合重生的维度拒用且不再爆炸

**原版背景：** 原版服务端激活床在不可重生维度或hell群系清床并创建size5火焰爆炸；客户端直接true；占用时返回true，sleepInBedAt结果在床方法中发失败消息并设置占用

**R196规则：** MITE要求玩家onGround，否则false；由床脚解析到床头且必须确为头。不可重生/hell群系只发tile.bed.mobsDigging、客户端useButtonDelay并false，不清床/不爆炸。合法维度占用时查inBed+bed_location，有占用者消息并false，陈旧占用仅服务器清；服务端调用tryToSleepInBedAt后返回true

**条件与例外：** 床方法不再读取EnumStatus来发noSleep/notSafe；实际条件、绑定重生点、占用写入与意识状态由EntityPlayer/ServerPlayer负责，WorldServer129负责集体睡眠推进。isValidMetadata仅0..3/8..11，但setBedOccupied仍操作bit4并flags6，不能把有效meta谓词误写为occupied标志被删除

<a id="DIFF-W-154"></a>
## DIFF-W-154 — 床的落点寻找增加高差与可达性并显式维护两半

**原版背景：** 原版醒来落点只在床头/脚两块周围3×3同Y依序搜solidTop支撑、两格非opaque，按skip跳过；邻变缺partner便清并由脚掉bed，创造拆头同步清脚

**R196规则：** MITE可先验证prescribed_pos周围扩大区域，再普通区域，按dy0/-1/+1及两半3×3搜索；支撑需block.isSolid(meta)，脚/头空间可passable(includeLiquid=true)或Door/Ladder。候选需可用physical_reach从身体/眼格到床头/脚的四射线任一通；最后可回落床头/脚上方一格两材质非solid

**条件与例外：** par4<=0才做射线，失败仍--par4；prescribed第一阶段只接受floor指定XYZ（Y用floor(posY+.95)）；可能搜索到液体/门/梯并不等于实际玩家安置已安全验证。放脚tryPlaceBlock自动放头并传test_only；isLegalAt放置期间可跳partner，其余requiresPartner=true且位置由朝向offset，isPartner只同床且头位相反、不检查对方朝向。爆炸拆头会按exploded掉脚，脚爆炸掉stick+silk，普通脚bed、头0

<a id="DIFF-W-155"></a>
## DIFF-W-155 — 地幔与核心方块随机点燃上方可燃邻域

**原版背景：** 原版无MantleOrCore方块类；对应燃烧邻域算法可见静态岩浆随机tick，世界底层按地狱/主世界基岩形成

**R196规则：** MITE新增MantleOrCore两个metadata0/1，构造启用随机tick，不能搬运。每tick先rand3：1/2时沿随机XZ每步±1且Y++走一两步，遇空气且六邻可燃写fire；遇solid终止。rand3==0时围原XZ随机3次，若上空气且下格可燃则写fire

**条件与例外：** 两个子类型共用点火逻辑，没有meta门；updateTick即使写fire也固定false，不能用返回值说明无效果。地形放置/底层语义由Chunk/World150，物品采集和承伤归Block共用规则。registerIcons/getNames/getTextures只有两子类型支持

<a id="DIFF-W-157"></a>
## DIFF-W-157 — 种子右键种植要求耕作技能并让种植优先于进食

**原版背景：** 原版Seeds是Item、SeedFood是旧ItemFood；onItemUse只顶面、两格canPlayerEdit、目标土壤ID匹配且上方air便setBlock并直接减stackSize

**R196规则：** MITE两类均为ItemFood，带seed材料/营养属性。右键用玩家selection射线；开技能时无FARMING直接false。顶面所配土壤且邻格air才委派player.tryPlaceHeldItemAsBlock。点作物/茎或顶面farmland时cancelRightClick并true，避免继续进食

**条件与例外：** 两类hasIngestionPriority固定false，不代表不可食用；Seeds新增component难度25、stack64和plantProduct、堆肥值0。本方法没有原两次canPlayerEdit和直接减栈，权限/消耗/坐标写入归player.tryPlaceHeldItemAsBlock链，不推断被移除。字段crop/soil保持构造保存，无结构字段差异

<a id="DIFF-W-158"></a>
## DIFF-W-158 — 粪肥按蘑菇环境及耕地类型分派并在成功接受时消耗

**原版背景：** 原版无ItemManure独立物品；原版骨粉等肥料在ItemDye中处理

**R196规则：** MITE粪肥对作物/茎转下方土壤；蘑菇若下方farmland转farmland，否则须自身合法，红菇要求草块且室外，其他BlockMushroom要求mycelium且室内。服务端有50%调用fertilizeMushroom，但满足环境即返回true并发manure FX；mycelium/耕地顶面交各自fertilize

**条件与例外：** 右键selection命中且tryFertilizeBlock返回true时客户端挥手，服务端非创造convertOneHeld(null)，蘑菇50%没生长仍消耗。mycelium/耕地实际养分/拒绝条件归已审对应类。tryFertilizeBlock中后置block==mushroomBrown递归分支被前面的instanceof BlockMushroom涵盖，不能把它作为棕菇无条件施土成功通路。particleEffect num0默认4，取刷新块顶+0.15..0.25并Gaussian速度，仅呈现
