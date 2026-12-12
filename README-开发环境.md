# MITE New Era 开发环境

本项目来自 GTNH 官方 [ExampleMod1.7.10 starter.zip](https://github.com/GTNewHorizons/ExampleMod1.7.10/releases/download/master-packages/starter.zip)，拉取日期：2026-12-10。

## 版本

| 组件 | 版本 |
| --- | --- |
| Minecraft | 1.7.10 |
| Minecraft Forge | 10.13.4.1614 |
| MCP mappings | stable 12 |
| Gradle Wrapper | 9.7.1 |
| GTNHConvention | 2.0.33 |
| Gradle daemon JDK | 25（由官方配置自动下载） |

默认启用 Jabel，支持较新的 Java 语法，生成兼容 Java 8 的字节码。编译、反编译和运行任务会按需解析各自的 Java 工具链。

## 命令

在本目录打开 PowerShell，使用项目自带的 Gradle Wrapper：

```powershell
# 初始化、反编译 Minecraft/Forge，获取开发依赖与源码
.\gradlew.bat setupDecompWorkspace

# 编译并执行模板自带的检查
.\gradlew.bat build

# 启动开发客户端
.\gradlew.bat runClient
```

构建产物位于 `build/libs/`。首次初始化需要联网下载 Gradle、Java 工具链、Minecraft、Forge 和 Maven 依赖。

## 可复跑验证与证据

```powershell
python scripts/verify_delivery.py unit --timeout 600
python -m unittest discover -s scripts -p "test_*.py" -v
python scripts/check_docs.py --check-anchors --report build/reports/docs/links.json
```

验证入口逐次保存命令、时间、行为源码清单、日志、XML和JAR副本，输出到 `build/reports/delivery/runs/`，汇总在 `run-manifest.json`。它会拒绝缺失、零用例、失败、跳过及测试期间源码变化；失败/部分报告也保留。按顺序运行，避免多个Gradle进程同时写项目输出。完成代码修改后先运行 `spotlessApply`，再验证冻结的代码。

可选模式为 `server-dev`、`server-obf`、`client-dev`、`client-obf`、`mixin-failure`。客户端会创建实际游戏窗口，主菜单smoke结束后自动关闭。专服模式使用独立 `run/host-tests-runServer` / `run/host-tests-runObfServer`，要求操作者已在相应目录确认Minecraft EULA；脚本不会代为接受。故意失配仅用于专用隔离测试，不应启用在日常游戏配置。

GitHub工作流默认运行unit、工具与文档检查；手动 `workflow_dispatch` 可选择runtime矩阵，并显式确认EULA。专服、Linux Xvfb及混淆运行仍以实际CI报告为准，步骤存在不等于已经运行。归档命令 `python scripts/archive_review.py <新批次名>` 只复制现有证据，不会测试或人工验收；缺全套报告返回2并明确记录。逐功能状态见[验收索引](docs/acceptance/README.md)。

`-PhostTests` 的隔离专服会显式启用 `mitenewera.enableProgressionBridge=true`，验证 rawXp 经验桥接实验；普通运行默认关闭。该实验尚未接管全部生产费用、死亡债务、HUD和在线双端，勿将隔离夹具视作完整可玩进度链。最小内容定义当前只提供查询，尚未注册正式物品或配方；日期接口只读，不接管世界时间推进。

## 初始化验证

2026-12-10 完成模组名称、modid、包名及入口类迁移后，已清理旧输出并执行 `.\gradlew.bat --no-daemon spotlessApply setupDecompWorkspace build --console=plain`，结果为 `BUILD SUCCESSFUL`。Minecraft/Forge 源码准备、模组编译、重混淆和模板检查均已通过。Java 8、17、21、25 工具链已自动缓存到本机 Gradle 用户目录。未启动图形客户端。

Windows 上若 `clean` 提示开发 JAR 被占用，先运行 `.\gradlew.bat --stop`，再单独执行 `.\gradlew.bat --no-daemon clean`，然后重新构建。

## IDE 与项目配置

用 IntelliJ IDEA 打开本目录，按 Gradle 项目导入，使用 Gradle Wrapper，保留 `gradle/gradle-daemon-jvm.properties` 中的 JDK 25 配置。

- `gradle.properties`：模组名称为 `MITE New Era`，modid 为 `mitenewera`，包名为 `com.github.limingzxc.mitenewera`。
- `src/main/java/com/github/limingzxc/mitenewera/`：模组入口 `MiteNewEra` 和客户端/公共代理。
- `src/main/resources/mcmod.info`：模组元数据。
- `dependencies.gradle`：添加模组依赖。
- `repositories.gradle`：添加 Maven 仓库。
- `LICENSE`：MIT 许可证，包含模板上游及本项目作者署名。

项目 GitHub 仓库为 `limingzxc/MITE-New-Era`，主分支为 `main`。此模板提供 Minecraft/Forge 模组开发基础；GTNH 整合包或 GregTech 等模组依赖可按开发目标另外添加。

官方文档：[ExampleMod1.7.10](https://github.com/GTNewHorizons/ExampleMod1.7.10)。
