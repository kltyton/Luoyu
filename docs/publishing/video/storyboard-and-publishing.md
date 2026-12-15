# 落雨（Luoyu）`0.0.1` 独立宣传片制作指南、分镜脚本与发布文案

> **给视频制作智能体的总指令**：本片只展示 **落雨（Luoyu）** 这款独立客户端雨景模组（基于 LumenFX 的表面供水接口实现）。  
> **严格禁令**：
> 1. **全程禁止出现黑洞、星环、余烬之翼、江上星河等任何粒子特效展示**——那些属于 LumenFX 运行库自己的演示，跟「下雨」无关，绝对不要混进本片！
> 2. **彻底根除旧版啰嗦与人机味**：
>    - **删掉 27.8 秒一动不动的雨势百分比读条**（`4%...100%` 像测试程序不像宣传片）！用干净的短切展现「疏珠 → 滴串 → 急雨」的自然递进；
>    - **删掉前 21 秒致谢墙和满屏小字贴纸**！全片文字轨最多 2 条，单镜标题 2–4 个字，画面已经足够明显的地方**零字幕**；
>    - **默认不放透明伞 / 油纸伞**（因为公开发行包里不包含伞具物品，放进正片容易误导下载玩家；若作者明确要求作片尾 5 秒彩蛋再单独加上）。
> 3. **控制节奏**：全片成片总长控制在 **01:15 – 01:30**（1920×1080，60fps 优先 / 最低 30fps），节奏沉静流畅、不催眠。

---

## 一、核心调性与视听规范

- **定位**：让人看一眼就想装进自己存档的 Minecraft 真实雨景实机短片。
- **声音设计（本片灵魂）**：直接沿用并精剪实录双轨雨声（`江南环境与雨声.wav` + `特效与近景拟音.wav`），**不强行塞吵闹 BGM**；随着画面从微雨、檐滴、隔窗看雨到停雨滴答，让近景水滴落水声、檐下滴落声与轻柔环境雨声自然呼吸（在剪映里留出一条空白音乐轨，方便作者按喜好决定要不要垫极轻的钢琴底音）。
- **对比方式**：用干脆的**左右竖线滑动擦除（Wipe，0.6s 扫过）**替代呆板的长期三栏并排，只对比「原版下雨 vs + 落雨」，不用每次都在屏幕上挂三个长条框！
- **署名放片尾**：片头直接入戏，所有光影、玻璃材质与展示模型署名放在片尾最后 4 秒清爽致谢屏 + 视频简介。

---

## 二、逐镜分镜脚本（目标总长约 `01:22`）

| 镜号 | 时间轴 | 时长 | 画面内容与运镜 | 屏幕文字（极简） | 素材来源（可直接复用 / 建议补录） |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **S01** | `00:00–00:06` | 6.0s | **静谧开场**：从暖灯木窗内望向江南雨庭，樱花、竹影与池塘尽收眼底，细雨打在窗外玻璃上滑出清透水珠 | 00:01.5 淡入大字：`落雨`（下方极小字 `Luoyu · 基于 LumenFX`） | **可直接复用**：`E:\.aaabackup\智能体产物\测试结果\LumenFX\公益Niagara实机\檐雨复剪\三方长版\同机位\实机\hall-wet.mp4` |
| **S02** | `00:06–00:13` | 7.0s | **一刀对比（有无落雨）**：固定檐下机位，00:08 一道竖线干净扫过——左侧空荡原版雨天瞬间变成檐口挂珠、墙面湿润、池面泛起涟漪的雨景 | 顶角极简：`原版` \| `+ 落雨` | **可直接复用**：`...\同机位\实机\rainlift-off.mp4` 与 `rainlift-wet.mp4` 满雨段做 0.6s 滑动擦除 |
| **S03** | `00:13–00:22` | 9.0s | **雨势演进三连切（3s × 3，不放百分比读条！）**：① 细雨初起，瓦檐零星挂珠；② 雨势渐密，檐下形成断续滴串；③ 满庭急雨，多处檐口先后连成水线落入池中 | 左下极简：`由疏入密`（仅第一镜淡出，后两镜无字） | **可直接从 `rainlift-wet.mp4` 精准挑出 3 个最具变化感的 3 秒片段衔接** |
| **S04** | `00:22–00:30` | 8.0s | **檐口微距与落水轨迹**：① 侧面特写看水珠在檐底越聚越大、拉颈脱离（4s）；② 广角看水滴二次落入池塘泛起波纹与回弹（4s） | 左下极简：`檐口积水 · 滴落` | **可直接复用**：`...\同机位\实机\eaves-wet.mp4` + `...\随动\实机\wide-wet.mp4` |
| **S05** | `00:30–00:38` | 8.0s | **玻璃单面留雨**：① 屋内望向窗外做关/开擦除（4s）；② 镜头贴近玻璃迎雨面，看晶莹水珠折射身后的樱花与石桥（4s） | 左下极简：`隔窗观雨` | **可直接复用**：`...\同机位\实机\hall-off.mp4` / `hall-wet.mp4` + `lens-wet.mp4` |
| **S06** | `00:38–00:46` | 8.0s | **不开光影也能玩（原版渲染实机）**：原版无光影画面下，展示碰撞检测近景雨丝（屋檐内完全干爽、楼梯按台阶拦雨）、硬地飞溅与浅池涟漪 | 左下极简：`支持原版渲染` | **建议实机补录 8s**（关掉光影，只装 LumenFX + 落雨，拍屋檐遮挡 + 楼梯接雨 + 水面涟漪，打消玩家“不开光影能不能用”的疑虑！） |
| **S07** | `00:46–00:54` | 8.0s | **实体淋雨与水珠滑落（光影联动）**：漆皮袖口从干到湿（4s，干/湿对比）+ 人物待机、挥臂、起跳时水珠随衣服自然起伏（4s） | 左下极简：`实体淋雨 · 随动水珠` | **可直接复用**：`...\光照与随动\实机\sleeve-dry.mp4` vs `sleeve-wet.mp4`（或 `macro-wet.mp4`）+ `pose-wet.mp4` |
| **S08** | `00:54–01:01` | 7.0s | **原版生物淋雨（铁傀儡）**：干态铁傀儡与淋雨后覆满水膜水珠的铁傀儡干净对比 | 顶角极简：`干燥` \| `淋雨` | **可直接复用**：`...\原版金属\实机\iron-dry.mp4` + `iron-wet.mp4` |
| **S09** | `01:01–01:09` | 8.0s | **雨歇余滴**：雨停放晴，但檐口仍缓缓排出最后几滴存水，墙面水珠原地收小，水膜与湿痕渐淡 | 左下极简：`雨歇 · 余水渐干` | **可直接复用**：`...\同机位\实机\after-wet.mp4`（配最后几声清脆滴水声） |
| **S10** | `01:09–01:17` | 8.0s | **主落版页**：柔和雨后庭院暗场 + 落雨图标 + 极简安装信息 | `落雨（Luoyu）0.0.1`<br/>`纯客户端 · 基于 LumenFX 0.4.7+`<br/>`1.20.1 – 26.3 · Forge / NeoForge / Fabric` | 图标位于 `G:\weituo\code\26.2\落雨\docs\publishing\artwork\luoyu-icon.png` |
| **S11** | `01:17–01:22` | 5.0s | **极简致谢页** | 光影：iterationRP (Tahnass)<br/>资源包与连接纹理：零雾构想 & 无缝玻璃 (零雾〇五Fogg05) · Continuity: NeoForged (PepperCode1 / aspctt)<br/>展示模型：YSM (TartaricAcid) · 快乐的小盛子 (Tu_tou / sheng_zi) | 图形排版页 |

> **关于伞具镜头（可选）**：现有素材 `clearwalk-on.mp4` / `inside-on.mp4` / `parade-on.mp4` 中的透明伞与油纸伞属于**本地拍摄道具**（不包含在公开发行包内）。**默认建议不放入正片**，以免玩家下载后找不到伞；如果作者希望保留作为彩蛋，只放在 `S10` 之后作为独立 6 秒片尾彩蛋，并清楚标注 `拍摄道具（发行包不含伞具）`。

---

## 三、成片质量自检清单（交付前逐条打勾）

- [ ] 全片时长在 `01:15 – 01:30` 内，没有 27.8 秒一动不动的百分比读条镜头？
- [ ] 全片 **0 处** 出现黑洞、星环、余烬之翼等无关粒子特效？
- [ ] 是否拍到了「原版无光影」下的近景雨丝、屋檐遮挡与水面涟漪，让不开光影的玩家直观看到效果？
- [ ] 全片文字简洁克制（最多 2 条文字轨），不堆叠长串说明？
- [ ] 音频干净，雨声与滴水声层次自然、不刺耳不闷？

---

## 四、视频标题与简介（自然人类口吻，可直接复制）

### B站标题备选
1. **【推荐】** `给 MC 做了一个纯客户端下雨 Mod「落雨」：屋檐挂珠滴水、玻璃单面留雨、池面涟漪`
2. `「落雨」MC 纯客户端雨景模组实机演示：近景雨滴碰撞、屋檐滴水、隔窗看雨`
3. `【MC 开源 Mod】落雨：近景雨滴碰撞、屋檐滴水、水面涟漪，不开光影也能正常显示`
4. `MC 纯客户端雨景 Mod「落雨」：檐口滴水、玻璃外侧挂珠与光影实体淋雨实机`

### B站视频简介
```text
戴上耳机听一场真正落到屋檐、窗玻璃和池塘里的 Minecraft 雨。全片实机录制，纯雨声与近景拟音，无背景音乐。

「落雨（Luoyu）」是一个纯客户端真实雨景模组（基于 LumenFX 0.4.7+），不用装到服务器，单人联机都能直接用：
- 真实碰撞近景雨丝：屋顶挡雨、楼梯按台阶接水，不再穿墙进屋。
- 墙面汇流与屋檐滴水：露天墙面水珠相碰会合流下滑，在檐底悬挂滴落；停雨或盖上遮挡后，檐下还会把存水慢慢滴完，湿痕逐渐风干。
- 玻璃单面留雨：只在迎雨的外侧结水珠，待在屋里也能隔着窗看外面的雨滴（无缝窗效果可搭配连接纹理和无缝玻璃材质包）。
- 硬地飞溅与池面涟漪：落到硬地会飞溅，落进水面会荡开涟漪和回弹水珠；以上建筑与近景雨效在原版渲染和光影下都能正常显示。
- 光影实体联动：搭配 Iris（Forge 1.20.1 用 Oculus）和支持实体材质的光影，人物衣服与启用原版实体包的生物也会在雨中自动聚珠、随动作起伏并从衣角滴水。

【安装与快捷命令】
将同版本、同加载器的「落雨」和「LumenFX 0.4.7+」放进 mods/ 即可（Fabric 另需对应 Fabric API），默认均衡画质：
- /luoyu 查看状态
- /luoyu quality performance|balanced|fine 切换性能 / 均衡 / 精细三档
- /luoyu blocks on|off、/luoyu entities on|off 单独开关建筑或实体层

支持版本：Minecraft 1.20.1（Forge / Fabric）、1.21.1 / 26.1.2 / 26.2 / 26.3（NeoForge / Fabric）
前置运行库 LumenFX：https://github.com/kltyton/LumenFX
落雨下载 / 仓库：（发布后补充链接）

【空降】
00:00 隔窗听雨
00:06 原版 vs 落雨同机位对比
00:13 由疏入密：挂珠 → 滴串 → 汇流
00:22 檐口积水滴落与池面涟漪
00:30 玻璃迎雨面特写
00:38 无光影原版渲染实机
00:46 实体淋雨与随动水珠（搭配光影）
01:01 雨歇余滴

【展示素材致谢（第三方光影、玻璃包与模型仅作拍摄展示，不包含在模组内）】
- 落雨（Luoyu）、LumenFX 与雨声拟音：kltyton（https://github.com/kltyton/LumenFX）
- 光影：iterationRP Alpha 0.8.31（Tahnass，https://afdian.com/p/8528f17a8cc611f092db5254001e7c00）
- 材质包：《零雾构想》v5003、《完美 玻璃模型》、《无缝玻璃 100%》（零雾〇五Fogg05，https://space.bilibili.com/350715147）
- 联动模组：Continuity: NeoForged（原作 PepperCode1，移植 aspctt，https://modrinth.com/mod/continuity-neoforged）；Yes Steve Model（TartaricAcid，https://modrinth.com/mod/yes-steve-model）
- 展示角色模型：快乐的小盛子（https://space.bilibili.com/10544873），建模署名 Tu_tou，初音技术支持 sheng_zi；角色版权归属 Crypton Future Media, Inc.
```

**B站推荐标签**：`我的世界` `Minecraft` `MC模组` `下雨` `落雨` `LumenFX` `我的世界光影` `白噪音` `开源项目` `客户端模组`

### YouTube 标题与简介
- **Title**: `Luoyu (落雨) — Realistic Client-Side Rain, Dripping Eaves & Window Droplets for Minecraft (1.20.1–26.3)`
- **Description**:
```text
Put on headphones and listen to real rain in Minecraft — captured live in-game with original rain & foley audio (no background music).

Luoyu (落雨) is a standalone, client-only rain mod built on LumenFX 0.4.7+ (no server installation needed):
• Swept near-field rain that collides with roofs, stairs, solid ground, and water instead of leaking indoors.
• Coalescing wall beads and dripping eaves that transition naturally from sparse beads to drop trains and streams — and keep draining stored water after the rain stops.
• One-sided rain on glass windows, visible from inside looking out.
• Solid splashes, expanding water ripples, and refined rain textures — all working in both vanilla rendering and shader packs.
• Shader-ready entity wetness & animation-following garment drips when paired with Iris (Oculus on Forge 1.20.1) and compatible LabPBR shader packs.

Install matching JARs of Luoyu + LumenFX (>= 0.4.7) in mods/ (+ Fabric API on Fabric).
Commands: /luoyu | /luoyu quality performance|balanced|fine | /luoyu blocks|entities on|off
Supported versions: Minecraft 1.20.1 (Forge/Fabric) and 1.21.1, 26.1.2, 26.2, 26.3 (NeoForge/Fabric).
LumenFX Library: https://github.com/kltyton/LumenFX

[Chapters]
00:00 Rain Through the Window
00:06 Vanilla vs +Luoyu Comparison
00:13 Light Drizzle to Heavy Eave Runoff
00:22 Dripping Eaves & Water Ripples
00:30 One-Sided Rain on Glass Windows
00:38 Vanilla Renderer Showcase (No Shaders)
00:46 Entity Wetness & Animation-Following Droplets (With Shaders)
01:01 After the Rain — Residual Drips

[Showcase Credits (Third-party shaders, glass packs & models are not bundled)]
• Luoyu, LumenFX & rain audio: kltyton (https://github.com/kltyton/LumenFX)
• Shader: iterationRP Alpha 0.8.31 by Tahnass
• Resource packs (Zero-Fog Vision v5003, Perfect Glass Model, Seamless Glass 100%): 零雾〇五Fogg05 (https://space.bilibili.com/350715147)
• Mods: Continuity: NeoForged (PepperCode1 / aspctt); Yes Steve Model (TartaricAcid)
• Showcase model: 快乐的小盛子 (https://space.bilibili.com/10544873), modeling by Tu_tou, tech support by sheng_zi; Hatsune Miku IP belongs to Crypton Future Media, Inc.
```

---

## 五、配套专属 1080p 封面（纯落雨画面，零粒子特效混入）

均已生成于 [`covers/`](covers/) 目录（1920 × 1080 无损 PNG）：
1. **[`luoyu-cover-a-window-cinema.png`](covers/luoyu-cover-a-window-cinema.png)** — 全幅实机「一窗春色」木窗暖灯望雨庭，极简克制大字 `落雨` + 朱红「雨」印（主推）。
2. **[`luoyu-cover-b-rain-detail.png`](covers/luoyu-cover-b-rain-detail.png)** — 双联实机特写（左「玻璃迎雨面水珠与樱花池塘」× 右「屋檐挂珠滴落涟漪」），直观展现核心卖点。
