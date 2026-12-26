# MITE 新纪元 · MITE New Era

将 MITE R196 移植到 Minecraft 1.7.10 / Forge 10.13.4.1614 的独立模组。模组 ID 为 `mitenewera`，使用新存档。GTNH 提供开发工具链。

普通新档以[自制第一把铜镐](docs/R196-移植任务表.md#从出生到首镐)和[全程生存与联机](docs/R196-移植任务表.md#全程生存与联机)为目标。按[验收索引](docs/acceptance/README.md)核对各功能的版本与审核状态。下方铜矿营地提供固定补给，用于单独试玩。

在普通生存世界，空手打掉单格普通高草有 20% 概率得到 1 份[小麦种子](docs/acceptance/C04-03.md)，可在耕地播种。蕨和剪取整株不掉种子。徒手采[砂砾](docs/acceptance/C04-02.md)可得到铜粒，凑齐九粒后按[材料合成](#材料合成)制锭。

## 试玩铜矿营地

Windows 双击 [启动铜矿营地.cmd](启动铜矿营地.cmd)，或运行 `./gradlew -PcopperCamp runObfClient`。首次启动需下方开发环境及网络。会直接进入单人生存地块，存档为 `run/copper-camp/saves/CopperCamp/`。再次启动沿用该档，不重复发放补给。旧的人工测试入口供历史版本使用。

1. 在左边箱子取补给，木棍只取 1 根就够。长按右键，先吃苹果再吃面包。空手点墙上的木牌查看指引。
2. 右击手作台，在左侧按右页摆料。光标带着余料也能左击预览开工，再点一次取消。保持窗口打开，等箭头填满。先做燧石、筋、燧石刀与燧石工具台。放好新台，用橡木原木做板。回手作台把 2 块板上下摆好，做 4 根木棍供铜台和铜镐使用。台面等级不足时可以预览，需换台制作。
3. 挖开左侧砂砾，用箱中铁镐采 4 块铜矿。右击圆石炉正面或侧面，上格放矿，下格放 1 份煤。保持炉口畅通，约 40 秒后取 4 锭。也可右击炉顶逐份投料、空手取锭。用燧石台做铜台，放好后做铜镐，再挖一块铜矿并放回。
4. 把贵重物品放回箱子。进入右侧围栏，空手右击尽头红石灯与僵尸交手。重生后保存退出。重进取回铜镐，再挖刚才放回的矿，核对剩余耐久从 4550 变为 4300。

营地启动模式下，橡木、云杉、白桦和丛林原木需在燧石或铜工具台[计时制板](docs/acceptance/D06-02.md)。把这四种木板中的两块上下摆放，在手作台或工具台[计时制成四根木棍](docs/acceptance/D06-03.md)。制作铜台仍需橡木板。金合欢和深色橡木暂不参与这两步，营地也关闭这两种木材的即时制板、制棍入口。圆石炉输出槽可右键取半，光标已有铜锭时也能取。原版方块漏斗放在炉子正下方可逐件取锭，铜锭经验值待定。固定地块范围见[试玩验收](docs/acceptance/C06-01.md)，材料与工时见[七条制作配方](docs/acceptance/D06-01.md)。

另备普通砂和黏土球可试[圆石炉批量冶炼](docs/acceptance/D03-02.md)。每 4 份砂用木炭出 1 份砂岩，用煤出 1 块玻璃。砂岩可再用煤烧成玻璃。黏土球每批烧出 1～4 块砖。换燃料后要等现有余火用完，换产物前先取空成品。营地模式[关闭原版炉烧砂和黏土球](docs/acceptance/D05-04.md)。

另备两把磨损的普通铜镐，分别放入铜工具台任意两格，左击预览即可[计时合并](docs/acceptance/E04-03.md)。两把镐都须无附魔、无改名和额外标签。背包留一格，完工后得到一把镐，剩余耐久相加至多 4800，不扣经验。

## 材料合成

在营地用手作台，或在普通新档中**空手潜行右击原版工作台**。普通右击仍打开原版界面。按右侧图鉴摆料，左击预览开始计时。再点一次可以取消。

- [金属粒、锭、链和储存块](docs/acceptance/G01-01.md)每组分别放 64、8、8、4 个，包括原版金铁。手作台用九粒合一锭，也可把一块拆成九锭。拆块前给背包留两格空位。
- [合成与升级](docs/acceptance/G01-02.md)用同档或更高的金属台把一锭拆成九粒、九锭合一块。四粒放在九宫格的上、下、左、右可做一条链。手作台也能合并或拆分燧石、绿宝石、钻石、下界石英、玻璃板和黑曜石。
- [原版入口](docs/acceptance/D05-05.md)已关闭金粒与金锭、金铁锭与对应储存块的即时互转。部分高阶原料尚无完整生存来源，可在创造模式取料验证。

## 开始开发

用 IntelliJ IDEA 按 Gradle 项目导入，使用仓库自带的 Wrapper。首次初始化需联网下载依赖与 Java 工具链。Gradle 守护进程使用 JDK 25，Jabel 生成兼容 Java 8 的字节码。

```powershell
# 首次初始化开发源码和依赖
.\gradlew.bat setupDecompWorkspace

# 格式化改动并构建
.\gradlew.bat spotlessApply
.\gradlew.bat build

# 启动开发客户端
.\gradlew.bat runClient
```

JAR 位于 `build/libs/`，开发实例位于 `run/`。Windows 下若 `clean` 提示 JAR 被占用，先运行 `.\gradlew.bat --stop`。工具链配置见 [gradle.properties](gradle.properties)。

## 验证与归档

```powershell
python scripts/verify_delivery.py unit --timeout 600
python -m unittest discover -s scripts -p "test_*.py" -v
python scripts/check_docs.py --check-anchors --report build/reports/docs/links.json
```

按需将 `unit` 换成 `client-dev`、`client-obf`、`server-dev`、`server-obf` 或隔离失配演练 `mixin-failure`。[世界生成验证](docs/acceptance/G04-01.md)使用 `generation-dev` 和 `generation-obf`，每次启动新世界。各模式串行运行，客户端到达主菜单后自动退出。专服需操作者在相应的 `run/host-tests-runServer/` 或 `run/host-tests-runObfServer/` 中确认 Minecraft EULA。

`python scripts/verify_delivery.py camp-obf --timeout 600` 在隔离的集成服新档自动跑营地流程并退出。运行时请让测试窗口自行操作。

[双客户端联机验证](docs/acceptance/E06-01.md)需先依次运行同版 `unit`、`server-obf` 和 `client-obf`。沿用已确认的混淆测试服 EULA，在 `build/pair/` 下新建独立世界和两个客户端目录，仅监听本机。默认场景开启经验桥，关闭代谢桥，包含[大额经验同步](docs/acceptance/B01-03.md)和[死亡回收](docs/acceptance/E03-03.md)。脚本自动登录、操作、停服和重启，运行时请勿干预窗口。

```powershell
.\gradlew.bat --offline --no-configuration-cache -I scripts/pair_runtime.gradle pairRuntime
python scripts/run_pair.py --timeout 300
python scripts/run_pair.py --scenario trial-grid --timeout 300
# 以下场景同时开启经验桥与代谢桥
python scripts/run_pair.py --scenario jump-sync --timeout 300
python scripts/run_pair.py --scenario cold-water --timeout 300
python scripts/run_pair.py --scenario energy-sync --timeout 240
python scripts/run_pair.py --scenario seed-use --timeout 240
```

每次运行的版本、报告、日志和 JAR 副本在 `build/reports/delivery/runs/`。使用 `python scripts/archive_review.py <新批次名>` 归档已有证据，缺少完整报告时返回 2。自动检查和可选运行模式见 [CI 工作流](.github/workflows/build-and-test.yml)。

## R196 移植规划

- [范围与资料来源](docs/reference/README.md) · [移植规划](docs/R196-Forge1710-移植规划.md) · [任务表](docs/R196-移植任务表.md)
- [开发约定](AGENTS.md) · [交付与审核](docs/功能交付与审核.md) · [验收索引](docs/acceptance/README.md)
- [Mixin 补丁登记](docs/patches/A01-mixin-registry.md) · [资源导入与兼容范围](docs/reference/G05-01-resource-import.md)

## 许可证与来源

沿用模板的 [MIT 许可证](LICENSE)，保留上游署名。开发模板来自 [GTNewHorizons/ExampleMod1.7.10](https://github.com/GTNewHorizons/ExampleMod1.7.10)。
