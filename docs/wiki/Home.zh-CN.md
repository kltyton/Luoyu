# 落雨（Luoyu）文档首页

[English](Home.en.md)

**落雨（Luoyu）** 是基于 **[LumenFX](https://github.com/kltyton/LumenFX)** `WorldSurfaceOverlay` 接口开发的纯客户端雨景模组，支持 Minecraft **1.20.1、1.21.1、26.1.2、26.2、26.3**（Forge / NeoForge / Fabric）共 10 个目标。

## 文档索引

- **[模组介绍、安装与命令](../../README.md)** — 功能说明、前置要求、`/luoyu` 指令、画质档位与 `LuoyuWaterApi`。
- **[0.1.0 更新日志](../publishing/releases/0.1.0.md)** — 首发版本改动与兼容说明。
- **[MC百科简介](../publishing/mcmod-description-zh.md)** / **[CurseForge 简介](../publishing/curseforge-description-en.md)** — 平台简介文案。
- **[宣传片分镜与封面](../publishing/video/storyboard-and-publishing.md)** — 落雨独立宣传片分镜、B站 / YouTube 文案、署名与 2 套 1080p 封面。
- **[工程架构](../dev/architecture.md)** 与 **[目录结构](../dev/source-layout.md)** — 多目标构建与源码组织。
- **[发布说明](../PUBLISHING.md)** — `verifyDistribution` 与发布任务。
- **[开发环境](Minecraft-Development.zh-CN.md)** 与 **[迁移说明](Migration.zh-CN.md)** — 本地 Gradle 多目标构建指引。

> 如需配置实体动态 PBR 材质（`surface_zones`、`block_merge`、`runoff_outlets`），见 **[LumenFX 实体动态 PBR 指南](https://github.com/kltyton/LumenFX/blob/main/docs/wiki/Entity-Dynamic-PBR-Surface-zh.md)**；如需在落雨中提交自定义水滴或移动遮雨面，使用落雨提供的 `LuoyuWaterApi` 与 `WaterCanopy`。
