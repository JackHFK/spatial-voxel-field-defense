# 格点阵地 · Voxel Field Defense (PICO Spatial)

一款面向 **PICO Space OS / PICO Spatial SDK 6.3.4** 打造的原生混合现实（MR）3D 体素桌面放置塔防游戏。

游戏将一块 **200 × 50 × 100** 的实时体素沙盘自然立于空间桌面之上：点击启动后沙盘以物理缓动平铺展开，中央三段式体素炮塔自动迎击来自四方的战术敌群；支持**三段垂直拆解工坊**、**50 张肉鸽波间构筑卡牌**、**12 件跨轮回全局遗物**、**每日无尽增量试炼**、**双层长线轮回（纪元跃迁 / 奇点重构）**，以及**桌角微缩伴随挂机**。

---

## 核心特性

- **原生 90 Hz 体素引擎与 3D 特效**
  - 实时 16³ 分块网格更新（`Field.kt` / `ChunkMeshes.kt`），全流程 ECS `System.update` 驱动，零主线程阻塞。
  - 池化零 GC 3D 霓虹战斗特效（`SpatialProps.kt`）：炮口闪焰、三元素光束与链雷、扩散冲击波环、暴击星芒柱、大招双环冲天光柱、首领蓄力脉冲红环与平滑延迟扣血 3D 头顶血条。
- **纯空间化 UI（100% PICO SpatialUI，零 Material3）**
  - 紧致贴底前缘底座与 18 项展开战术盘，支持自由钉选 0~3 项前排快捷槽。
  - 交互全量适配 PICO 原生眼动高光（`spatialHoverEffect`）与点击弹簧回弹，所有胶囊/图标按钮保持固定尺寸防跳动。
  - 内置 6 步渐进式空间教程清单与一键永久跳过。
- **肉鸽构筑与长线放置养成**
  - **50 张独立肉鸽卡牌**（44 张普通/稀有/史诗/高风险契约 + 6 张金色跨段超频），战斗左下角实时展示已获构筑状态图标，点击可展开全量构筑总览弹窗。
  - **12 种战术敌怪与 4 大战区首领**（含护盾、滑行冲刺、裂变母体、远程激光及首领双极性切换），配有空间图鉴与克制指引。
  - **离线巡逻与 3D 玻璃收集箱**：完整覆盖冷启动与头显息屏热唤醒离线结算、15 秒自动存档与切后台同步落盘。

---

## 技术栈与构建要求

| 项目 | 配置 |
|---|---|
| Platform | PICO Spatial SDK `6.3.4` (`com.pico.spatial:bom:6.3.4`) |
| Application ID | `com.voxelfield.defense` |
| Gradle Wrapper | `8.13` |
| Android Gradle Plugin | `8.13.2` |
| Kotlin | `2.1.20` (Compose Compiler Plugin) |
| compileSdk / targetSdk / minSdk | `35` / `35` / `35` |
| ABI | `arm64-v8a` |
| Java / Kotlin Target | JDK 11（云端兼容 JDK 17 构建） |

> 本工程遵循 [PICO Vibe Lab Android Spatial 提交规范](https://developer-cn.picoxr.com/document/distribute/pico-vibelab-requirements/)：
> - 仓库根目录即为 Android Gradle 工程根目录，仅包含单一 `:app` Application module。
> - 全部依赖均来自公开 Maven 仓库（`google()`、`mavenCentral()`、`gradlePluginPortal()`、`https://artifact.bytedance.com/repository/Volcengine`）。
> - `gradle.properties` 不写死 `org.gradle.java.home`；`release` 构建不内置签名配置，由 PICO Vibe Lab 平台统一签名。

---

## 本地构建与测试

### 前置环境
- **JDK 17 或 JDK 21**（若本机默认 JDK 为 24+，构建时通过环境变量指定 `JAVA_HOME`，请勿写入 `gradle.properties`）
- **Android SDK**（API 35）

### 常用命令

```bash
# 运行全部 JVM 单元测试（19 项核心数值、肉鸽、离线收益与体素引擎测试）
./gradlew :app:testDebugUnitTest

# 构建 Debug APK（含开发调试预设切换条）
./gradlew :app:assembleDebug

# 构建 Release APK（PICO Vibe Lab 终验命令：产出唯一 release APK，自动关闭调试预设）
./gradlew assembleRelease
```

Release 产物输出路径：`app/build/outputs/apk/release/app-release-unsigned.apk`

---

## 目录结构

```text
.
├── app/
│   ├── build.gradle.kts                 # 应用构建脚本（arm64-v8a，纯 SpatialUI）
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml      # Spatial WindowContainer 配置（1400×760 dp）
│       │   ├── java/com/voxelfield/defense/
│       │   │   ├── Main.kt              # SpatialAppScope 窗口容器入口
│       │   │   ├── platform/            # SpatialApplication / LaunchActivity（生命周期落盘与热唤醒结算）
│       │   │   ├── game/                # Field / ChunkMeshes / SpatialProps / GameScene / GameMeta / SpatialMotion
│       │   │   └── content/             # SpatialUI 面板（首页、战斗、工坊、肉鸽、遗物、图鉴、轮回）
│       │   └── res/                     # 定制体素塔图标、3D 空间图标与透明主题
│       └── test/
│           └── java/com/voxelfield/defense/
│               └── GameLogicUnitTest.kt # 核心逻辑与持久化安全单元测试
├── gradle/
│   ├── libs.versions.toml               # 统一依赖版本目录
│   └── wrapper/                         # Gradle 8.13 Wrapper
├── build.gradle.kts
├── settings.gradle.kts                  # 仅使用公开 Maven 源
├── gradle.properties
├── gradlew / gradlew.bat
├── LICENSE                              # MIT License
└── README.md
```

---

## License

本项目基于 [MIT License](LICENSE) 开源。
