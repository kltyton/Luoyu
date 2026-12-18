<p align="center">
  <img src="docs/publishing/artwork/luoyu-icon.png" width="140" alt="Luoyu Icon" />
</p>

<h1 align="center">Luoyu (落雨)</h1>

<p align="center">
  <strong>Client-side rain and surface runoff mod for Minecraft, built on LumenFX — swept near-field rain, coalescing wall beads, dripping eaves, one-sided window glazing, ground splashes, water ripples, and shader-ready entity wetness.</strong>
</p>

<p align="center">
  <a href="README.md">简体中文</a> | <strong>English</strong> | <a href="docs/publishing/releases/0.0.2.md">0.0.2 Release Notes</a> | <a href="docs/wiki/Home.en.md">Docs</a> | <a href="https://github.com/kltyton/LumenFX">LumenFX Library</a>
</p>

---

## Installation & Usage

Luoyu is a client-only rain mod built on [LumenFX](https://github.com/kltyton/LumenFX). No server install is needed—it works in both singleplayer and multiplayer.

- **Drop-In:** Place matching **Luoyu** and **LumenFX (`≥ 0.4.8.2` on Minecraft 26.3, `≥ 0.4.7` on earlier versions)** JARs in `mods/` (plus Fabric API on Fabric). Starts at `balanced` quality automatically.
- **Vanilla & Shader Support:**
  - Near-field rain, wall beads, eave drips, window glazing, splashes, and water ripples work in both **vanilla rendering and shader packs**.
  - Entity wetness, wading waterlines, heat/biome drying, and garment drips activate with **Iris (or Oculus on Forge `1.20.1`)** and an entity-material shader pack (iterationRP, Photon, Complementary Reimagined, BSL).

> The umbrellas shown in the promo video are local filming props and are not in public JARs. Third-party mods adding custom canopies or droplet emitters can use Luoyu's `LuoyuWaterApi` and `WaterCanopy`.

---

## Features

- **Collision-Tested Near-Field Rain:** Sweeps against real block shapes and fluid heights so roofs block rain and stairs catch drops on their true treads.
- **Wall Coalescence, Dripping Eaves & Residual Drying:** Touching beads merge by volume, slide down exposed walls, and hang under eaves. Light rain stays sparse; storms build into drop trains and streams. After rain stops or shelter is placed overhead, stored eave water drains gradually while glossy films fade ahead of damp marks.
- **One-Sided Window Glazing:** Drops accumulate only on the weather-exposed face of glass blocks and panes while staying visible from inside. Compatible with connected-texture mods and seamless glass packs.
- **Splashes, Ripples & Rain Textures:** Drops splash on solid blocks and send expanding ripples with central rebounds across water; detached eave drops collide again below. Ships thin rain streaks and four translucent impact sprites without modifying snow, swim splashes, sounds, or weather logic (higher-priority resource packs override; Forge `1.20.1` lists a separate **「落雨 / Luoyu」** entry).
- **Entity Wetness & Garment Runoff:** Tracks rainfall accumulation, wading waterlines with capillary wicking, shelter/heat/biome/sunlight drying, and cuff/hem drips via `wetness.runoff_outlets` and bone sockets—always honoring LumenFX player exclusions.

---

## Supported Versions (`0.0.2`)

All 10 targets require matching **LumenFX `≥ 0.4.8.2` on Minecraft 26.3, `≥ 0.4.7` on earlier versions** (plus Fabric API on Fabric):

| Minecraft | Loaders | Minimum Versions | Java | Optional Entity PBR Shaders |
| :---: | :---: | :--- | :---: | :--- |
| `26.3` | NeoForge / Fabric | NeoForge `>= 26.3.0.64-beta` · Fabric API `>= 0.167.0` | 25 | Iris `1.12+` (Vulkan & OpenGL) + compatible shader pack |
| `26.2` | NeoForge / Fabric | NeoForge `>= 26.2.0.88` · Fabric API `>= 0.161.0` | 25 | Iris + compatible shader pack |
| `26.1.2` | NeoForge / Fabric | NeoForge `>= 26.1.2` · Fabric API `>= 0.155.3` | 25 | Iris + compatible shader pack |
| `1.21.1` | NeoForge / Fabric | NeoForge `>= 21.1` · Fabric API `>= 0.116.15` | 21 | Iris + compatible shader pack |
| `1.20.1` | Forge / Fabric | Forge `>= 47` · Fabric API `>= 0.92.11` | 17 | Oculus (Forge) / Iris (Fabric) + compatible shader pack |

> On Minecraft `26.3`, pairing with updated LumenFX supports Iris `1.12+` on both Vulkan and OpenGL; near-field rain and building runoff also work normally without shaders.

---

## Client Commands & Presets

Saved automatically to `config/luoyu/client.json`:

| Command | Description |
| :--- | :--- |
| `/luoyu` | Show active preset and toggles |
| `/luoyu quality performance` | Lower radius and splash budget |
| `/luoyu quality balanced` | Default balanced preset |
| `/luoyu quality fine` | Wider radius and denser splashes |
| `/luoyu entities on\|off` | Toggle entity wetness & garment runoff |
| `/luoyu blocks on\|off` | Toggle building runoff & near-field rain |

| Preset | Radius (blocks) | Max Near-Field Drops / Sec | Max Splashes / Hit |
| :--- | :---: | :---: | :---: |
| `performance` | 7 | 52 | 2 |
| `balanced` (default) | 11 | 112 | 4 |
| `fine` | 14 | 192 | 6 |

---

## Addon API (`LuoyuWaterApi`)

Mods emitting custom falling droplets or moving rain canopies can use `com.kltyton.luoyu.api.LuoyuWaterApi`:

```java
LuoyuWaterApi.registerCanopySource(sink -> {
    // Submit active WaterCanopy poses once per client tick
});
// Emit a single falling drop on the client thread
LuoyuWaterApi.emitDrop(origin, velocity, 0.006f);
```

---

## Building from Source

Build the matching target in an adjacent `LumenFX` checkout first, pass `-PlumenfxJar=/path/to/lumenfx.jar`, or drop the JAR into the target's `libs/` folder:

```powershell
# Build and verify Minecraft 26.2 NeoForge
.\targets\neoforge-26.2\gradlew.bat --project-dir targets/neoforge-26.2 verifyDistribution

# Build Fabric 1.21.1 with an explicit LumenFX JAR
.\targets\fabric-1.21.1\gradlew.bat --project-dir targets/fabric-1.21.1 -PlumenfxJar="G:\path\to\lumenfx-fabric-1.21.1-0.4.8.2.jar" verifyDistribution
```

See [architecture.md](docs/dev/architecture.md) and [PUBLISHING.md](docs/PUBLISHING.md) for layout and release details.

---

## License

[MIT License](LICENSE).
