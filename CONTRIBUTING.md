# 贡献指南（Contributing Guide）

感谢你关注 **Kaleidoscope: ImmersiveEating (Fabric)**！在提交 Issue 或 Pull Request 前，请先阅读以下说明。

## 许可边界

本项目采用**双许可结构**，提交前请务必确认遵守：

1. **Java 代码与配置**：受 [GPL-3.0-only](LICENSE) 约束，衍生与修改后的代码须保持兼容 GPL-3.0。
2. **美术与动画资源**：`src/main/resources/assets/food/geo/`、`animations/`、`textures/` 受 [CC BY-NC-ND 4.0](LICENSE-ASSETS) 约束（禁止商业用途与分发修改后的美术衍生版，详见 [NOTICE](NOTICE)）。
   - **请勿在 PR 中直接修改或重新分发上述目录下的受限原始美术/模型/动画文件。**
3. **第三方依赖**：`libs/` 下的依赖 JAR（如 GeckoLib 与闭源的 Punchy）仅用于本地编译与运行时兼容测试，请勿提交进 Git。

## 本地开发环境

- **Java**：JDK 21
- **Minecraft / Fabric**：1.21.1 / Fabric Loader `0.19.3` / Fabric API `0.116.15+1.21.1`
- 将 `geckolib-fabric-1.21.1-4.8.4.jar` 与 `punchy-2.7d-fabric-1.21.1.jar` 放入本地 `libs/` 目录后，运行：

```bash
.\gradlew.bat build
```

若改动涉及食物定义或 Mixin 目标，请一并运行仓库内的静态校验脚本（`tools/verify_definitions.py`、`tools/verify_mixins.py`）并附带游戏内实测说明。

## 提交规范

- 保持现有代码注释与移植说明的完整性，不随意删除与变更无关的文档说明。
- 避免将本机绝对路径、个人账号信息或临时构建产物写入提交。
- 在 PR 中清楚描述改动原因、影响范围（客户端 / 服务端 / 联动模组）及验证步骤。
