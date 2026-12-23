# 格点阵地

简体中文 | [English](README.md)

![格点阵地海报](output/artwork/voxel-field-defense-poster.jpg)

**格点阵地（Voxel Field Defense）** 是一款面向 PICO 打造的混合现实体素桌面放置塔防游戏。一块程序化生成的 200 × 50 × 100 实时体素沙盘立于真实桌面之上，启动后平铺展开为立体战场；玩家围绕中央三段式体素炮塔进行肉鸽构筑、拆塔工坊养成、全局遗物收集与双层轮回跃迁，击退来自四方的战术敌群与战区首领。

## 玩法

1. 在竖立空间沙盘首页切换战区与世界阶，浏览敌怪图鉴、点亮构筑星图，或在空间遗物展台合成跨轮回遗物。
2. 展开沙盘进入实时 3D 战斗：通过前缘紧凑底座快速升级炮塔，或展开 18 项战术盘并自由钉选 0～3 项常用强化至前排快捷槽。
3. 每波休整从 **50 张独立肉鸽卡牌**（弹道齐射、元素异变、防线壁垒、脉冲终极、战术经济、高风险契约与 6 项金色跨段超频）中三选一/四选一；随时点击左下角紧凑状态图标栏查看本局全量构筑详情。
4. 直触中央体素塔或点击「工坊」，将塔体垂直拆解为上段（火 / 冰 / 雷悬浮体素元素核免费换装）、中段（机芯火力）、下段（壁垒护盾与滞留力场）和角落（3D 玻璃收集箱），投入零件进行 24 项永久数值强化与 12 项可见 3D 结构件改装。
5. 针对 12 种战术敌怪与 4 大战区首领的机制弱点（冲刺截停、电弧破盾、灼烧殉爆、双极性切换），通过换核与手动/自动释放塔顶脉冲打断招式。
6. 切入桌角微缩伴随模式或离线挂机，3D 玻璃收集箱持续积累零件并在热唤醒与冷启动时自动结算；参与每日无尽试炼按增量领取秘境晶屑，并通过「纪元跃迁 / 奇点重构」双层轮回解锁高倍速与折跃跳波。进度保存在设备本地。

## 游戏截图

| 3D 实时体素战斗与霓虹特效 | 50 张肉鸽卡池浮空弧形选牌 |
| --- | --- |
| ![3D 实时体素战斗](output/artwork/screenshots/01-battle-vfx.jpg) | ![肉鸽浮空选牌](output/artwork/screenshots/02-roguelike-draft.jpg) |

| 本局已获取肉鸽构筑总览 | 三段垂直拆解塔体工坊 |
| --- | --- |
| ![肉鸽构筑总览](output/artwork/screenshots/03-draft-summary.jpg) | ![三段拆解工坊](output/artwork/screenshots/04-exploded-workshop.jpg) |

| 构筑技能树星图 | 12 件跨轮回全局遗物展台 |
| --- | --- |
| ![构筑技能树星图](output/artwork/screenshots/05-skill-tree.jpg) | ![全局遗物展台](output/artwork/screenshots/06-relic-vault.jpg) |

## 开发方式与技术栈

项目基于 PICO Spatial SDK 与 `pico-cli`，通过 Vibe Coding 完成开发。

开发过程使用 `pico-cli` 查询头显与模拟器设备、安装与启动 APK、执行语义交互测试、采集原生 2560 × 1440 Spatial 截图以及读取运行日志。相关开发资料参考 [PICO 开发者资源](https://developer-cn.picoxr.com/resources/)。

| 领域 | 技术 |
| --- | --- |
| 应用 | Android、Kotlin 2.1.20 |
| 空间运行时 | PICO Spatial SDK 6.3.4（`com.pico.spatial:bom:6.3.4`） |
| 界面 | PICO SpatialUI、Jetpack Compose（零 Material3） |
| 3D 场景 | 程序化 200 × 50 × 100 分块体素引擎（`RawMesh`）、池化自发光 PBR 3D 特效 |
| 输入 | 眼动高光（`spatialHoverEffect`）、3D 实体直触交互、空间浮空面板 |
| 测试 | JUnit（19 项单元测试覆盖战斗机制、50 卡池抽牌、离线收益与存档防溢出） |
| 开发工具 | pico-cli |
| 构建 | Gradle 8.13、Android Gradle Plugin 8.13.2 |

主程序运行在 1400 × 760 dp 透明 Planar `WindowContainer`（显式声明 1200 dp 空间深度）中，并提供独立的桌角微缩伴随体积窗口容器。

## 模型与素材

游戏中的 4 大生态战区、三段式体素炮塔、三尊悬浮元素核、双联炮管、伴飞浮游炮、12 种战术敌怪与首领以及爆散碎片，全部在 Kotlin 代码中程序化生成（`Field.kt` 与 `ChunkMeshes.kt`），通过 364 个 16³ 动态体素分块以 90 Hz 实时更新。

石板黄铜台框、四向威胁灯带、外移角座 3D 玻璃收集箱、延迟缓动 3D 敌怪头顶血条，以及炮口闪焰、能量光束、冲击波环与大招冲天光柱等特效由 `SpatialProps.kt` 池化驱动。

应用启动图标、16:9 宣传海报与 2560 × 1440 实机截图位于 [`output/artwork`](output/artwork/)。

## 构建与运行

准备 JDK 17（或 JDK 21）与 Android SDK Platform 35，通过 `ANDROID_HOME` 指向 SDK 目录。在仓库根目录构建 Release：

```bash
./gradlew assembleRelease
```

产物为 `app/build/outputs/apk/release/app-release-unsigned.apk`。向 PICO Vibe Lab 提交 GitHub 仓库地址和 `git rev-parse HEAD` 输出的完整 40 位提交编号，APK 由平台统一签名。

本地测试与 Debug 构建：

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain
```

安装并初始化 `pico-cli`，然后安装和启动 Debug APK：

```bash
npm install -g @picoxr/pico-cli && pico-cli setup
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
pico-cli app launch com.voxelfield.defense --activity .platform.LaunchActivity
```

## 目录

```text
app/src/main/java/com/voxelfield/defense/
  Main.kt        SpatialAppScope 窗口容器入口（主战场与桌角伴随）
  platform/      应用生命周期落盘、热唤醒离线收益结算与 LaunchActivity
  game/          分块体素引擎、战斗模拟、50 张肉鸽卡池、存档系统、3D 特效与缓动
  content/       纯 PICO SpatialUI 空间面板（首页、战斗、工坊、选牌、星图、遗物、图鉴）
app/src/main/res/            Android 资源、定制体素塔图标与 3D 空间图标图层
app/src/test/                JVM 单元测试
output/artwork/              公开应用图标、2560×1440 海报与 2560×1440 游戏截图
```

## 许可证

项目采用 [MIT 许可证](LICENSE)。
