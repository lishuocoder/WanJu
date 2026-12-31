# 第三方参考与移植说明

本工程（玩聚）是个人学习项目，除 Maven 依赖外，部分界面组件参考 / 改编自以下开源工程。对应源文件头部保留了来源注释，这里列出统一出处与许可。

## c001apk（底栏四种样式、磨砂背景、底栏排序拖拽）

- 仓库：<https://github.com/KiritoXDone/c001apk>（AGPL-3.0）
- 参考内容：
  - `ui/components/BottomNavigationBars.kt`：主底栏 `AppBottomBar` 的四种样式分派（经典 / 悬浮 / OS4 玻璃 / 液体玻璃），参照其 `MiuixNavigationScaffold` 的结构与参数；
  - `ui/components/CapsuleNavigationBar.kt`：悬浮胶囊底栏容器与底部安全区处理；
  - `ui/components/BarBackdrop.kt`：`miuix-blur` 的 `LayerBackdrop` 采样与 `textureBlur` 底栏磨砂（对应其 `BarBackdrop` / `Api33BarBackdrop` / `BlurredBar`）；
  - `ui/components/BottomNavOrderEditor.kt`：设置页底栏排序的行位移换算 `dragReorderTarget` 与拖拽交互（对应其 `DragReorderTarget` / `ReorderablePreferenceGroup`）；
  - `app/src/main/AndroidManifest.xml` 中的 `<uses-sdk tools:overrideLibrary="top.yukonga.miuix.kmp.blur" />` 写法。
- 本工程在其基础上按自身导航栈（稳定页面 ID `BottomNavOrder`）重新接线，并补充了单元测试。

## 液态玻璃底栏（`ui/components/liquid/`）

- 原始来源：[compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) 示例 `IosLiquidGlassNavigationBar` 与 [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（Apache-2.0）。
- 改编来源：经 c001apk 移植的 BoxProxy 固定提交 `c283e77d`（GPL-3.0），涉及 `DampedDragAnimation.kt`、`DragGestureInspector.kt`、`InteractiveHighlight.kt`、`CombinedBackdrop.kt`、`Lens.kt`、`InnerShadow.kt`、`Vibrancy.kt`、`LiquidGlassBottomBar.kt`。
- 上游许可全文见 [BoxProxy（GPL-3.0）](https://github.com/boxproxy/com.boxproxy.box) 与 [miuix（Apache-2.0）](https://github.com/compose-miuix-ui/miuix)。

## miuix

- 通过 Maven Central 引入 `top.yukonga.miuix.kmp` `0.9.5-rc08`（Apache-2.0）：`miuix-ui`、`miuix-preference`、`miuix-icons-symbol`、`miuix-blur`、`miuix-glass`、`miuix-material`。

## 其他依赖

- OkHttp（Apache-2.0）、kotlinx-serialization-json（Apache-2.0）、Coil 3（Apache-2.0）、zxing core（Apache-2.0）、Haze 2.3.0（Apache-2.0）。
- 图标、表情包与界面风格归 miuix 及各权利人所有；小黑盒名称、商标、接口与内容归小黑盒及其权利人所有，本工程与官方无关。
