# Kaleidoscope: ImmersiveEating —— NeoForge → Fabric 移植记录

移植日期：2026-09-24
上游：`https://github.com/MemoryToame/ImmersiveEating` 分支 `neoforge1.21.1`（v1.3.1）
本地快照：~~`D:\云游四海-Mod源码\_upstream-immersiveeating`~~（2026-09-25 已删；需要时按上面的上游 URL 重新 clone）
本工程：`D:\云游四海-Mod源码\immersive-eating-fabric`
产物：`kaleidoscope_immersiveeating-fabric-1.3.1-fabric-1.21.1.jar`（346 KB）

## ★ 我们的开源仓库（2026-09-25 推送）

```
https://github.com/zyp15666-gif/ImmersiveEating-fabric1.21.1
```

- 已推送 `main` 分支，远端 HEAD = 本地 HEAD（`0a7cdb8`），共 9 个提交。
- 入库内容：`src/`（118 文件）+ `tools/` + gradle 包装 + 本文档 + LICENSE/NOTICE，**共 132 文件 / 1.45 MB**。
- 未入库（`.gitignore` 已覆盖）：`build/`、`libs/`、`.gradle/`、`logs/`、`run/`、`*.txt`。
  ⚠️ **`libs/` 被忽略** ⇒ 别人 clone 后**无法直接构建**，需自行补上构建依赖的上游成品 jar。
- ⚠️ **本仓库配了 `--local` 代理**（`http.proxy=http://127.0.0.1:7897`，走 Clash Verge）；
  不开代理时 push/pull 会失败。取消：`git config --local --unset http.proxy`（https 同理）。
- ⚠️ 提交作者是 `PlainCraft Local <plaincraft-local@localhost>`（本机 git 全局配置），
  故 GitHub 上不计入账号贡献图。要改需 rebase 重写历史（会换 commit hash）。

---

## 一、这是什么（先厘清一个容易误解的关系）

```
mod_id      food
mod_name    "Kaleidoscope: ImmersiveEating"      ← 名字里带 Kaleidoscope
作者        XianYue
许可        GNU GPL 3.0                          ← 可自由修改分发
MC          1.21.1                               ← 与整合包同版本
上游 loader  NeoForge 21.1.248
```

**它不是「联动了森罗物语」，而是森罗物语的官方配套扩展。**

证据：自带数据包里 **19 个食物定义，命名空间全部是 `kaleidoscope_cookery`**：

```json
{ "item": "kaleidoscope_cookery:baozi_plate",
  "invisible": [],
  "sounds": { "eating": "food:eat" } }

{ "item": "kaleidoscope_cookery:blaze_lamb_chop",
  "invisible": ["kuaizi"],                     // 吃东西时隐藏「筷子」骨骼
  "sounds": { "eating": "food:eat", "cherry": "food:cherry" } }
```

**关键：联动是数据驱动的**（读 `assets/food/definitions/*.json`），
不是代码耦合 —— 这意味着任何 mod 的物品只要写一份 JSON 就能接入，
不需要改代码。

---

## 二、全部联动点（实测 4 个，不是 2 个）

| 联动对象 | 方式 | 我们整合包 | 处理 |
|---|---|---|---|
| **Kaleidoscope Cookery** | **数据驱动**（JSON 定义）| ✅ 已装 1.4.1.1 | 无需改动 |
| **Punchy** | Mixin 注入 `punchy.config.PunchyConfig` | ✅ 已装 2.7d | **已核实签名，保留** |
| **GeckoLib** | 编译期依赖（动画/模型）| ✅ 已装 4.8.4 | 改用 `modCompileOnly` |
| FirstPersonMod | **反射**调用（可选共存）| ❌ 未装 | 保留逻辑，未装则不触发 |
| ~~v17FatAc~~ | — | — | **就是 Kaleidoscope Cookery 的 Modrinth 项目 ID** |

### Punchy 联动（已核实可用）

```java
@Pseudo @Mixin(targets = "punchy.config.PunchyConfig")
@Inject(method = "isModEnabled()Z", at = @At("HEAD"), cancellable = true, require = 0)
// 手持森罗食物且未在使用中 → 关掉 Punchy，让 ImmersiveEating 接管第一人称
```

**签名核对结果**：Punchy 2.7d 里确实是
`public static boolean isModEnabled()` —— **完全匹配**，联动可直接工作。

`@Pseudo` + `require = 0` 的设计很稳：Punchy 不在或改了方法名，
只会静默失效，不会崩游戏。

---

## 三、移植规模

```
上游：35 个 Java 文件 / 1975 行 / 81 个资源
本移植：36 个 Java 文件 / 2344 行 / 81 个资源
```

**新增 1 个文件、净增约 370 行**（几乎全是注释与适配代码，业务逻辑未改）。

NeoForge API 面**很集中，只有 28 处 import**，分类如下：

| 类别 | NeoForge | Fabric 替代 |
|---|---|---|
| 入口 | `@Mod` + 构造器注入 | `ModInitializer.onInitialize()` |
| 事件总线 | `@EventBusSubscriber` + `@SubscribeEvent` | 各 `*Events` 静态回调 |
| 客户端初始化 | `FMLClientSetupEvent` | `ClientModInitializer.onInitializeClient()` |
| 网络注册 | `RegisterPayloadHandlersEvent` + `PayloadRegistrar` | `PayloadTypeRegistry` + `ServerPlayNetworking` |
| 网络发送 | `PacketDistributor.sendToServer()` | `ClientPlayNetworking.send()` |
| 网络处理上下文 | `IPayloadContext.player()` | 回调直接给 `ServerPlayer` |
| 配置 | `ModConfigSpec` | 自行读写 JSON（Gson） |
| 物品注册 | `DeferredRegister.Items` | `Registry.register(BuiltInRegistries.ITEM, ...)` |
| 按键注册 | `RegisterKeyMappingsEvent` | `KeyBindingHelper.registerKeyBinding()` |
| 资源重载 | `RegisterClientReloadListenersEvent` | `ResourceManagerHelper.registerReloadListener()` |
| 命令 | `RegisterCommandsEvent` | `CommandRegistrationCallback.EVENT` |
| mod 检测 | `ModList.get().isLoaded()` | `FabricLoader.getInstance().isModLoaded()` |

---

## 四、★ 三个真实踩到的坑

### 坑 1：CJK 路径让 `fileTree` 静默匹配不到（本次最大坑）

Gradle 依赖一开始写成从整合包实例取 jar：

```groovy
def instanceMods = file('D:/Minecraft/Plain Craft Launcher 2/.minecraft/versions/【云游四海】WAYFARING/mods')
compileOnly files(fileTree(instanceMods) { include 'geckolib-fabric-*.jar' }.files)
```

**结果：编译报 82 个错误，全是「程序包 `software.bernie.geckolib.*` 不存在」。**

看着像依赖没写对，实际是 **`fileTree` 对含中文的路径匹配不可靠** ——
`compileClasspath` 里**根本没有 geckolib**。

**修法**：把两个 jar 复制进工程内的 `libs/`（纯 ASCII 路径），
用明确文件名引用：

```groovy
def libsDir = file('libs')
modCompileOnly files("${libsDir}/geckolib-fabric-1.21.1-4.8.4.jar")
```

**改完 82 → 5 个错误。**

### 坑 2：依赖 jar 必须用 `modCompileOnly`，不能 `compileOnly`

geckolib-fabric 是**已 remap 的产物**，内部引用的是 **intermediary 名**
（实测 `GeoItem` 里是 `class_1799` / `class_9326` 这类）。

用普通 `compileOnly` 时 Loom **不给它做 remap**，javac 看到 `class_xxx`
无法对应到官方名，于是也报「程序包不存在」—— 症状和坑 1 一模一样，
但根因完全不同。**两个坑叠在一起，很容易误判。**

### 坑 3：`Set-Content -Encoding UTF8` 会写 BOM，导致 settings.gradle 无法解析

```
settings file '...settings.gradle': 1: Unexpected character: '﻿' @ line 1, column 1.
```

`Set-Content -Encoding UTF8` 在 Windows PowerShell 5 下写的是**带 BOM 的 UTF-8**，
Groovy 解析 settings 文件时把 BOM 当成非法字符。

**修法**：写完后去掉前 3 字节，或用 `[System.IO.File]::WriteAllText()`。

**同源问题**：`Add-Content` 还会在文件**中间**插入 BOM 并破坏原有换行 ——
本次 `build.gradle` 被它搞坏过一次，只能整份重写。

---

## 五、Fabric 没有、需要额外 mixin 的三个点

上游依赖三个 NeoForge 事件，**Fabric API 全都没有等价物**，
所以必须自己写 mixin 顶上：

| 上游 NeoForge 事件 | 用途 | 本移植的替代 |
|---|---|---|
| `ViewportEvent.ComputeCameraAngles` | 进食镜头抖动 | **`CameraShakeMixin`** → 拦 `Camera.setup` 的 TAIL |
| `InputEvent.MouseScrollingEvent` | 动画期间锁物品栏 | **`MouseHandlerMixin`** → 拦 `MouseHandler.onScroll` |
| `InputEvent.MouseButton.Pre` | 左键打断 / 右键吃掉 | **`MouseHandlerMixin`** → 拦 `MouseHandler.onPress` |
| `PlayerInteractEvent.RightClickItem` | 右键触发动画 | **`MinecraftUseItemMixin`** → 拦 `Minecraft.startUseItem` HEAD |
| `InputEvent.Key` | 按键触发 + 排障键 | 改为 tick 轮询 `KeyMapping.consumeClick()` + `KeyboardHandlerMixin` 转发排障键 |

**mixin 数：上游 6 个 → 本移植 9 个**（新增 3 个）。

### 相机抖动的一个实现差异

1.21.1 的 `Camera` 只有 `setRotation(yaw, pitch)` 和一个 `rotation` 四元数，
**没有独立的 roll 通道**（上游的 `ComputeCameraAngles` 有 `setRoll`）。
本移植的做法：yaw/pitch 从四元数反解后叠加，roll 用
`rotation().rotateZ(...)` 绕视线轴施加，视觉等价。

---

## 六、其它 1.21.1 API 差异（已修）

| 上游写法 | 本移植 | 原因 |
|---|---|---|
| `new PackMetadataSection(desc, 34)` | `new PackMetadataSection(desc, 34, Optional.empty())` | 1.21.1 多了第 3 个参数 |
| `extends SimpleJsonResourceReloadListener` | 额外 `implements IdentifiableResourceReloadListener` | Fabric 的 `ResourceManagerHelper` 要求它有 `getFabricId()` |
| `KeyMapping(name, KeyConflictContext.IN_GAME, type, key, cat)` | 去掉 `KeyConflictContext` 参数 | 1.21.1 构造器没有这个 NeoForge 专有参数 |
| `Animal.createAnimalAttributes()` | **不适用**（见 hunters 移植文档）| — |

---

## 七、构建与部署

```bash
cd D:\云游四海-Mod源码\immersive-eating-fabric
$env:JAVA_HOME='C:\Program Files\Java\jdk-21'
.\gradlew.bat build -x test --no-daemon --offline --console=plain
```

**离线构建**（项目要求）：GeckoLib / Punchy 走工程内 `libs/`，不联网。

部署位置（三处 SHA-256 一致：`7BD06DE311B6A200`）：
- `D:\Minecraft\Plain Craft Launcher 2\.minecraft\versions\【云游四海】WAYFARING\mods\[森罗物语]沉浸式进食 plaincraft-immersive-eating-fabric-1.3.1.jar`
- `D:\独立mod\MOD跟随更新\森罗物语沉浸式进食\kaleidoscope_immersiveeating-fabric-1.3.1-fabric-1.21.1.jar`

---

## 八、待真机验证

**本记录只证明「编译通过 + 归档 + 部署完成」，尚未在游戏内跑过。**

需要实测：
- [ ] 手持森罗食物（如 `kaleidoscope_cookery:baozi_plate`），按 **U** 是否播吃饭动画
- [ ] **右键**能否触发（配置项 `enableRightClickAnimation`，默认 true）
- [ ] 动画期间**物品栏是否锁住**（滚轮 / 数字键 1-9）
- [ ] **镜头抖动**是否可见
- [ ] **Punchy 共存**：手持食物未使用时 Punchy 是否让位（不打架）
- [ ] 动画结束后**物品是否正常消耗**、是否给碗（包子托盘 / 青团托盘这类）
- [ ] `/immeat config enableRightClickAnimation false` 命令是否生效
- [ ] 无崩溃、无渲染异常

配置文件位置（本移植改为 JSON）：
`config/immersive_eating.json` → `{"immersive_eating":{"enableRightClickAnimation":true}}`

---

## 九、许可

上游是 **GNU GPL 3.0** —— 可自由修改、分发，
但**衍生作品也必须以 GPL 3.0 发布**并保留原作者信息（本移植已在
`fabric.mod.json` 保留作者 `XianYue`，工程内保留 `LICENSE` / `NOTICE`）。

与 Punchy（ARR，闭源）的交互是**运行时 mixin**，未复制其任何代码。

---

## 十、Mixin 挂载点静态核验（已完成）

**9 个 mixin 的注入目标全部逐一核对通过** —— 拿 1.21.1 官方 class 的
`javap -v` 读出编译后 `@Inject(method = [...])` 的**真实注解值**，
再回映射表反查官方名：

| Mixin | 注解里的 intermediary 名 | 对应的官方方法 | 参数 |
|---|---|---|---|
| `CameraShakeMixin` | `method_19321` | `Camera.setup` | ✅ |
| `KeyboardHandlerMixin` | `method_1466` | `KeyboardHandler.keyPress` | ✅ |
| `ClientPackSourceMixin` | `method_45263` | `ClientPackSource.populatePackList` | ✅ |
| `ItemRendererMixin` | `method_23177` | `ItemRenderer.renderStatic` | ✅ |
| `MouseHandlerMixin` | `method_1598` | `MouseHandler.onScroll` | ✅ |
| `MouseHandlerMixin` | `method_1601` | `MouseHandler.onPress` | ✅ |
| `MinecraftUseItemMixin` | `method_1583` | `Minecraft.startUseItem` | ✅ |
| `PlayerRendererMixin` | `<init>` | 构造器（不必 remap）| ✅ |
| `PunchyConfigMixin` | 字符串 `"isModEnabled"` | Punchy 的 public 方法 | ✅ |

**为什么这一步重要**：本工程全部注入都带 `require = 0`
（设计为"挂不上就静默失效"）。如果 Loom 没把这些**私有方法名**
正确 remap 成 intermediary，Mixin 运行时找不到目标，
**不会报错、只是功能不生效** —— 真机上表现为"按 U 没反应"，
极难排查。现已用字节码证据排除这个可能。

**判定依据**：
- 注解值是 `method_xxxxx`（而非 `onScroll` / `startUseItem` 等官方名）
  ⇒ 说明 Loom 已把字符串目标 remap 到 intermediary ✅
- 反查映射表，`method_1598` 的描述符是 `(JDD)V`，
  与本工程 `food$lockScrollDuringAnimation(long, double, double, CallbackInfo)`
  **参数完全一致** ⇒ 不只是名字对，签名也对 ✅

**未覆盖的**：这只能证明 mixin **能挂上**；具体行为（动画是否播、抖动是否可见）
仍需真机验证。


---

## 十一、发现并修复一个潜在 bug（AIR 污染）

### 问题

上游的写法是：

    Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(def.getItem()));
    if (item != null) { init_ItemList.add(item); }     // ← 1.21.1 上【恒为真】

原因：BuiltInRegistries.ITEM 是 **DefaultedRegistry** ——
对未知 id **返回 Items.AIR 而不是 
ull**。
（实测：javap 确认字段类型是 DefaultedRegistry<Item>。）

所以任何解析不到的 id 都会以 **AIR** 的身份混进 init_ItemList。

### 后果（可触发）

消费侧全是 init_ItemList.contains(stack.getItem())
（GameplayEvents / InputEvents / PunchyConfigMixin），
而**空手时 getMainHandItem().getItem() 就是 Items.AIR**
⇒ **空手右键 / 按 U 也会触发吃饭动画**。

### 实测当前是否中招

写了 	ools/verify_definitions.py，把 18 个定义里的物品 id
逐个到实际安装的 kaleidoscope_cookery-1.4.1.1 里核对：

    18 个定义全部命中，0 个缺失

⇒ **当前整合包配置下不会触发**（因为 Kaleidoscope 装着且版本匹配）。
但**换 Kaleidoscope 版本**或**未装**时（定义全部解析失败）就会中招。

### 修法（两层，已实施并字节码验证）

**第一层 —— 数据源过滤**（FoodDefinitionManager）：

    boolean valid = BuiltInRegistries.ITEM.getOptional(itemId).isPresent()
            && item != Items.AIR;
    if (valid) { init_ItemIdList.add(...); init_ItemList.add(item); }

**第二层 —— 消费侧加固**（4 处）：所有 contains(...) 前加 !stack.isEmpty()。

**字节码验证**（remap 后名字变了，但语义可查）：

    method_17966 (ResourceLocation)Optional  = Registry.getOptional   ← 第一层新增 ✅
    method_7960  ()Z                          = ItemStack.isEmpty      ← 第二层新增 ✅

（FoodDefinitionManager 的 pply 里同时能看到
method_10223=get 与 method_17966=getOptional 两次调用，
证明双层判断都编译进去了。）


---

## 十二、修复命令重复注册

### 问题

CommandEvents.register() 原本放在 ClientPlayConnectionEvents.JOIN 回调里 ——
&#34;每次进入世界注册一次&#34;。但 CommandRegistrationCallback.EVENT 是**全局事件**，
对同一事件反复 
egister 会把监听器越堆越多：
**进出几次世界后，同一条 /immeat 命令被注册多遍**，
可能触发 Brigadier 的重复节点异常，或让命令执行多次。

### 修法（两层）

1. **移到 onInitializeClient() 里只调一次**
   —— 该回调本身由服务端 dispatcher 重建时自动触发，不需要我们按世界注册。
2. **CommandEvents.register() 加幂等闸 + synchronized**
   —— private static boolean registered，重复调用直接返回。

### 字节码验证

    private static boolean registered;                    ← 幂等闸 ✅
    public static synchronized void register();           ← 加锁 ✅
    ClientSetup 字节码里 CommandEvents 引用：1 处         ← 不再在 JOIN 回调内 ✅
