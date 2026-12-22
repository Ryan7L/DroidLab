# 主题与皮肤

默认主题包含日间和夜间两种配色。设置页支持独立选择**主题模式**（浅色、深色、跟随系统）和**皮肤主题**（默认蓝、绯红、翠绿、樱粉、鎏金）。用户未手动选择皮肤时，优先跟随服务端配置的 `theme` 字段；没有配置、名称未知或超出生效日期时使用默认主题。

## 修改颜色

| 需求 | 修改位置 |
| --- | --- |
| 页面、卡片、文字等通用颜色 | [日间主题](../core/src/main/res/values/themes.xml) 和 [夜间主题](../core/src/main/res/values-night/themes.xml) |
| 登录、收藏动画等业务颜色 | [AppTheme](src/main/res/values/themes.xml) 和 [夜间 AppTheme](src/main/res/values-night/themes.xml) |
| 某套皮肤的具体色值 | [日间色板](src/main/res/values/colors_skin.xml) 和 [夜间色板](src/main/res/values-night/colors_skin.xml) |
| 某套皮肤需要额外覆盖的属性 | [皮肤样式](src/main/res/values/skins.xml) |
| 分享卡片、排名等固定颜色 | [业务颜色](src/main/res/values/colors.xml) |

布局使用 `?android:attr/colorBackground` 作为页面背景，卡片使用 `?attr/colorSurface`。正文优先复用 [TextAppearance](../core/src/main/res/values/styles_text.xml)。用 `colorTextBrand` 和 `colorIconBrand` 表示皮肤色文字和图标，主色背景上的内容用 `colorOnPrimary`。例如日间金色皮肤的背景和文字需要不同深浅的金色。

在代码中用当前 View 的 `themeColor(R.attr.colorTextPrimary)` 解析颜色。需要响应选中、按下等状态时，优先使用 [颜色选择器](src/main/res/color/selector_tab_text.xml)，由控件更新状态。不要跨 Activity 缓存解析后的颜色。

## 添加皮肤

1. 在两份皮肤色板中添加同名颜色。相同色值可以只放在默认目录；辅助色与强调色已有 `skin_common_secondary` / `skin_common_emphasis` 默认值，仅需覆盖与默认不同的颜色。
2. 在 `skins.xml` 继承 `ThemeOverlay.DroidLab.Skin`，只覆盖有差异的属性。公共映射会自动引用新的主色。
3. API 29+ 的主题扩展统一放在 [values-v29/themes.xml](../core/src/main/res/values-v29/themes.xml) 中继承 `Base.Theme.DroidLab`，不要在 v29 中重复声明公共属性。
4. 在 [Skin.kt](src/main/java/per/goweii/wanandroid/core/theme/Skin.kt) 注册服务端键和样式。应用启动时由 `SkinManager` 在 `BaseActivity` 创建界面前叠加皮肤。服务端下发新皮肤后通过重建 Activity 清除旧覆盖。
5. 在 [LauncherIconManager](src/main/java/per/goweii/wanandroid/core/theme/LauncherIconManager.kt) 映射对应的桌面入口。需要独立图标时，同步更新 Activity、Manifest、图标资源和 [启动窗口样式](src/main/res/values/themes_activity.xml)。系统显示启动窗口时，运行时皮肤尚未应用。
6. 更新 [SkinTest](src/androidTest/java/per/goweii/wanandroid/core/theme/SkinTest.kt) 中的预期主色。

> 后续升级 `com.google.android.material:material` 到 Material 3（1.5+）时，请移除 [core/src/main/res/values/attrs_theme.xml](../core/src/main/res/values/attrs_theme.xml) 中与 Material 3 同名的 `colorSurfaceVariant` 声明，避免属性重复定义冲突。

## 验证

所有 Debug 构建统一使用 [Google 官方示例应用 ID](https://developers.google.com/admob/android/quick-start)，无需额外配置。Release 构建从 `local.properties` 读取 `GOOGLE_AD_APP_ID`，发布前请配置有效的 AdMob 应用 ID。

在仓库根目录运行 `./gradlew :app:connectedPerDebugAndroidTest`。多台设备同时连接时，先把 `ANDROID_SERIAL` 设为测试模拟器的序列号。测试覆盖日间和夜间的五种配色、默认回退、底部导航和分享封面状态。另需手动核对冷启动、从彩色皮肤切回默认、切换系统深色模式和桌面图标。
