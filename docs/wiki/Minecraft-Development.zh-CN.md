# Minecraft Development：安装与创建工程

[English](Minecraft-Development.en.md) · [Wiki](Home.zh-CN.md)

本教程对应 IntelliJ IDEA 2026.3.0.1（构建号 263.7307.353）、Minecraft Development 2026.3-1.9.1 和 KltytonTemple 1.6.1。当前 ZIP 兼容 IDEA 262 及以上版本，不锁定单一发行分支上界；如后续 IDEA 平台出现不兼容 API 变更，再按目标版本重新构建扩展。

KltytonTemple 是 Minecraft Development 的附加扩展。原有 Forge、Fabric、NeoForge、MultiLoader、Architectury 模板仍可使用。

## 1. 准备

- 已安装 Minecraft Development，并启用 IDEA 的 Gradle 支持。
- IDEA 中注册 Java 21；涉及 Minecraft 26.x 的目标还需要 Java 25。
- KltytonTemple 仓库已经下载到本机。下面的“模板目录”指这个仓库，不是准备新建的模组目录。

扩展源代码在 `integrations/idea-plugin`，本地生成的安装包在：

```text
integrations/idea-plugin/build/distributions/KltytonTemple-IDEA-1.6.1.zip
```

需要自行构建扩展时，使用模板的 Java 25 Wrapper。两个参数分别指向 IDEA 安装目录和 Minecraft Development 插件目录：

```sh
./targets/neoforge-26.1.2/gradlew -p integrations/idea-plugin buildPlugin \
  -PideaHome=<IDEA安装目录> \
  -PminecraftDevHome=<Minecraft Development插件目录>
```

Windows 使用该目录内的 `gradlew.bat`。构建的是 IDEA 扩展，不会编译游戏目标。

## 2. 安装 KltytonTemple 扩展

1. 打开 IDEA 的“设置”。
2. 进入左侧“插件”，选择“已安装”页签。
3. 点击页签右侧的齿轮，选择“从磁盘安装插件”。
4. 选择上面的 `KltytonTemple-IDEA-1.6.1.zip`。选择 ZIP 本身，不需要解压，也不要选择 Minecraft Development 的 JAR。
5. 按 IDEA 提示应用。若明确要求重启，先保存正在编辑的工程，再重启。
6. 在已安装列表中搜索 `KltytonTemple`，确认扩展启用。

KltytonTemple 需要 Minecraft Development。依赖未安装或被禁用时，先恢复该依赖，再启用 KltytonTemple。

## 3. 添加模板仓库

扩展提供版本选择和目标关联；模板仓库提供生成工程所需的文件。二者都需要配置。

1. 打开“设置”，在设置搜索框输入 `Minecraft Development`。
2. 进入 Minecraft Development 的设置页，找到项目创建区域的模板仓库列表。英文界面中的名称为 `Project Template Repositories`。
3. 点击列表的“+”，添加一个仓库。
4. 名称填写 `KltytonTemple`，Provider 选择 `Local`。
5. 路径选择模板仓库下的 `integrations/minecraft-development/templates`。
6. 应用设置。保留原来的 `Built In` 仓库；不需要删掉原模板。

路径应指向包含 `.mcdev.template.json` 和 `assets` 的目录。例如模板仓库在 `D:/Projects/KltytonTemple`，则填写：

```text
D:/Projects/KltytonTemple/integrations/minecraft-development/templates
```

不要填仓库根目录、`assets` 子目录或将来新工程的位置。已经有同一路径的 Local 条目时，检查现有条目即可，不要重复添加。

## 4. 创建工程

1. 使用“文件 → 新建 → 项目”。
2. 左侧选择 `Minecraft`。选择新版向导；不要选择 `Minecraft (Old Wizard)`。
3. 选择 Mod 组和 `KltytonTemple` 模板。
4. 填写工程名称和位置。这是新工程的目录，与前面的模板目录分开。
5. 在左侧填写 Mod ID、显示名称、作者、描述、许可证及构建坐标。描述框会自动折行显示，内容仍使用单行文字。
6. Gradle 根控制工程使用 Java 21。各目标的游戏编译 Java 和 Gradle Java 独立维护。

向导默认按左右各半布局：左侧是 Mod 信息、版本选择、构建坐标和 JDK，右侧是已选择的目标。可拖动分隔条调整宽度；左侧配置和右侧目标表分别滚动。窗口缩放保留手动调整后的分隔位置。

```mermaid
flowchart LR
    L["左侧：Mod 信息与版本选择"] --> A["添加目标"]
    A --> R["右侧：目标表格"]
    R --> C["创建工程"]
```

“Gradle 脚本语言 / Gradle script language”决定生成的构建脚本：选择 `Groovy (.gradle)` 或 `Kotlin DSL (.gradle.kts)`。这个选项同时覆盖根工程、各目标、settings、buildSrc 构建脚本和公共构建约定。KTS 工程仍然共享同一份 common，也使用相同的构建、运行和发布任务。

创建后，KTS 工程的根目录应只有 `build.gradle.kts`、`settings.gradle.kts`；各目标同样只保留对应的 KTS 文件，不会同时留一套 Groovy 入口。后续使用 addTarget 时会沿用这个选择。`temple_build_dsl` 记录在根 gradle.properties 中；只改这个属性不会自动改写已有工程的脚本。

Mod ID 用小写字母、数字和下划线，如 `temple_demo`。Java 包名使用自己的命名空间，如 `io.github.kltyton.templedemo`。不要保留示例 group 或把模板自己的 modid 当成产品 ID。

## 5. 选择版本和加载器

版本区域先加载官方目录。“界面语言 / Language”可选择“简体中文”或“English”，目标区域的文字随选择切换。下载完成后：

1. 在“Minecraft 版本 / Minecraft version”下拉列表选择版本。
2. “加载器 / Loader”只列出该版本有可用构建蓝图和官方数据的加载器。
3. 在“加载器版本 / Loader version”选择版本；Fabric 还要选择“Fabric API 版本”。字段旁的数字是当前筛选后的选项数量。带“推荐 / Recommended”的版本默认推荐，但历史版本仍可选择。
4. Java 要求自动显示，无需手填 Java 或 Gradle 数字。
5. 点击“添加目标 / Add target”，把这个组合加入右侧表格。兼容版本和 Java 元数据尚未读完时按钮不可用。
6. 同一个 Minecraft 需要第二个加载器时，切换 Loader 后再添加。
7. 多版本工程重复上述步骤。表格中的每一行就是一个目标。
8. 删除某行时选中它，再使用“移除所选目标 / Remove selected”。至少保留一个目标。
9. 在表格上方的“默认编辑目标 / Default editing target”下拉框选择主要开发组合。这里只列出已添加的目标；例如选择 `neoforge-26.2`，首次导入的 common 就使用它的 Minecraft、NeoForge 和 Java 环境。这个选择同时写入根默认值和本地选择记录，不会被生成器重置成列表第一项。删除默认目标后会改选剩余列表的第一项，可再次手动选择。

例如要维护 Fabric 和 NeoForge 的 1.21.1：先添加 `1.21.1 + fabric`，再添加 `1.21.1 + neoforge`。这会生成两个独立目标，而不是两个共用依赖的假模块。

“刷新版本目录 / Refresh versions”重新下载目录，不会改写已加入表格的组合。“显示预发布版本 / Include preview versions”控制 Loader/API 的 beta、alpha、RC 等选项，不会将历史正式版隐藏。Minecraft 列表当前提供构建管线覆盖的 1.17 起正式版本；Forge 新旧构建世代分别处理。九个基线样例不是可选版本总数。

| 字段 | 数据来源与筛选 |
| --- | --- |
| Minecraft、Java | Mojang version manifest 与该版本的 Java 元数据 |
| Fabric Loader | Fabric Meta 的 `/v2/versions/loader/<minecraft>`，保留完整兼容列表 |
| Fabric API | Modrinth 上 Fabric 官方项目的版本 API，按 `game_versions` 精确过滤 |
| Forge | Forge Maven 的版本目录，按 Minecraft 分组 |
| NeoForge | NeoForge Maven 的版本目录，按 Minecraft 分组；预发布项按复选框筛选 |

这些来源提供发布记录。蓝图负责生成对应世代的构建入口，已有游戏代码仍需适配；目录中出现一个版本不代表该版本已通过本工程构建。网络失败会显示读取失败，工具链区域的错误详情提示保留具体 HTTP/URL 或异常，便于检查 IDEA 代理与对应服务。

## 6. 导入全部 Gradle 目标

创建后打开新工程，等待根 Gradle 工程加载。扩展读取 `temple_idea_project=true` 与目标配置，把每个目标关联为独立 Gradle 工程。

已有工程需在根 `gradle.properties` 中设置 `temple_idea_project=true`。扩展会监听根标记和目标配置的变化；安装或更新扩展后重新打开工程，使当前工程加载新的关联监听器。

JDK 按各目标的 `gradle_java_version` 选择。缺少某个版本时，该目标会保留待关联状态，其余目标继续处理。在“项目结构 → SDK”注册所需 JDK 后，扩展会重新尝试关联；目标配置改变 Java 版本时，也会重新检查已有选择。

在 Gradle 窗口使用“同步所有 Gradle 项目”。同步结束后应同时看到根工程和各目标；每个 `targets/<loader>-<minecraft>` 都应具有对应模块和源码类路径。

`select_<target>` 同时选择默认构建目标与 common 的编辑环境。执行选择后，再同步全部 Gradle 工程；common 的补全、类型检查和 Java 使用选定目标的 SDK，其他目标仍保留关联。

扩展还会把其他 compat 目录登记到适用目标的 common 源集模块。例如共享 main 选用 NeoForge 26.2 时，Forge 适配目录仍使用适用的 Forge SDK。每个目录只有一个源码所有者，扩展在每次同步后更新归属和模块依赖。新增适配目录后同步 Gradle，让源目录模型包含新目录。已有工程升级时，共享构建约定和 common 构建脚本也应同步更新；只更新扩展 ZIP 不会改写模组工程的构建文件。

如果出现“源码目录需要处理”通知，先看具体类别：

| 提示 | 处理 |
| --- | --- |
| 模型缺失或过期 | 同步所有目标；旧 schema 也需要重新导出 |
| 模型无效 | 根据目标名和错误定位配置，检查 common 的源层导出和项目路径 |
| common 模块尚未导入 | 先解决该目标的 Gradle 导入错误和 JDK 关联 |
| 没有目标使用此目录 | 检查 common 的实际选择条件；反复刷新不能给未接入分支创造目标 |
| 同一目标重复 Java 路径 | 检查适配条件是否互斥，避免同时选择同名实现 |

模型和模块未全部就绪时，扩展保留上一次完整的源码归属，避免跨目标转移做到一半。`verifySourceLayout` 可输出完整问题清单及目标源码根；它不会替你同步或构建。目录和职责分类按[源码目录规则](../dev/source-layout.md)维护。

每个目标使用自己的 Wrapper 和 Gradle Java。Java 21 与 Java 25 可以同时出现在同一工程中；不要为了同步把所有目标的 Wrapper 或 Java 改成同一个版本。

## 7. 日常开发

完整任务和配置见 [README](../../README.md)。Gradle 窗口和命令行执行的是同一组任务。

- 构建指定目标：`build_<target>`。
- 检查已有发行包：`verify_<target>`。
- 客户端、服务器、datagen：使用对应目标任务，并按工程当前验收范围执行。
- 添加目标：根任务 `addTarget`，使用相同的版本表格。
- 发布：对应平台任务打开表单，凭据只交给当前发布进程。

共享源码不等于共享游戏 API。升级目标之后，仍要处理对应版本的代码差异。

直接通过 Gradle `createProject` 创建工程时，同样使用这张目标表格。Mod 许可证有常用选项，也允许填写其他有效许可证；新工程目录右侧的“浏览”可选择父目录并指定新目录名称。生成器拒绝覆盖已经存在的目录。扩展开发源码和向导资产留在模板仓库，不会复制进新模组工程。

## 8. 常见问题

| 现象 | 检查位置 |
| --- | --- |
| 新建项目里没有 KltytonTemple | 扩展是否启用；Local 路径是否直接包含描述符 |
| 提示未知 `kltyton_targets` 属性 | KltytonTemple 扩展未加载或版本不匹配 |
| 版本目录下载失败 | 当前网络、IDEA 代理及官方仓库连接；使用 Refresh versions |
| 某个 Loader 不在列表 | 官方数据与蓝图范围是否覆盖该 Minecraft |
| 添加时提示目标已存在 | 修改现有目标配置或选择其他组合，不覆盖旧目标 |
| 只看到根/buildSrc 模块 | 检查 marker、扩展与目标关联，然后同步全部工程 |
| 某目标同步失败 | 读取该目标第一段错误，核对它的 JDK、Wrapper、仓库和依赖 |
| 新版本生成后不能编译 | 检查该版本 API 和构建插件适配，生成成功不等于代码跨版本兼容 |

同步结果以实际目标模块和各自的源码类路径为准。游戏启动和每个新增版本组合的构建仍需各自验收。
