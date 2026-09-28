# 主题与颜色重命名对照表

> Material3 迁移时的颜色资源和主题 attr 重命名记录。
> 适用于 `droidlab/src/main/res/values/` 下的 `colors.xml`、`attrs_theme.xml`、`themes.xml`。

---

## 一、颜色资源（colors.xml）

### 基础色

| 旧名 | 新名 | 色值 |
|------|------|------|
| `color_transparent` | `transparent` | `#00000000` |
| `color_white` | `white` | `#ffffff` |

### 品牌色（Blue）

| 旧名 | 新名 | 色值 |
|------|------|------|
| `color_blue` | `blue_primary` | `#4282f4` |
| `color_blue_a60` | `blue_primary_alpha60` | `#994282f4` |
| `color_blue_dark` | `blue_dark` | `#3365BD` |
| `color_blue_dark_a60` | `blue_dark_alpha60` | `#993365BD` |
| `color_blue_light` | `blue_light` | `#73a3f5` |
| `color_blue_light_a05` | `blue_light_alpha5` | `#1173a3f5` |
| `color_blue_light_a60` | `blue_light_alpha60` | `#9973a3f5` |

### 辅助色

| 旧名 | 新名 | 色值 |
|------|------|------|
| `color_green` | `green_primary` | `#3cdc86` |
| `color_green_light` | `green_light` | `#67db9d` |
| `color_orange` | `orange_primary` | `#f86734` |
| `color_orange_light` | `orange_light` | `#f78c65` |

### 品牌主题色板（Red / Gold / Green / Pink）

> 四套品牌主题各自的主色/强调色/辅助色。
> 命名沿用 `{色相}_{明度}_{可选alpha}`；`_accent` 对应原 `colorStriking`（appColorAlert），`_assist` 对应原 `colorAssist`（appColorAccent）。
> 绿色主题主色（#27AE60）与辅助绿 `green_primary`（#3cdc86）不同，为避免冲突使用 `green_theme_*` 前缀。
> 夜间色值放 `values-night/colors.xml`。

| 主题 | 旧名 | 新名 | 日间色值 | 夜间色值 |
|------|------|------|----------|----------|
| Red | `theme_red_color_primary` | `red_primary` | `#ff2525` | `#FF4242` |
| Red | `theme_red_color_primary_a60` | `red_primary_alpha60` | `#99ff2525` | `#99FF4242` |
| Red | `theme_red_color_primary_light` | `red_light` | `#F3465D` | `#FF677B` |
| Red | `theme_red_color_primary_light_a05` | `red_light_alpha5` | `#11F36657` | `#11FF877A` |
| Red | `theme_red_color_primary_dark`（由 dark_a60 还原） | `red_dark` | `#982A1E` | `#AF372A` |
| Red | `theme_red_color_primary_dark_a60` | `red_dark_alpha60` | `#99982A1E` | `#99AF372A` |
| Red | `theme_red_color_accent` | `red_accent` | `#ff9f1c` | `#C8A753` |
| Red | `theme_red_color_assist` | `red_assist` | `#27AE60` | `#3DF48B` |
| Gold | `theme_gold_color_primary` | `gold_primary` | `#FFDE6D` | `#D5C591` |
| Gold | `theme_gold_color_primary_a60` | `gold_primary_alpha60` | `#99FFDE6D` | `#99D5C591` |
| Gold | `theme_gold_color_primary_light_a05` | `gold_light_alpha5` | `#11D3AB47` | `#11C8AF6F` |
| Gold | `theme_gold_color_primary_dark`（由 dark_a60 还原） | `gold_dark` | `#9C7922` | `#9A8140` |
| Gold | `theme_gold_color_primary_dark_a60` | `gold_dark_alpha60` | `#999C7922` | `#999A8140` |
| Gold | `theme_gold_color_accent` | `gold_accent` | `#F5422F` | `#F65442` |
| Gold | `theme_gold_color_assist` | `gold_assist` | `#27AE60` | `#3DF48B` |
| Green | `theme_green_color_primary` | `green_theme_primary` | `#27AE60` | `#3DF48B` |
| Green | `theme_green_color_primary_a60` | `green_theme_primary_alpha60` | `#9927AE60` | `#993DF48B` |
| Green | `theme_green_color_primary_light_a05` | `green_theme_light_alpha5` | `#113AAF6B` | `#1173F8AB` |
| Green | `theme_green_color_primary_dark`（由 dark_a60 还原） | `green_theme_dark` | `#106835` | `#2CA861` |
| Green | `theme_green_color_primary_dark_a60` | `green_theme_dark_alpha60` | `#99106835` | `#992CA861` |
| Green | `theme_green_color_accent` | `green_theme_accent` | `#ff9f1c` | `#C8A753` |
| Green | `theme_green_color_assist` | `green_theme_assist` | `@color/blue_primary` | `@color/blue_light` |
| Pink | `theme_pink_color_primary` | `pink_primary` | `#FA6594` | `#FA85AA` |
| Pink | `theme_pink_color_primary_a60` | `pink_primary_alpha60` | `#99FA6594` | `#99FA85AA` |
| Pink | `theme_pink_color_primary_light_a05` | `pink_light_alpha5` | `#11F89BB8` | `#11FAA9C2` |
| Pink | `theme_pink_color_primary_dark`（由 dark_a60 还原） | `pink_dark` | `#AC4666` | `#AC5B75` |
| Pink | `theme_pink_color_primary_dark_a60` | `pink_dark_alpha60` | `#99AC4666` | `#99AC5B75` |
| Pink | `theme_pink_color_accent` | `pink_accent` | `#ff9f1c` | `#C8A753` |
| Pink | `theme_pink_color_assist` | `pink_assist` | `#27AE60` | `#3DF48B` |

### 中性灰阶（数字越大越深）

| 旧名 | 新名 | 色值 |
|------|------|------|
| `color_gray_light` | `gray_10` | `#f5f5f5` |
| `color_gray_light_a80` | `gray_10_alpha80` | `#ccf5f5f5` |
| `color_gray` | `gray_20` | `#eaeaea` |
| `color_gray_dark4` | `gray_25` | `#cccccc` |
| `color_gray_dark3` | `gray_35` | `#999999` |
| `color_gray_dark2` | `gray_45` | `#666666` |
| `color_gray_dark1` | `gray_60` | `#333333` |
| `color_gray_dark1_a50` | `gray_60_alpha50` | `#88333333` |

### 深灰/近黑（暗色主题背景）

| 旧名 | 新名 | 色值 |
|------|------|------|
| `color_black_dark1` | `gray_95` | `#111111` |
| `color_black_dark1_a86` | `gray_95_alpha86` | `#dd111111` |
| `color_black_dark3` | `gray_97` | `#181818` |
| `color_black_dark3_a80` | `gray_97_alpha80` | `#cc181818` |
| `color_black_dark4` | `gray_93` | `#222425` |
| `color_black_dark4_a93` | `gray_93_alpha93` | `#EE222425` |
| `color_black_dark5_a93` | `gray_90_alpha93` | `#EE363839` |

### Black 透明度变体

| 旧名 | 新名 | 色值 |
|------|------|------|
| `color_black_a05` | `black_alpha5` | `#11000000` |
| `color_black_a08` | `black_alpha8` | `#14000000` |
| `color_black_a10` | `black_alpha10` | `#1A000000` |
| `color_black_a13` | `black_alpha13` | `#22000000` |
| `color_black_a30` | `black_alpha30` | `#4D000000` |
| `color_black_a40` | `black_alpha40` | `#66000000` |
| `color_black_a47` | `black_alpha47` | `#77000000` |
| `color_black_a50` | `black_alpha50` | `#aa000000` |
| `color_black_a93` | `black_alpha93` | `#ee000000` |

### White 透明度变体

| 旧名 | 新名 | 色值 |
|------|------|------|
| `color_white_a05` | `white_alpha5` | `#11ffffff` |
| `color_white_a20` | `white_alpha20` | `#33ffffff` |
| `color_white_a30` | `white_alpha30` | `#4DFFFFFF` |
| `color_white_a33` | `white_alpha33` | `#54ffffff` |
| `color_white_a50` | `white_alpha50` | `#88ffffff` |
| `color_white_a70` | `white_alpha70` | `#B3FFFFFF` |
| `color_white_a80` | `white_alpha80` | `#ccffffff` |

---

## 二、主题 Attr（attrs_theme.xml）

### 基础

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorTransparent` | `appColorTransparent` | 透明占位 |

### 品牌/强调色系

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorMain` | `appColorPrimary` | 主题主色 |
| `colorMainAlpha` | `appColorPrimaryAlpha` | 主色半透明 |
| `colorMainDark` | `appColorPrimaryDark` | 主色深色 |
| `colorStriking` | `appColorAlert` | 警示/强调 |
| `colorAssist` | `appColorAccent` | 辅助色 |
| `colorSecond` | `appColorSecondary` | 二级通用 |
| `colorThird` | `appColorTertiary` | 三级通用 |
| `colorFourth` | `appColorQuaternary` | 四级通用 |
| `colorInvert` | `appColorInverse` | 反色 |
| `colorInvertAlpha` | `appColorInverseAlpha` | 反色半透明 |

### 背景色系

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorBackground` | `appColorBackground` | 页面背景 |
| `colorBackgroundAlpha` | `appColorBackgroundAlpha` | 背景半透明 |
| `colorBackgroundMask` | `appColorBackgroundOverlay` | 背景遮罩 |

### Surface 色系

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorForeground` | `appColorSurface` | 前景/表面 |
| `colorForegroundAlpha` | `appColorSurfaceAlpha` | 表面半透明 |
| `colorForegroundMask` | `appColorSurfaceOverlay` | 表面遮罩 |
| `colorForegroundTop` | `appColorSurfaceBright` | 表面高亮层 |
| `colorSurface` | `appColorSurfaceContainer` | 容器表面（卡片等） |
| `colorSurfaceAlpha` | `appColorSurfaceContainerAlpha` | 容器表面半透明 |
| `colorSurfaceMask` | `appColorSurfaceContainerOverlay` | 容器表面遮罩 |
| `colorSurfaceTop` | `appColorSurfaceContainerHigh` | 高层级容器表面 |
| `colorSurfaceTopAlpha` | `appColorSurfaceContainerHighAlpha` | 高层级半透明 |
| `colorSurfaceTopMask` | `appColorSurfaceContainerHighOverlay` | 高层级遮罩 |

### 自适应色

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorMainOrSurface` | `appColorAdaptive` | 自适应主色/表面 |
| `colorOnMainOrSurface` | `appColorOnAdaptive` | 自适应前景 |
| `colorOnMainOrSurfaceAlpha` | `appColorOnAdaptiveAlpha` | 自适应前景半透明 |

### 交互反馈色

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorRippleDark` | `appColorRippleDark` | 深色波纹 |
| `colorRippleLight` | `appColorRippleLight` | 浅色波纹 |

### 阴影色

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorShadow` | `appColorShadow` | 通用阴影 |
| `colorShadowMain` | `appColorShadowPrimary` | 主色阴影 |

### 分割线

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorLine` | `appColorDivider` | 分割线 |

### 特定场景背景色

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorLauncherBackground` | `appColorLaunch` | 启动页背景 |
| `colorDialogBg` | `appColorDialogScrim` | 弹窗背景 |
| `colorDialogCard` | `appColorDialogSurface` | 弹窗卡片 |
| `colorToastBg` | `appColorToastBackground` | Toast 背景 |

### 文字色系

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorTextMain` | `appColorTextPrimary` | 主要文字 |
| `colorTextMainAlpha` | `appColorTextPrimaryAlpha` | 主要文字半透明 |
| `colorTextAccent` | `appColorTextAccent` | 强调文字 |
| `colorTextSurface` | `appColorTextOnSurface` | 表面文字 |
| `colorTextSurfaceAlpha` | `appColorTextOnSurfaceAlpha` | 表面文字半透明 |
| `colorTextSecond` | `appColorTextSecondary` | 二级文字 |
| `colorTextThird` | `appColorTextTertiary` | 三级文字 |
| `colorTextFourth` | `appColorTextQuaternary` | 四级文字 |
| `colorTextInvert` | `appColorTextInverse` | 反色文字 |
| `colorTextInvertAlpha` | `appColorTextInverseAlpha` | 反色文字半透明 |
| `colorTextOnMain` | `appColorTextOnPrimary` | 主色上文字 |
| `colorTextOnShadow` | `appColorTextOnOverlay` | 阴影上文字 |
| `colorTextToast` | `appColorTextOnToast` | Toast 文字 |

### 图标色系

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorIconMain` | `appColorIconPrimary` | 主要图标 |
| `colorIconAccent` | `appColorIconAccent` | 强调图标 |
| `colorIconSurface` | `appColorIconOnSurface` | 表面图标 |
| `colorIconSecond` | `appColorIconSecondary` | 二级图标 |
| `colorIconThird` | `appColorIconTertiary` | 三级图标 |
| `colorIconFourth` | `appColorIconQuaternary` | 四级图标 |
| `colorIconInvert` | `appColorIconInverse` | 反色图标 |
| `colorIconOnMain` | `appColorIconOnPrimary` | 主色上图标 |
| `colorIconLight` | `appColorIconLight` | 浅色图标 |
| `colorIconDark` | `appColorIconDark` | 深色图标 |

### 业务场景色

| 旧名 | 新名 | 说明 |
|------|------|------|
| `colorLoginBg` | `appColorLoginBackground` | 登录页背景 |
| `colorBottomBarOverlay` | `appColorBottomBarOverlay` | 底栏遮罩 |
| `colorMineBlurOverlay` | `appColorMineBlurOverlay` | 我的页模糊遮罩 |
| `colorAboutMeBlurOverlay` | `appColorAboutBlurOverlay` | 关于页模糊遮罩 |
| `colorScrollbar` | `appColorScrollbar` | 滚动条 |

### 收藏心形色（场景色，放 colors.xml 而非主题 attr）

> 心形/收藏是具体业务场景，不随品牌主题切换，因此不进主题 attr，
> 直接作为颜色资源放在 `colors.xml`（夜间差异放 `values-night/colors.xml`）。

| 旧名（主题 attr） | 新名（color 资源） | 说明 |
|------|------|------|
| `colorHeartUncheckedOnMain` | `heart_unchecked` | 未收藏 |
| `colorHeartOuter` | `heart_outer` | 收藏外圈 |
| `colorHeartCenter` | `heart_center` | 收藏中心 |

---

## 三、主题 Parent 变更

| 旧 parent | 新 parent |
|-----------|-----------|
| `Theme.AppCompat.DayNight.NoActionBar` | `Theme.Material3.DayNight.NoActionBar` |

### 主题 Style 命名

| 旧名 | 新名 | 文件 |
|------|------|------|
| `AppTheme` | `AppTheme` | `themes.xml` |
| `AppTheme.Starting` | `Theme.DroidLab.Splash` | `themes.xml` |
| `ThemeRed` | `AppTheme.Red` | `themes_red.xml` |
| `ThemeRed.Starting` | `Theme.DroidLab.Splash.Red` | `themes_red.xml` |
| `ThemeGold` | `AppTheme.Gold` | `themes_gold.xml` |
| `ThemeGold.Starting` | `Theme.DroidLab.Splash.Gold` | `themes_gold.xml` |
| `ThemeGreen` | `AppTheme.Green` | `themes_green.xml` |
| `ThemeGreen.Starting` | `Theme.DroidLab.Splash.Green` | `themes_green.xml` |
| `ThemePink` | `AppTheme.Pink` | `themes_pink.xml` |
| `ThemePink.Starting` | `Theme.DroidLab.Splash.Pink` | `themes_pink.xml` |

> 四套品牌主题均继承 `AppTheme`，只覆盖品牌差异项（主色/强调色/文字/图标/阴影等）。
> `colorLoginBg`、`colorLauncherBackground`、心形色等场景色不进主题：启动页背景由各 `Theme.DroidLab.Splash.*` 的 `windowSplashScreenBackground` 承担；
> 登录页背景直接引用 `appColorPrimary` / `appColorAdaptive`；心形色见「收藏心形色」小节。
> 夜间主题不覆盖 `appColorAdaptive` 系列（夜间自适应色统一用表面色）。

### 移除的 AppCompat 专属属性

| 属性 | 原因 |
|------|------|
| `colorPrimaryDark` | Material3 不再使用，由 `colorPrimaryContainer` 等替代 |
| `colorAccent` | Material3 使用 `colorSecondary` 替代 |

### 新增的 Material3 标准属性

| 属性 | 日间值 | 夜间值 |
|------|--------|--------|
| `colorOnPrimary` | `white` | `gray_95` |
| `colorPrimaryContainer` | `blue_light` | `blue_dark` |
| `colorOnPrimaryContainer` | `gray_95` | `white` |
| `colorSecondary` | `orange_primary` | `orange_light` |
| `colorOnSecondary` | `white` | `gray_95` |
| `colorSurfaceVariant` | `gray_20` | `gray_93` |
| `colorOnSurfaceVariant` | `gray_45` | `white_alpha50` |
| `colorError` | `orange_primary` | `orange_light` |
| `colorOnError` | `white` | `gray_95` |
| `colorOutline` | `gray_25` | `gray_93` |
| `colorOutlineVariant` | `gray_20` | `gray_97` |

---

## 四、命名规则总结

### 颜色资源（colors.xml）

格式：`{色相}_{明度}_{可选alpha}`
- 色相：`blue`、`green`、`orange`、`gray`、`black`、`white`、`transparent`
- 灰阶用数字表示深浅：`10`（浅）→ `97`（深）
- 透明度用 `_alpha{百分比}` 表示：`_alpha60` = 60% 不透明度
- 去掉 `color_` 前缀（冗余，Android 资源类型已隐含）

### 主题 Attr（attrs_theme.xml）

格式：`appColor{语义}`
- 统一 `appColor` 前缀，与 Material3 内置 `colorXxx` 不冲突
- 使用语义命名而非色彩命名：`appColorPrimary` 而非 `appColorBlue`
- 层级从模糊到精确：`Primary` → `Secondary` → `Tertiary` → `Quaternary`
- Surface 层级：`Surface` > `SurfaceBright` > `SurfaceContainer` > `SurfaceContainerHigh`
