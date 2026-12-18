<div align="center">

# 🍖 云游四海 · 万象沉浸式进食

### Kaleidoscope: ImmersiveEating (Fabric)

**森罗物语：沉浸式进食（Kaleidoscope: ImmersiveEating）的 Minecraft 1.21.1 Fabric 移植版**——手持菜肴按快捷键或右键即可触发第一人称 GeckoLib 进食动画、关键帧音效、镜头抖动与盘/碗返还。

[![Version](https://img.shields.io/badge/Version-1.3.1--fabric--1.21.1-orange?style=flat-square)](gradle.properties)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62b47a?style=flat-square)](https://www.minecraft.net/)
[![Fabric Loader](https://img.shields.io/badge/Fabric%20Loader-%3E%3D0.16.0-dbd0b4?style=flat-square)](https://fabricmc.net/)
[![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)](https://adoptium.net/)
[![License](https://img.shields.io/badge/License-GPL--3.0%20%2B%20CC%20BY--NC--ND%204.0-lightgrey?style=flat-square)](LICENSE)
[![GitHub Stars](https://img.shields.io/github/stars/My-World-Traveling-the-World/ImmersiveEating-fabric1.21.1?style=flat-square)](https://github.com/My-World-Traveling-the-World/ImmersiveEating-fabric1.21.1/stargazers)
[![GitHub Issues](https://img.shields.io/github/issues/My-World-Traveling-the-World/ImmersiveEating-fabric1.21.1?style=flat-square)](https://github.com/My-World-Traveling-the-World/ImmersiveEating-fabric1.21.1/issues)

[项目说明](#-项目说明与上游致谢) · [核心特性](#-核心特性) · [安装与依赖](#-安装与依赖) · [移植说明](PORT-NOTES.md) · [云游四海主页](https://github.com/My-World-Traveling-the-World)

</div>

---

## 📌 项目说明与上游致谢

- **上游原版**：[MemoryToame/ImmersiveEating](https://github.com/MemoryToame/ImmersiveEating)（`neoforge1.21.1` 分支，`v1.3.1`，原作者 `XianYue`）
- **Mod ID**：`food`（为保持上游数据包、资源路径、语言键与联动判定兼容而保留）
- **当前版本**：`1.3.1-fabric-1.21.1`
- **构建环境**：Minecraft `1.21.1` · Fabric Loader `>=0.16.0`（开发编译 `0.19.3`）· Fabric API `0.116.15+1.21.1` · Java `21`

---

## ✨ 核心特性

- **第一人称沉浸进食动画**：使用 GeckoLib 渲染 18 种预设菜肴的进食动作，并支持按骨骼名称动态隐藏指定部件（例如在食用特定菜肴时隐藏 `kuaizi` 筷子骨骼）。
- **双触发方式**：
  - 按快捷键 **`U`**（`key.food.animation`）主动播放进食动画；
  - 启用 `enableRightClickAnimation` 时，直接**右键**手持预设菜肴即可接管原版食用流程。
- **关键帧音效与镜头反馈**：
  - 动画关键帧自动发送音效包并播放 `food:eat`、`food:cherry`、`food:soup`；
  - 内置弹簧阻尼镜头抖动（`CameraShake` + `CameraShakeMixin`）与手持物品惯性/跳跃/下蹲动态（`HeldItemMotion`）。
- **动画锁定与交互保护**：播放期间锁定当前快捷栏槽位（拦截滚轮切换、`MouseHandlerMixin` 拦截右键并支持左键主动打断），切换界面或切出第一人称时自动安全复位。
- **数据驱动扩展**：通过 `assets/food/definitions/*.json` 定义物品、隐藏骨骼与关键帧音效；`FoodDefinitionManager` 在 1.21.1 上使用 `BuiltInRegistries.ITEM.getOptional(...)` 与 `Items.AIR` 双重校验，防止未安装联动模组时出现空手误触发。
- **特殊菜肴返还映射**：`UniqueItem` 支持包子类托盘食物消耗后返还对应单品（如 `baozi_plate` → `baozi`、`qingtuan_plate` → `qingtuan`）。

---

## 🧭 动画触发流程

```mermaid
flowchart LR
    A["手持已定义菜肴"] --> B{"触发方式"}
    B -->|"按 U 键 (InputEvents)"| C["锁定快捷栏槽位并发送 AnimationPacket"]
    B -->|"右键 (GameplayEvents / MinecraftUseItemMixin)"| C
    C --> D["服务端校验并驱动 GeckoLib 进食动画"]
    D --> E["关键帧音效 + 镜头抖动 + 惯性位移"]
    E -->|"左键打断 / 切出第一人称"| F["发送 StopAnimationPacket 并解锁槽位"]
    E -->|"动画自然结束"| G["发送 FinishUsePacket 完成食用与返还"]
```

---

## ⚙️ 配置、快捷键与命令

### 配置文件

配置文件位于游戏目录下的 `config/immersive_eating.json`（首次加载自动生成）：

```json
{
  "immersive_eating": {
    "enableRightClickAnimation": true
  }
}
```

| 配置项 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `immersive_eating.enableRightClickAnimation` | `boolean` | `true` | 是否允许右键直接触发沉浸式进食动画 |

### 快捷键

| 键位 | 翻译键 | 分类 | 说明 |
|---|---|---|---|
| `U` | `key.food.animation` | `key.categories.food`（沉浸式品尝） | 手动触发主手菜肴的进食动画 |

### 命令（需要 OP 权限等级 2）

```text
/immeat config enableRightClickAnimation <true|false>
```

命令通过 `CommandEvents` 做全局幂等注册，修改后即时生效并写回 `config/immersive_eating.json`。

---

## 🔗 依赖与模组联动

| 模组 | 关系 | 版本要求 | 说明 |
|---|---|---|---|
| Fabric Loader | 必需 | `>=0.16.0`（推荐 `0.19.3`） | Mod 运行框架 |
| Fabric API | 必需 | `*`（开发用 `0.116.15+1.21.1`） | 网络负载、按键、资源重载与命令 API |
| GeckoLib | 必需 | `>=4.8.0`（测试 `4.8.4`） | 菜肴 3D 模型与关键帧动画渲染 |
| Kaleidoscope Cookery (`kaleidoscope_cookery`) | 推荐 | `*` | 数据驱动目标菜肴来源（内置 18 份定义均指向该命名空间） |
| Punchy (`punchy`) | 兼容 | `*` | 通过 `@Pseudo` `PunchyConfigMixin` 在手持菜肴且未使用时临时让出第一人称手部控制 |
| FirstPersonMod (`firstperson`) | 兼容 | `*` | 通过 `FirstPersonModEvents` 反射 `FirstPersonAPI` 在持握/进食期间临时切回原版手臂渲染 |

---

## 🛠️ 从源码构建

本仓库将编译期本地 JAR 置于 `.gitignore` 忽略的 `libs/` 目录中（不随仓库分发第三方或闭源依赖）。克隆后请自行准备依赖文件：

1. 安装 **JDK 21**。
2. 在工程根目录创建 `libs/`，放入与 `build.gradle` 对应的依赖 JAR：
   - `libs/geckolib-fabric-1.21.1-4.8.4.jar`
   - `libs/punchy-2.7d-fabric-1.21.1.jar`
3. 执行构建：

```bash
# Linux / macOS
./gradlew build

# Windows PowerShell
.\gradlew.bat build
```

构建产物位于 `build/libs/`（如 `kaleidoscope_immersiveeating-fabric-1.3.1-fabric-1.21.1.jar`）。

---

## 📚 更多文档

- [NeoForge → Fabric 移植说明](PORT-NOTES.md)
- [贡献指南](CONTRIBUTING.md)
- [代码许可 GPL-3.0](LICENSE) · [美术资源许可 CC BY-NC-ND 4.0](LICENSE-ASSETS) · [版权声明](NOTICE)

---

## 📄 许可协议

- **Java 源代码**：采用 [GNU GPL v3.0](LICENSE) 开源许可。
- **美术与内容资源**（`src/main/resources/assets/food/geo/`、`animations/`、`textures/`）：版权归 **Immersive_Eating Team** 所有，采用 [CC BY-NC-ND 4.0](LICENSE-ASSETS) 许可（详见 [NOTICE](NOTICE)）。
---

## 🧩 云游四海生态

本项目属于 **[云游四海（PlainCraft）](https://github.com/My-World-Traveling-the-World)** Minecraft 1.21.1 Fabric 开源模组生态：

- 🌏 **[云游四海组织主页](https://github.com/My-World-Traveling-the-World)** — 全生态 44 个公开模组/组件索引与世界生成架构总览
- 🔌 **[PlainCraft-Worldgen-API](https://github.com/My-World-Traveling-the-World/PlainCraft-Worldgen-API)** — 公共世界生成与负载协同前置契约（`roadweaver_api`）
- 🌊 **[Streams-Reflowing](https://github.com/My-World-Traveling-the-World/Streams-Reflowing)** → 🏯 **[PlainCraft-Great-Wall](https://github.com/My-World-Traveling-the-World/PlainCraft-Great-Wall)** → 🛤️ **[Roadweaver-Remastered](https://github.com/My-World-Traveling-the-World/Roadweaver-Remastered)** — 主世界严格串行生成核心三部曲
