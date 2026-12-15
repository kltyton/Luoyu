# Luoyu (落雨) Documentation

[简体中文](Home.zh-CN.md)

**Luoyu (落雨)** is a client-side rain and runoff mod built on **[LumenFX](https://github.com/kltyton/LumenFX)**'s `WorldSurfaceOverlay` API across Minecraft **1.20.1, 1.21.1, 26.1.2, 26.2, and 26.3** (Forge, NeoForge, and Fabric).

## Documentation Index

- **[Overview, Installation & Commands](../../README.en.md)** — Features, prerequisites, `/luoyu` commands, quality presets, and `LuoyuWaterApi`.
- **[0.0.1 Release Notes](../publishing/releases/0.0.1.md)** — Initial release details and version compatibility notes.
- **[CurseForge Description (EN)](../publishing/curseforge-description-en.md)** / **[MCMod Description (ZH)](../publishing/mcmod-description-zh.md)** — Store descriptions.
- **[Promo Video Storyboard & 1080p Covers](../publishing/video/storyboard-and-publishing.md)** — Standalone Luoyu video storyboard, Bilibili/YouTube copy, credits, and 2 covers.
- **[Architecture](../dev/architecture.md)** & **[Source Layout](../dev/source-layout.en.md)** — Multi-target build and module layout.
- **[Publishing Guide](../PUBLISHING.md)** — `verifyDistribution` and release tasks.
- **[Development Setup](Minecraft-Development.en.md)** & **[Migration Guide](Migration.en.md)** — Multi-target Gradle workflow.

> For authoring entity PBR profiles (`surface_zones`, `block_merge`, `runoff_outlets`), see the **[LumenFX Entity Dynamic PBR Guide](https://github.com/kltyton/LumenFX/blob/main/docs/wiki/Entity-Dynamic-PBR-Surface.md)**. To emit custom drops or submit moving rain canopies, use Luoyu's `LuoyuWaterApi` and `WaterCanopy`.
