# MITE 新纪元 · MITE New Era

将 MITE 移植到 Minecraft 1.7.10 Forge 的模组项目。使用 GTNH 官方模板提供开发工具链。

## 项目信息

| 项目 | 配置 |
| --- | --- |
| 模组名称 | MITE New Era |
| Mod ID | `mitenewera` |
| Java 包名 | `com.github.limingzxc.mitenewera` |
| 入口类 | `MiteNewEra` |
| Minecraft | 1.7.10 |
| Forge | 10.13.4.1614 |
| 作者 | limingzxc |
| 仓库 | [limingzxc/MITE-New-Era](https://github.com/limingzxc/MITE-New-Era) |

## 开始开发

克隆仓库，用 IntelliJ IDEA 打开项目，按 Gradle 项目导入并使用自带的 Gradle Wrapper。Gradle daemon 使用 JDK 25，编译和运行所需的 Java 工具链会自动解析；默认通过 Jabel 生成兼容 Java 8 的模组字节码。

```powershell
# 首次初始化开发源码和依赖
.\gradlew.bat setupDecompWorkspace

# 构建并执行格式与静态检查
.\gradlew.bat build

# 启动开发客户端
.\gradlew.bat runClient

# 自动修复代码格式
.\gradlew.bat spotlessApply
```

构建产物位于 `build/libs/`，开发客户端工作目录为 `run/`。

## 代码与资源

- `src/main/java/com/github/limingzxc/mitenewera/`：模组入口及客户端/公共代理。
- `src/main/resources/mcmod.info`：模组元数据。
- `src/main/resources/assets/mitenewera/`：后续新增材质、语言等资源的位置。
- `gradle.properties`：项目与工具链配置。
- `dependencies.gradle`、`repositories.gradle`：依赖及仓库配置。

版本号由 GTNH 构建插件根据 Git 提交或标签生成。GitHub Actions 会在推送 `main` 和提交 PR 时构建项目，产出 JAR 作为工作流附件。

更多环境信息见 [开发环境说明](README-开发环境.md)。

## R196 移植规划

- [Forge 1.7.10 移植规划](docs/R196-Forge1710-移植规划.md)：实现结构、阶段、兼容范围和验收标准。
- [开发任务表](docs/R196-移植任务表.md)：按依赖拆分的任务与放行证据。
- [功能交付与审核](docs/功能交付与审核.md)：每项功能须通过测试代码与人工审核，附逐功能验收模板。
- [R196 设计参考资料](docs/reference/README.md)：用户提供的规则资料及来源说明。

## 许可证与来源

沿用模板的 [MIT 许可证](LICENSE)，保留上游署名。开发模板来自 [GTNewHorizons/ExampleMod1.7.10](https://github.com/GTNewHorizons/ExampleMod1.7.10)。
