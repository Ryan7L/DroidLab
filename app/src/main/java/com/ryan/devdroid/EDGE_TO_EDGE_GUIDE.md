# Android Edge-to-Edge 官方推荐实践指南

> 基于 Android 官方 Edge-to-Edge 迁移指南整理，适用于本项目的 ViewBinding + XML 技术栈。

## 目录

1. [核心概念](#1-核心概念)
2. [基础模板](#2-基础模板)
3. [场景一：可滚动列表页](#3-场景一可滚动列表页)
4. [场景二：非滚动的简单页面](#4-场景二非滚动的简单页面)
5. [场景三：底部有固定栏（BottomBar / BottomNav）](#5-场景三底部有固定栏)
6. [场景四：有 FAB（浮动操作按钮）](#6-场景四有-fab浮动操作按钮)
7. [场景五：全屏媒体内容（图片 / 视频）](#7-场景五全屏媒体内容)
8. [场景六：WebView 页面](#8-场景六webview-页面)
9. [场景七：Dialog / BottomSheet](#9-场景七dialog--bottomsheet)
10. [系统栏图标颜色控制](#10-系统栏图标颜色控制)
11. [三键导航 vs 手势导航](#11-三键导航-vs-手势导航)
12. [常见错误与避坑](#12-常见错误与避坑)
13. [API 速查表](#13-api-速查表)

---

## 1. 核心概念

### 什么是 Edge-to-Edge

页面内容延伸到系统栏（状态栏 + 导航栏）后面，系统栏变为透明，由应用自行处理避让。

### 三个核心 API

| API | 作用 |
|-----|------|
| `enableEdgeToEdge()` | 让 Window 内容延伸到系统栏后面，系统栏变透明。必须在 `setContentView()` 之前调用 |
| `ViewCompat.setOnApplyWindowInsetsListener()` | 监听系统栏 Insets，将系统栏尺寸转换为 padding/margin 来避让内容 |
| `android:clipToPadding="false"` | 允许内容滚动到 padding 区域（用于沉浸式滚动） |

### 禁止使用

| API | 原因 |
|-----|------|
| `android:fitsSystemWindows="true"` | 官方已不推荐，行为不透明且难以自定义 |
| `WindowCompat.setDecorFitsSystemWindows(window, false)` | 已被 `enableEdgeToEdge()` 取代 |

---

## 2. 基础模板

所有 Activity 的最低要求：

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()          // 必须在 setContentView 之前
    setContentView(vb.root)
    // ... 按需添加 Insets 监听
}
```

`enableEdgeToEdge()` 默认行为：
- 状态栏和导航栏透明
- `isNavigationBarContrastEnforced = true`（三键导航时自动加半透明底衬）
- 自动根据亮/暗主题设置系统栏图标颜色

---

## 3. 场景一：可滚动列表页

> 适用于：设置页、列表页、详情页等可上下滚动的页面

**官方推荐**：内容可滚动到导航栏后面（沉浸式），最后一项通过 padding 不被遮挡。

### 布局 XML

```xml
<!-- ScrollView / RecyclerView 设置 clipToPadding="false" -->
<ScrollView
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:clipToPadding="false">

    <!-- 最内层内容容器加 id，用于代码中设置 bottom padding -->
    <LinearLayout
        android:id="@+id/content"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="vertical">
        <!-- 列表项 -->
    </LinearLayout>
</ScrollView>
```

### Kotlin 代码

```kotlin
// 顶部：TitleBar 处理状态栏避让
ViewCompat.setOnApplyWindowInsetsListener(vb.titleBar) { view, insets ->
    val statusBarInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
    view.updatePadding(top = statusBarInsets.top)
    insets
}

// 底部：最内层内容容器处理导航栏避让
ViewCompat.setOnApplyWindowInsetsListener(vb.content) { view, insets ->
    val navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
    view.updatePadding(bottom = navBarInsets.bottom)
    insets
}
```

### 效果

```
┌─────────────────────┐
│ ░░░ 状态栏 ░░░░░░░░ │  ← TitleBar 背景色延伸到状态栏区域
│     TitleBar         │
│─────────────────────│
│  列表项 1           │
│  列表项 2           │
│  列表项 3           │  ← 滚动时可穿过导航栏区域
│ ▓▓▓ 导航栏 ▓▓▓▓▓▓▓▓ │  ← 最后一项通过 padding 在导航栏上方
└─────────────────────┘
```

### RecyclerView 特殊处理

RecyclerView 本身就是滚动容器，`clipToPadding="false"` 加在它自己身上：

```xml
<androidx.recyclerview.widget.RecyclerView
    android:id="@+id/recyclerView"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:clipToPadding="false" />
```

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(vb.recyclerView) { view, insets ->
    val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
    view.updatePadding(
        top = bars.top,         // 顶部直接处理（无需单独 TitleBar）
        bottom = bars.bottom
    )
    insets
}
```

---

## 4. 场景二：非滚动的简单页面

> 适用于：登录页、个人中心、关于页等固定布局页面

**官方推荐**：四边 padding 避让，内容完全在安全区域内。

```xml
<LinearLayout
    android:id="@+id/root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:orientation="vertical">
    <!-- 固定内容 -->
</LinearLayout>
```

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(vb.root) { view, insets ->
    val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
    view.updatePadding(
        left = bars.left,
        top = bars.top,
        right = bars.right,
        bottom = bars.bottom
    )
    insets
}
```

### 效果

```
┌─────────────────────┐
│ ░░░ 状态栏 ░░░░░░░░ │  ← 背景色延伸
│     TitleBar         │
│─────────────────────│
│                      │
│   固定内容区域       │  ← 完全在安全区域内
│                      │
│─────────────────────│
│ ▓▓▓ 导航栏 ▓▓▓▓▓▓▓▓ │  ← 背景色延伸
└─────────────────────┘
```

---

## 5. 场景三：底部有固定栏

> 适用于：有 BottomNavigationView 或自定义底部操作栏的页面

**官方推荐**：底部固定栏加导航栏 padding，内容区域不处理底部。

### 底部栏处理

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(vb.bottomBar) { view, insets ->
    val navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
    view.updatePadding(bottom = navBarInsets.bottom)
    insets
}
```

### 内容区域

```xml
<!-- 内容区域约束到 bottomBar 的顶部 -->
<ScrollView
    android:id="@+id/scrollView"
    android:layout_width="match_parent"
    android:layout_height="0dp"
    app:layout_constraintTop_toBottomOf="@id/toolbar"
    app:layout_constraintBottom_toTopOf="@id/bottomBar">
    <!-- ... -->
</ScrollView>
```

内容区域不需要处理底部导航栏 Insets，因为底部栏已经覆盖了该区域。

### 效果

```
┌─────────────────────┐
│     TitleBar         │
│─────────────────────│
│                      │
│   内容区域           │  ← 底部到 bottomBar 顶部为止
│                      │
│─────────────────────│
│  [底部导航栏]       │  ← paddingBottom = 导航栏高度
│ ▓▓▓ 导航栏 ▓▓▓▓▓▓▓▓ │
└─────────────────────┘
```

---

## 6. 场景四：有 FAB（浮动操作按钮）

> 适用于：有 FloatingActionButton 的页面

**官方推荐**：FAB 的 margin 加上导航栏高度，确保不被遮挡。

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(vb.fab) { view, insets ->
    val navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
    val lp = view.layoutParams as ViewGroup.MarginLayoutParams
    lp.bottomMargin = navBarInsets.bottom + 原始bottomMarginDp.dpToPx()
    view.layoutParams = lp
    insets
}
```

### CoordinatorLayout 场景

如果 FAB 在 CoordinatorLayout 内，也可以用 `updateLayoutParams`：

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(vb.fab) { view, insets ->
    val navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
    view.updateLayoutParams<ViewGroup.MarginLayoutParams> {
        bottomMargin = navBarInsets.bottom + 16.dp
    }
    insets
}
```

---

## 7. 场景五：全屏媒体内容

> 适用于：图片查看器、视频播放器、启动页、全屏 WebView

**官方推荐**：内容完全延伸到系统栏后面，不加任何 padding。

```kotlin
// 方法一：默认 enableEdgeToEdge + 不加任何 Insets 监听
// 内容自然延伸到系统栏后面，系统栏图标颜色自动适配

// 方法二：需要透明系统栏 + 关闭三键导航底衬
enableEdgeToEdge(
    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
)
// 关闭三键导航的半透明底衬，实现完全透明
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    window.isNavigationBarContrastEnforced = false
}
```

### 沉浸式全屏（隐藏系统栏）

```kotlin
// 用户点击后进入沉浸模式
WindowCompat.getInsetsController(window, window.decorView).apply {
    hide(WindowInsetsCompat.Type.systemBars())
    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
}

// 退出沉浸模式
WindowCompat.getInsetsController(window, window.decorView).apply {
    show(WindowInsetsCompat.Type.systemBars())
}
```

---

## 8. 场景六：WebView 页面

**官方推荐**：WebView 四边延伸，通过 CSS `env()` 适配安全区域。

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(vb.webView) { view, insets ->
    val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
    view.updatePadding(
        left = bars.left,
        top = 0,            // 顶部由 TitleBar 处理
        right = bars.right,
        bottom = bars.bottom
    )
    // 将 Insets 传递给 WebView，让 CSS env() 生效
    // WebView 默认会处理这一点，但在某些情况下可能需要手动分发
    insets
}
```

### HTML 侧适配

```css
body {
    padding-top: env(safe-area-inset-top);
    padding-bottom: env(safe-area-inset-bottom);
    padding-left: env(safe-area-inset-left);
    padding-right: env(safe-area-inset-right);
}
```

---

## 9. 场景七：Dialog / BottomSheet

### BottomSheet

`enableEdgeToEdge()` 的效果自动适用于 BottomSheet，不需要额外处理。但 BottomSheet 内部的可滚动内容需要手动避让：

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(bottomSheetContentView) { view, insets ->
    val navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
    view.updatePadding(bottom = navBarInsets.bottom)
    insets
}
```

### AlertDialog

官方 Material AlertDialog 自动处理 Insets 避让，不需要额外代码。自定义 Dialog 需要手动处理。

---

## 10. 系统栏图标颜色控制

`enableEdgeToEdge()` 会根据主题自动设置图标颜色，通常不需要手动控制。

```kotlin
// 手动控制（极少数场景需要）
val controller = WindowCompat.getInsetsController(window, window.decorView)

// 设置为深色图标（适合浅色背景）
controller.isAppearanceLightStatusBars = true
controller.isAppearanceLightNavigationBars = true

// 设置为浅色图标（适合深色背景）
controller.isAppearanceLightStatusBars = false
controller.isAppearanceLightNavigationBars = false
```

| 方法 | 图标颜色 | 适用背景 |
|------|---------|---------|
| `isAppearanceLightStatusBars = true` | 深色图标 | 浅色/白色背景 |
| `isAppearanceLightStatusBars = false` | 浅色图标 | 深色/黑色背景 |

---

## 11. 三键导航 vs 手势导航

| 特性 | 手势导航 | 三键导航 |
|------|---------|---------|
| 导航栏高度 | 极小（底部细横条） | 较大（包含三个按钮） |
| `enableEdgeToEdge()` 默认行为 | 透明，无底衬 | 透明 + 自动半透明底衬 |
| `isNavigationBarContrastEnforced` | 效果不明显 | 保证按钮可读性 |

### 官方建议

**保留默认值 `isNavigationBarContrastEnforced = true`**。

```kotlin
// 推荐：直接使用默认值，无需手动设置
enableEdgeToEdge()

// 不推荐：除非你的页面背景本身就是深色
enableEdgeToEdge(
    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
)
window.isNavigationBarContrastEnforced = false
```

### 何时关闭底衬

仅当页面背景色足够深、导航栏按钮本身已清晰可辨时，才关闭底衬。常见场景：
- 全屏图片/视频查看器
- 深色启动页
- 游戏画面

---

## 12. 常见错误与避坑

### 错误 1：fitsSystemWindows + enableEdgeToEdge 混用

```xml
<!-- 错误：同时使用会导致 Insets 处理冲突 -->
<LinearLayout
    android:fitsSystemWindows="true"
    ...>
```

**解决**：移除所有 `fitsSystemWindows="true"`，统一用 `setOnApplyWindowInsetsListener` 处理。

### 错误 2：根布局处理底部，可滚动内容被压缩

```kotlin
// 错误：底部 padding 加在根布局上，ScrollView 整体被压缩
ViewCompat.setOnApplyWindowInsetsListener(vb.root) { view, insets ->
    val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
    view.setPadding(0, 0, 0, bars.bottom) // ← 应该加在最内层内容容器上
    insets
}
```

**解决**：底部 padding 加在最内层内容容器上，配合 `clipToPadding="false"`。

### 错误 3：消费了 insets

```kotlin
// 错误：返回 CONSUMED 导致子 View 收不到 Insets
ViewCompat.setOnApplyWindowInsetsListener(vb.titleBar) { view, insets ->
    // ...
    WindowInsetsCompat.CONSUMED // ← 子 View 的 Listener 不会被调用
}

// 正确：返回原始 insets
ViewCompat.setOnApplyWindowInsetsListener(vb.titleBar) { view, insets ->
    // ...
    insets // ← 不消费，子 View 可以继续响应
}
```

### 错误 4：在 setContentView 之后调用 enableEdgeToEdge

```kotlin
// 错误：布局已创建，系统栏不会变透明
setContentView(vb.root)
enableEdgeToEdge()

// 正确
enableEdgeToEdge()
setContentView(vb.root)
```

### 错误 5：重复设置 Listener 覆盖

```kotlin
// 错误：第二个 Listener 会覆盖第一个
ViewCompat.setOnApplyWindowInsetsListener(vb.root) { ... } // 被覆盖
ViewCompat.setOnApplyWindowInsetsListener(vb.root) { ... } // 只有这个生效

// 正确：不同 View 设置不同 Listener
ViewCompat.setOnApplyWindowInsetsListener(vb.titleBar) { ... }
ViewCompat.setOnApplyWindowInsetsListener(vb.content) { ... }
```

---

## 13. API 速查表

### WindowInsets 类型

| 类型 | 对应区域 | 常用字段 |
|------|---------|---------|
| `WindowInsetsCompat.Type.statusBars()` | 状态栏 | `.top` |
| `WindowInsetsCompat.Type.navigationBars()` | 导航栏 | `.bottom`, `.left`, `.right` |
| `WindowInsetsCompat.Type.systemBars()` | 状态栏 + 导航栏 | `.top`, `.bottom`, `.left`, `.right` |
| `WindowInsetsCompat.Type.ime()` | 软键盘 | `.bottom` |
| `WindowInsetsCompat.Type.displayCutout()` | 刘海屏/打孔屏 | `.left`, `.top`, `.right`, `.bottom` |

### 常用方法

```kotlin
// 获取 Insets 尺寸
val insets = insets.getInsets(WindowInsetsCompat.Type.systemBars())
// insets.top, insets.bottom, insets.left, insets.right

// 更新 padding（ViewBinding 扩展）
view.updatePadding(left, top, right, bottom)
view.updatePadding(top = statusBarHeight)  // 只更新 top

// 更新 margin
view.updateLayoutParams<ViewGroup.MarginLayoutParams> {
    bottomMargin = navBarHeight
}

// 请求重新分发 Insets
ViewCompat.requestApplyInsets(view)
```

### 依赖

```
// enableEdgeToEdge 来自 activity-ktx
implementation("androidx.activity:activity-ktx:1.9.0+")

// ViewCompat / WindowInsetsCompat 来自 core-ktx
implementation("androidx.core:core-ktx:1.13.0+")
```

---

## 参考

- [官方：Edge-to-Edge 迁移指南](https://developer.android.com/develop/ui/views/layout/edge-to-edge)
- [官方：Support edge-to-edge](https://developer.android.com/develop/ui/compose/layouts/adaptive/support-edge-to-edge)
- [官方：WindowInsets 官方文档](https://developer.android.com/reference/androidx/core/view/WindowInsetsCompat)
