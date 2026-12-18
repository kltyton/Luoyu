<p align="center">
  <img src="docs/publishing/artwork/luoyu-icon.png" width="140" alt="落雨图标" />
</p>

<h1 align="center">落雨（Luoyu）</h1>

<p align="center">
  <strong>基于 LumenFX 的 Minecraft 纯客户端雨景模组：近景碰撞雨滴、墙面水珠汇流、屋檐挂珠滴落、玻璃单面留雨、地面飞溅、水面涟漪，以及配光影时的实体淋雨浸湿与衣角滴水。</strong>
</p>

<p align="center">
  <strong>简体中文</strong> | <a href="README.en.md">English</a> | <a href="docs/publishing/releases/0.0.2.md">0.0.2 更新日志</a> | <a href="docs/wiki/Home.zh-CN.md">项目文档</a> | <a href="https://github.com/kltyton/LumenFX">前置运行库 LumenFX</a>
</p>

---

## 安装与使用

落雨基于 [LumenFX](https://github.com/kltyton/LumenFX) 制作，纯客户端运行，单人和多人服都不用在服务端安装。

- **安装即生效**：将同版本、同加载器的 **落雨** 和 **LumenFX（Minecraft 26.3 需 `≥ 0.4.8.2`，其他版本需 `≥ 0.4.7`）** 放入 `mods/`（Fabric 另需 Fabric API），默认 `balanced` 画质直接生效。
- **原版与光影分工**：
  - 建筑水效、屋檐滴水、玻璃留雨、飞溅与水面涟漪**原版渲染和光影都能看**。
  - 实体淋雨反光、涉水水位线、烤火/晴天风干与衣角滴落，需要 **Iris（Forge `1.20.1` 用 Oculus）+ 支持实体材质的光影**（如 iterationRP、Photon、Complementary Reimagined、BSL）。

> 宣传片里的透明雨伞和油纸伞只是本地拍摄道具，不在发行 JAR 里。需要给自定义伞具或顶棚接遮雨和滴水，可以调用落雨自己的 `LuoyuWaterApi` 和 `WaterCanopy`。

---

## 功能说明

- **近景碰撞雨滴**：按飞行轨迹逐段检测方块碰撞箱和液面，屋顶正常遮雨，楼梯按实际阶面高度接雨，不会漏进室内。
- **墙面汇流、屋檐挂珠与停雨余滴**：露天表面水珠接触后按体积合并下滑，挂在檐口蓄水；小雨稀疏，大雨演变为滴串和汇流；停雨或加上方遮挡后，檐口慢慢排空存水，亮水膜先于湿痕退掉。
- **玻璃单面留雨**：只在迎雨的外侧玻璃上聚珠，从屋内往外看同样清晰可见，兼容无缝玻璃包和连接纹理模组。
- **飞溅、水面涟漪与细雨贴图**：砸硬地出飞溅，砸水面出扩散涟漪和中心回弹，檐口落下的水滴会再次触发碰撞；自带细雨丝和四套半透明雨点贴图，不动下雪、游泳水花、音效和天气逻辑，高优先级资源包可覆盖（Forge `1.20.1` 资源包列表里单列「落雨 / Luoyu」）。
- **实体淋雨浸湿与烘干**：追踪降雨蓄水、涉水水位线与毛细浸润、避雨/烤火/干燥群系/晴天烘干，并支持实体材质包的 `wetness.runoff_outlets` 和骨骼挂点；始终服从 LumenFX 客户端的实体关闭和排除规则。

---

## 支持版本（`0.0.2`）

10 个目标均需要同版本、同加载器的 **LumenFX**。Minecraft 26.3 需 `≥ 0.4.8.2`，其余版本需 `≥ 0.4.7`（Fabric 另需同版本 Fabric API）：

| Minecraft | 加载器 | 最低要求 | Java | 可选实体 PBR 光影栈 |
| :---: | :---: | :--- | :---: | :--- |
| `26.3` | NeoForge / Fabric | NeoForge `>= 26.3.0.64-beta` · Fabric API `>= 0.167.0` | 25 | Iris `1.12+`（Vulkan / OpenGL 双后端）+ 兼容光影 |
| `26.2` | NeoForge / Fabric | NeoForge `>= 26.2.0.88` · Fabric API `>= 0.161.0` | 25 | Iris + 兼容光影 |
| `26.1.2` | NeoForge / Fabric | NeoForge `>= 26.1.2` · Fabric API `>= 0.155.3` | 25 | Iris + 兼容光影 |
| `1.21.1` | NeoForge / Fabric | NeoForge `>= 21.1` · Fabric API `>= 0.116.15` | 21 | Iris + 兼容光影 |
| `1.20.1` | Forge / Fabric | Forge `>= 47` · Fabric API `>= 0.92.11` | 17 | Oculus（Forge）/ Iris（Fabric）+ 兼容光影 |

> `26.3` 配套新版 LumenFX 已支持 Iris `1.12+` 的 Vulkan 与 OpenGL 双后端；不开光影时近景雨和建筑水效同样正常生效。

---

## 指令与画质档位

纯客户端指令，自动写入 `config/luoyu/client.json`：

| 命令 | 说明 |
| :--- | :--- |
| `/luoyu` | 查看当前档位和开关状态 |
| `/luoyu quality performance` | 性能档（低配或重度光影） |
| `/luoyu quality balanced` | 均衡档（默认） |
| `/luoyu quality fine` | 精细档（更大半径、更密飞溅） |
| `/luoyu entities on\|off` | 单独开关实体浸湿与衣角滴水 |
| `/luoyu blocks on\|off` | 单独开关建筑水效与近景雨滴 |

| 档位 | 建筑半径（格） | 满雨量每秒近景雨滴上限 | 单次撞击最大飞溅数 |
| :--- | :---: | :---: | :---: |
| `performance` | 7 | 52 | 2 |
| `balanced`（默认） | 11 | 112 | 4 |
| `fine` | 14 | 192 | 6 |

---

## 扩展接口（`LuoyuWaterApi`）

外部模组如需发射自定义下落水滴或注册移动遮雨面（如伞具、顶棚），可直接调用 `com.kltyton.luoyu.api.LuoyuWaterApi`：

```java
LuoyuWaterApi.registerCanopySource(sink -> {
    // 每 tick 提交当前活跃的 WaterCanopy
});
// 发射单颗下落水滴（客户端主线程）
LuoyuWaterApi.emitDrop(origin, velocity, 0.006f);
```

---

## 从源码构建

先在同级 `LumenFX` 仓库构建对应目标，或通过 `-PlumenfxJar=<路径>` 指定对应的 LumenFX JAR（也可放入目标目录的 `libs/`）：

```powershell
# 构建并校验 Minecraft 26.2 NeoForge 发行包
.\targets\neoforge-26.2\gradlew.bat --project-dir targets/neoforge-26.2 verifyDistribution

# 指定 LumenFX JAR 构建 Fabric 1.21.1
.\targets\fabric-1.21.1\gradlew.bat --project-dir targets/fabric-1.21.1 -PlumenfxJar="G:\path\to\lumenfx-fabric-1.21.1-0.4.8.2.jar" verifyDistribution
```

工程结构与发布说明见 [architecture.md](docs/dev/architecture.md) 和 [PUBLISHING.md](docs/PUBLISHING.md)。

---

## 开源许可

[MIT 许可证](LICENSE)。
