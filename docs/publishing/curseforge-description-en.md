<!-- ====================================================================== -->
<!-- ONE-SENTENCE ABOUT / SUMMARY (Paste into CurseForge Summary, <= 256)   -->
<!-- ====================================================================== -->
<!--
Client-side rain mod for MC 1.20.1–26.3 built on LumenFX: swept near-field rain, dripping eaves, one-sided glass beads, splashes, ripples, and shader-ready entity wetness.
-->

# Luoyu (落雨)

A client-side rain, eave drip, and surface wetness mod for Minecraft `1.20.1`–`26.3`, built on [LumenFX](https://github.com/kltyton/LumenFX).

**Client-only.** Drop matching Minecraft-version and loader JARs of **Luoyu** and **LumenFX (`≥ 0.4.8.2` on Minecraft 26.3, `≥ 0.4.7` on earlier versions)** into `mods/` (plus Fabric API on Fabric). Starts automatically at `balanced` quality with no setup required.

---

## Features

- **Collision-Tested Near-Field Rain:** Nearby rain streaks sweep against actual block collision boxes and fluid levels—roofs block rain cleanly and stairs catch drops at their real step heights.
- **Wall Coalescence, Dripping Eaves & Gradual Drying:** Beads touching on exposed walls merge by volume, slide down exterior faces, and hang along lower eave edges. Light showers form sparse drops; heavy rain builds into drop trains and streams. When rain stops or shelter is added above, stored eave water keeps draining while glossy films recede before damp marks dry.
- **One-Sided Window Glazing:** Raindrops gather only on the exposed outer side of glass blocks and panes while staying visible from inside. Works cleanly with connected-texture mods and seamless glass packs.
- **Splashes, Water Ripples & Rain Textures:** Drops splash on solid blocks and ripple across water; detached eave drops re-enter flight collision and splash again below. Ships thin rain streaks and four translucent impact sprites without changing snow, swim splashes, sounds, or weather logic (higher-priority packs override; Forge `1.20.1` lists a separate **「落雨 / Luoyu」** resource pack entry).
- **Vanilla & Shader Support:**
  - Near-field rain, wall beads, eave drips, window glazing, splashes, and water ripples work in **vanilla rendering and shader packs**.
  - Entity wetness, wading waterlines, heat/biome drying, and garment runoff activate with **Iris (or Oculus on Forge `1.20.1`)** and an entity-material shader pack (iterationRP, Photon, Complementary Reimagined, BSL).
- **Addon API:** Exposes `LuoyuWaterApi.emitDrop(...)` and `LuoyuWaterApi.registerCanopySource(...)` (`WaterCanopy`) for mods adding custom droplets or moving rain canopies.

> The transparent and oil-paper umbrellas in the promo video are local filming props and are not included in public downloads.

---

## Commands & Quality Presets

Client-only commands, saved automatically to `config/luoyu/client.json`:

- `/luoyu` — Check current preset and layer toggles
- `/luoyu quality performance|balanced|fine` — Switch preset (`balanced` by default)
- `/luoyu entities on|off` — Toggle entity wetness & garment runoff
- `/luoyu blocks on|off` — Toggle building runoff & near-field rain

| Preset | Radius (blocks) | Max Near-Field Drops / Sec | Max Splashes / Hit |
| :--- | :---: | :---: | :---: |
| `performance` | 7 | 52 | 2 |
| `balanced` (default) | 11 | 112 | 4 |
| `fine` | 14 | 192 | 6 |

---

## Requirements & Supported Versions (`0.0.2`)

- **Required:** **[LumenFX](https://github.com/kltyton/LumenFX) `≥ 0.4.8.2` on Minecraft 26.3, `≥ 0.4.7` on earlier versions** for the same Minecraft version and loader (+ **Fabric API** on Fabric).
- **Minecraft 26.3 Shaders:** Pairs with updated LumenFX to support Iris `1.12+` on both Vulkan and OpenGL; near-field rain and building runoff also work normally without shaders.

| Minecraft | Loaders | Side |
| :---: | :---: | :---: |
| `26.3` | NeoForge, Fabric | Client only |
| `26.2` | NeoForge, Fabric | Client only |
| `26.1.2` | NeoForge, Fabric | Client only |
| `1.21.1` | NeoForge, Fabric | Client only |
| `1.20.1` | Forge, Fabric | Client only |

---

## License

MIT License.
