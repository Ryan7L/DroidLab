# 主题与皮肤（Material 3）

应用全面采用 **Material 3（`Theme.Material3.DayNight.NoActionBar`）** 主题体系，所有主题、色板、字号、圆角、动效、矢量图标与布局均统一组织在标准 `app/src/main/res/` 目录中。

设置页支持独立选择：
- **主题模式**：浅色、深色、跟随系统（由 [ThemeModeManager](src/main/java/per/goweii/wanandroid/core/theme/ThemeModeManager.kt) 管理）
- **皮肤主题**：5 套 M3 色板——玩蓝（默认）、翡冷翠（Teal）、琥珀橘（Amber）、暮光紫（Violet）、蔷薇粉（Rose），用户未手动选择时回退服务端下发的 `theme` 配置（兼容旧皮肤 key：`blue`/`green`/`gold`/`red`/`pink`）
- **动态取色（Material You）**：Android 12+ 支持开启 `DynamicColors` 跟随系统壁纸取色，优先级高于固定皮肤 Overlay

皮肤控制颜色和视觉层级。新版动效风格可以独立选择，首页二楼、阅读浮球和不同玩口令可保留专属表现。换肤不改变手势阈值、口令类型、业务结果或所选动效。详见[场景设计](../docs/droidlab-3/SCENE_DESIGN.md)与[现有动效基线](../docs/UI_MOTION_GUIDE.md)。

## 核心文件位置

| 需求 | 位置 |
| --- | --- |
| 5 套皮肤日/夜色板、Fixed 角色与 TTS 通知栏色值 | [colors.xml](src/main/res/values/colors.xml) 与 [values-night/colors.xml](src/main/res/values-night/colors.xml) |
| 基础主题与 5 套皮肤 Overlay | [themes.xml](src/main/res/values/themes.xml)、[values-night/themes.xml](src/main/res/values-night/themes.xml)、[values-v29/themes.xml](src/main/res/values-v29/themes.xml) |
| Activity / Dialog / BottomSheet / 启动页窗口主题 | [themes_activity.xml](src/main/res/values/themes_activity.xml) 与 [values-night/themes_activity.xml](src/main/res/values-night/themes_activity.xml) |
| 字体层级、圆角与动效 Token | [type.xml](src/main/res/values/type.xml)、[shapes.xml](src/main/res/values/shapes.xml)、[motion.xml](src/main/res/values/motion.xml) |
| 皮肤枚举与运行时覆盖入口 | [Skin.kt](src/main/java/per/goweii/wanandroid/core/theme/Skin.kt) 与 [SkinManager.kt](src/main/java/per/goweii/wanandroid/core/theme/SkinManager.kt) |
| 5 套 Adaptive Vector + Android 13+ 单色桌面图标 | [mipmap-anydpi-v26/](src/main/res/mipmap-anydpi-v26) + [ic_launcher_foreground.xml](src/main/res/drawable/ic_launcher_foreground.xml) / [ic_launcher_monochrome.xml](src/main/res/drawable/ic_launcher_monochrome.xml) |

## 使用规范

1. **表面与语义色**：页面背景使用 `?attr/colorSurface`，浮起卡片使用 `?attr/colorSurfaceContainerLowest` / `?attr/colorSurfaceContainerLow`，分割线与描边使用 `?attr/colorOutlineVariant`，正文与副文案使用 `?attr/colorOnSurface` / `?attr/colorOnSurfaceVariant`，高亮强调使用 `?attr/colorPrimary` / `?attr/colorPrimaryContainer`。
2. **代码解析颜色**：通过当前 View 或 Activity Context 调用 `themeColor(com.google.android.material.R.attr.colorPrimary)` 等 Material 3 属性解析，严禁跨 Activity 缓存颜色值。
3. **Edge-to-Edge 状态栏图标**　基础场景按当前背景明暗决定图标颜色。首页由 [HomeActionBarDelegate](src/main/java/per/goweii/wanandroid/feature/home/delegate/HomeActionBarDelegate.kt) 处理远端配色和图片采样。二楼开合、图片加载失败和夜间模式切换后都需复查对比度。
4. **RemoteViews 通知栏**：SystemUI 无法解析应用内 `?attr/*` 主题属性，TTS 通知栏使用 `values/colors.xml` 与 `values-night/colors.xml` 中的 `tts_notif_*` 语义色自动适配日夜模式。
5. **弹窗与底栏主题**：[BaseDialogFragment](src/main/java/per/goweii/wanandroid/ui/base/BaseDialogFragment.kt) 与 [BaseBottomSheetDialogFragment](src/main/java/per/goweii/wanandroid/ui/base/BaseBottomSheetDialogFragment.kt) 默认使用 `AppTheme.Dialog.FullScreen` / `AppTheme.BottomSheetDialog`，并在创建 Dialog 时通过 `SkinManager.applyToContext` 同步叠加皮肤或动态取色。

## 新增一套皮肤

1. 在 [colors.xml](src/main/res/values/colors.xml) 新增该皮肤的 light / dark / fixed 完整 M3 角色色值。
2. 在 [themes.xml](src/main/res/values/themes.xml) 与 [values-night/themes.xml](src/main/res/values-night/themes.xml) 新增 `ThemeOverlay.DroidLab.Skin.<Name>`。
3. 在 [Skin.kt](src/main/java/per/goweii/wanandroid/core/theme/Skin.kt) 注册枚举项、key 与标签文案，并在 [LauncherIconManager.kt](src/main/java/per/goweii/wanandroid/core/theme/LauncherIconManager.kt) 与 [AndroidManifest.xml](src/main/AndroidManifest.xml) 同步注册桌面入口、`AppTheme.Main.<Name>` 启动窗主题与 `mipmap-anydpi-v26/` 图标。
4. 在 [SkinTest.kt](src/androidTest/java/per/goweii/wanandroid/core/theme/SkinTest.kt) 补充新皮肤的日夜颜色断言。

## 验证

- JVM 单测与构建使用 `./gradlew :app:assembleDebug :app:compileDebugAndroidTestKotlin :app:testDebugUnitTest --console=plain`
- 真机皮肤与 Edge-to-Edge 仪器测试使用 `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=per.goweii.wanandroid.core.theme.SkinTest,per.goweii.wanandroid.ui.EdgeToEdgeLayoutTest --console=plain`
