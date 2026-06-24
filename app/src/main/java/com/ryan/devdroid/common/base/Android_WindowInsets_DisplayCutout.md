# Android 窗口边衬区与刘海屏开发详解

> 整理自 Android 官方开发者文档（2026年6月）  
> 涵盖：WindowInsets、Edge-to-Edge、圆角、沉浸模式、刘海屏、软键盘动画

---

## 目录

1. [窗口边衬区概述](#一窗口边衬区概述)
2. [全屏（Edge-to-Edge）显示](#二全屏-edge-to-edge-显示)
3. [圆角屏幕适配](#三圆角屏幕适配)
4. [沉浸模式（隐藏系统栏）](#四沉浸模式隐藏系统栏)
5. [刘海屏（Display Cutout）支持](#五刘海屏-display-cutout-支持)
6. [软键盘控制与动画](#六软键盘控制与动画)
7. [API 速查表](#七api-速查表)

---

## 一、窗口边衬区概述

**来源：** https://developer.android.com/develop/ui/views/layout/insets

### 1.1 什么是窗口边衬区（Window Insets）

窗口边衬区表示屏幕上**应用可与系统界面相交的部分**。自 Android 15（API 35）起，系统默认要求应用布局从屏幕顶部边缘延伸到底部边缘，内容会绘制在状态栏和导航栏（统称**系统栏**）后面。

系统栏的作用：
- **状态栏（Status Bar）**：显示通知和设备状态
- **导航栏（Navigation Bar）**：提供设备导航
- **标题栏（Caption Bar）**：窗口化模式下显示在顶部

### 1.2 主要边衬区类型

| 边衬区类型 | 描述 | 适用场景 |
|------------|------|----------|
| 系统栏边衬区 | 系统界面在 Z 轴上显示于应用上方的区域 | 可点击视图，避免被系统栏遮盖 |
| 刘海屏边衬区 | 屏幕刘海所在区域 | 避免内容与刘海重叠 |
| 系统手势边衬区 | 系统手势优先级高于应用的区域 | 可滑动视图、底部工作表、轮播界面 |
| IME 边衬区 | 软键盘所占区域 | 输入框布局适配 |

### 1.3 四大使用场景

1. **Edge-to-Edge（无边框）**：选择启用，将应用窗口扩展到整个屏幕
2. **沉浸模式**：暂时隐藏系统栏，用于视频、游戏、相册等场景
3. **刘海屏适配**：查询刘海位置，避免重要内容与刘海重叠
4. **键盘过渡**：观察键盘状态变化，支持动画，实现无缝过渡

---

## 二、全屏（Edge-to-Edge）显示

**来源：** https://developer.android.com/develop/ui/views/layout/edge-to-edge

### 2.1 启用无边框显示

**Android 15（targetSdk 35）及以上**自动启用。  
**低版本**需在 `Activity.onCreate()` 中手动调用：

```kotlin
// Kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    WindowCompat.enableEdgeToEdge(window)
    // ...
}
```

```java
// Java
@Override
protected void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    WindowCompat.enableEdgeToEdge(getWindow());
    // ...
}
```

`enableEdgeToEdge()` 默认效果：
- 系统栏变透明
- 三按钮导航模式下导航栏有半透明遮盖层
- 系统图标颜色随深色/浅色主题自动调整

### 2.2 处理系统栏边衬区（避免视觉重叠）

以 FAB（悬浮操作按钮）为例，防止被导航栏遮挡：

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(fab) { v, windowInsets ->
    val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
    v.updateLayoutParams<MarginLayoutParams> {
        leftMargin = insets.left
        bottomMargin = insets.bottom
        rightMargin = insets.right
    }
    WindowInsetsCompat.CONSUMED
}
```

```java
ViewCompat.setOnApplyWindowInsetsListener(fab, (v, windowInsets) -> {
    Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
    MarginLayoutParams mlp = (MarginLayoutParams) v.getLayoutParams();
    mlp.leftMargin = insets.left;
    mlp.bottomMargin = insets.bottom;
    mlp.rightMargin = insets.right;
    v.setLayoutParams(mlp);
    return WindowInsetsCompat.CONSUMED;
});
```

### 2.3 处理刘海屏边衬区（RecyclerView 示例）

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(binding.recyclerView) { v, insets ->
    val bars = insets.getInsets(
        WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
    )
    v.updatePadding(
        left = bars.left,
        top = bars.top,
        right = bars.right,
        bottom = bars.bottom,
    )
    WindowInsetsCompat.CONSUMED
}
```

> **提示：** RecyclerView 同时设置 `android:clipToPadding="false"`，可让列表项滚动时显示在系统栏后面。

### 2.4 处理系统手势边衬区

```kotlin
ViewCompat.setOnApplyWindowInsetsListener(view) { view, windowInsets ->
    val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemGestures())
    view.updatePadding(insets.left, insets.top, insets.right, insets.bottom)
    WindowInsetsCompat.CONSUMED
}
```

系统手势边衬区在 Android 10+ 包含：
- 底部：主屏幕手势区域
- 左右：返回手势区域

### 2.5 Material 组件的边衬区支持

以下组件**自动处理边衬区**，无需手动操作：
- `BottomAppBar`
- `BottomNavigationView`
- `NavigationRailView`
- `NavigationView`

**注意：** `AppBarLayout` **不**自动处理，需要添加 `android:fitsSystemWindows="true"` 来处理顶部边衬区。

### 2.6 向后兼容的边衬区调度

Android 10（API 29）及以下，调用 `WindowInsetsCompat.CONSUMED` 后，边衬区不会调度到同级视图。使用 `ViewGroupCompat#installCompatInsetsDispatch` 修复此问题（需 AndroidX Core 1.16.0-alpha01+）：

```kotlin
val rootView = findViewById(R.id.main)
ViewGroupCompat.installCompatInsetsDispatch(rootView)
```

### 2.7 系统栏透明度控制

**创建透明系统栏：** targetSdk 35 或调用 `enableEdgeToEdge()` 默认参数即可。

**创建半透明状态栏（渐变保护）：**

```xml
<androidx.core.view.insets.ProtectionLayout
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/list_protection"
    android:layout_width="match_parent"
    android:layout_height="match_parent">

    <ScrollView
        android:id="@+id/item_list"
        android:clipToPadding="false"
        android:layout_width="match_parent"
        android:layout_height="match_parent">
        <!--items-->
    </ScrollView>

</androidx.core.view.insets.ProtectionLayout>
```

```kotlin
findViewById<ProtectionLayout>(R.id.list_protection)
    .setProtections(
        listOf(
            GradientProtection(
                WindowInsetsCompat.Side.TOP,
                paneBackgroundColor  // 传入面板背景色
            )
        )
    )
```

### 2.8 全屏对话框

```kotlin
class MyAlertDialogFragment : DialogFragment() {
    override fun onStart() {
        super.onStart()
        dialog?.window?.let { WindowCompat.enableEdgeToEdge(it) }
    }
}
```

### 2.9 修改系统栏图标颜色

```kotlin
// 设置浅色状态栏图标（深色背景时用）
WindowCompat.getInsetsController(window, window.decorView)
    .isAppearanceLightStatusBars = false

// 设置深色状态栏图标（浅色背景时用）
WindowCompat.getInsetsController(window, window.decorView)
    .isAppearanceLightStatusBars = true
```

---

## 三、圆角屏幕适配

**来源：** https://developer.android.com/develop/ui/views/layout/insets/rounded-corners

### 3.1 概述

自 Android 12（API 31）起，可通过 `RoundedCorner` 和 `WindowInsets.getRoundedCorner()` 获取设备屏幕圆角的**半径**和**圆心坐标**，防止界面元素在圆角处被截断。

### 3.2 获取圆角信息并设置边距

以右上角为例，防止关闭按钮被截断：

```kotlin
val insets = rootWindowInsets
val topRight = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT) ?: return

val location = IntArray(2)
closeButton!!.getLocationInWindow(location)
val buttonRightInWindow = location[0] + closeButton.width
val buttonTopInWindow = location[1]

// 在圆角圆弧上找到 45 度角的点
val offset = (topRight.radius * Math.sin(Math.toRadians(45.0))).toInt()
val topBoundary = topRight.center.y - offset
val rightBoundary = topRight.center.x + offset

// 检查是否超出边界
if (buttonRightInWindow < rightBoundary && buttonTopInWindow > topBoundary) return

// 设置外边距以避免截断
val parentLocation = IntArray(2)
getLocationInWindow(parentLocation)
val lp = closeButton.layoutParams as FrameLayout.LayoutParams
lp.rightMargin = Math.max(buttonRightInWindow - rightBoundary, 0)
lp.topMargin = Math.max(topBoundary - buttonTopInWindow, 0)
closeButton.layoutParams = lp
```

### 3.3 自定义布局：防止内容被圆角剪切

通过自定义 `FrameLayout` 在 `onLayout` 中计算安全区域并设置内边距：

```kotlin
class InsetsLayout(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val insets = rootWindowInsets
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && insets != null) {
            applyRoundedCornerPadding(insets)
        }
        super.onLayout(changed, left, top, right, bottom)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun applyRoundedCornerPadding(insets: WindowInsets) {
        val topLeft = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
        val topRight = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)
        val bottomLeft = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)
        val bottomRight = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)

        val leftRadius = max(topLeft?.radius ?: 0, bottomLeft?.radius ?: 0)
        val topRadius = max(topLeft?.radius ?: 0, topRight?.radius ?: 0)
        val rightRadius = max(topRight?.radius ?: 0, bottomRight?.radius ?: 0)
        val bottomRadius = max(bottomLeft?.radius ?: 0, bottomRight?.radius ?: 0)

        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val windowBounds = windowManager.currentWindowMetrics.bounds
        val safeArea = Rect(
            windowBounds.left + leftRadius,
            windowBounds.top + topRadius,
            windowBounds.right - rightRadius,
            windowBounds.bottom - bottomRadius
        )

        val location = intArrayOf(0, 0)
        getLocationInWindow(location)

        val leftMargin = location[0] - windowBounds.left
        val topMargin = location[1] - windowBounds.top
        val rightMargin = windowBounds.right - right - location[0]
        val bottomMargin = windowBounds.bottom - bottom - location[1]

        val layoutBounds = Rect(
            location[0] + paddingLeft,
            location[1] + paddingTop,
            location[0] + width - paddingRight,
            location[1] + height - paddingBottom
        )

        // 只有当 layoutBounds 完全包含 safeArea 时才添加内边距
        if (layoutBounds != safeArea && layoutBounds.contains(safeArea)) {
            setPadding(
                calculatePadding(leftRadius, leftMargin, paddingLeft),
                calculatePadding(topRadius, topMargin, paddingTop),
                calculatePadding(rightRadius, rightMargin, paddingRight),
                calculatePadding(bottomRadius, bottomMargin, paddingBottom)
            )
        }
    }

    private fun calculatePadding(radius: Int, margin: Int, padding: Int): Int =
        (radius - margin - padding).coerceAtLeast(0)
}
```

**核心逻辑：**
- `safeArea`：圆角半径以内的安全矩形
- `layoutBounds`：当前布局加上内边距后的矩形
- 如果 `layoutBounds` 完全包含 `safeArea`，则子视图可能被裁剪，需要加内边距

### 3.4 注意事项

- 对于没有圆角屏幕的设备，这些 API 不产生任何影响
- 还可使用 `getPrivacyIndicatorBounds()` 获取麦克风和摄像头指示器的边界矩形

---

## 四、沉浸模式（隐藏系统栏）

**来源：** https://developer.android.com/develop/ui/views/layout/immersive

### 4.1 适用场景

沉浸模式适用于需要全屏体验的内容，例如：
- 视频播放
- 游戏
- 图片库
- 图书阅读
- 演示幻灯片

> **注意：** 在**窗口化模式**下，标题栏始终可见（即使对于游戏），必须使用 `WindowInsetsCompat.Type.systemBars()` 或 `captionBar()` 避免被遮挡。

### 4.2 隐藏与显示系统栏

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    // ...
    val windowInsetsController =
        WindowCompat.getInsetsController(window, window.decorView)

    // 设置隐藏系统栏后用户交互时的行为
    windowInsetsController.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

    // 监听系统栏可见性变化
    ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { view, windowInsets ->
        if (windowInsets.isVisible(WindowInsetsCompat.Type.navigationBars())
            || windowInsets.isVisible(WindowInsetsCompat.Type.statusBars())) {
            binding.toggleFullscreenButton.setOnClickListener {
                // 隐藏状态栏和导航栏
                windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            binding.toggleFullscreenButton.setOnClickListener {
                // 显示状态栏和导航栏
                windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        ViewCompat.onApplyWindowInsets(view, windowInsets)
    }
}
```

### 4.3 指定隐藏哪些系统栏

| 参数 | 效果 |
|------|------|
| `WindowInsetsCompat.Type.systemBars()` | 同时隐藏状态栏和导航栏 |
| `WindowInsetsCompat.Type.statusBars()` | 仅隐藏状态栏 |
| `WindowInsetsCompat.Type.navigationBars()` | 仅隐藏导航栏 |

### 4.4 指定系统栏隐藏后的行为

| 常量 | 行为 |
|------|------|
| `BEHAVIOR_SHOW_BARS_BY_TOUCH` | 任何用户交互（包括触摸）都会显示系统栏 |
| `BEHAVIOR_SHOW_BARS_BY_SWIPE` | 系统手势（从边缘滑动）显示系统栏 |
| `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE` | 系统手势临时显示系统栏（叠加在内容上，超时后自动隐藏） |

> **推荐：** 对于视频播放等场景使用 `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`，用户滑动可临时查看，超时自动消失。

---

## 五、刘海屏（Display Cutout）支持

**来源：** https://developer.android.com/develop/ui/views/layout/display-cutout

### 5.1 概述

刘海屏（Display Cutout）是某些设备屏幕上延伸到显示区域内的区域，为前置传感器留出空间。Android 9（API 28）起官方支持，制造商在 Android 8.1 也可自行支持。

**前提条件：** 必须先配置 Edge-to-Edge 显示，才能将应用内容呈现到刘海区域。

### 5.2 刘海显示模式（layoutInDisplayCutoutMode）

通过 `WindowManager.LayoutParams.layoutInDisplayCutoutMode` 控制内容与刘海的关系：

| 模式 | 说明 | targetSdk 35 行为 |
|------|------|-------------------|
| `LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT` | 刘海在系统栏内时允许延伸，横屏可能出现黑边 | 非浮动窗口解读为 `ALWAYS` |
| `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` | 始终允许延伸到刘海区域（SDK 35 非浮动窗口唯一有效值） | — |
| `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` | 竖屏和横屏都允许延伸到短边刘海 | 非浮动窗口解读为 `ALWAYS` |
| `LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER` | 永远不与刘海区域重叠 | 非浮动窗口解读为 `ALWAYS` |

### 5.3 通过样式设置刘海模式

```xml
<style name="ActivityTheme">
    <item name="android:windowLayoutInDisplayCutoutMode">
        shortEdges <!-- 可选值：default, shortEdges, never, always -->
    </item>
</style>
```

### 5.4 通过代码获取刘海信息

```kotlin
val displayCutout = ViewCompat.getRootWindowInsets(view)
    ?.getDisplayCutout()

// 获取刘海安全边衬区
displayCutout?.safeInsetTop    // 顶部安全区域
displayCutout?.safeInsetBottom // 底部安全区域
displayCutout?.safeInsetLeft   // 左侧安全区域
displayCutout?.safeInsetRight  // 右侧安全区域
```

### 5.5 模式效果对比

**SHORT_EDGES 竖屏模式**（内容延伸到顶部刘海后面）：
适用于全屏应用，需确保重要内容不与刘海重叠。

**NEVER 模式**（内容不进入刘海区域，可能出现黑边）：
适用于需要精确布局控制，不希望内容与刘海重叠的场景。

### 5.6 最佳实践

1. **注意关键元素位置**：不要让刘海遮盖重要文本、控件或信息
2. **避免交互元素放入刘海区域**：刘海区触控灵敏度可能偏低
3. **使用 WindowInsetsCompat 获取状态栏高度**，避免硬编码（会导致内容重叠）
4. **使用 View.getLocationInWindow()** 而非 `getLocationOnScreen()`，因为应用可能不占满整个屏幕
5. **沉浸式模式结合刘海屏**：使用 `always`、`shortEdges` 或 `never`，而不是默认值，避免内容在模式切换时跳动
6. **处理 MotionEvent** 时使用 `getX()/getY()` 而非 `getRawX()/getRawY()`，避免坐标系差异问题

### 5.7 测试刘海屏

在没有刘海屏设备时，可通过开发者选项模拟：
1. 启用**开发者选项**
2. 在开发者选项中找到**绘制 → 模拟刘海屏**
3. 选择刘海类型（顶部、角落、双刘海等）

---

## 六、软键盘控制与动画

**来源：** https://developer.android.com/develop/ui/views/layout/sw-keyboard

### 6.1 前提条件

必须先配置应用为 Edge-to-Edge（全屏）显示，才能正确处理软键盘边衬区。

### 6.2 检查软键盘可见性

```kotlin
// 方式1：直接读取
val insets = ViewCompat.getRootWindowInsets(view) ?: return
val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
val imeHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom

// 方式2：监听变化（推荐）
ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
    val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
    val imeHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
    insets
}
```

> **注意：** 建议在 `AndroidManifest.xml` 中为相应 Activity 设置 `android:windowSoftInputMode="adjustResize"`，以获得最佳向后兼容性。

### 6.3 与软键盘动画同步

Android 11（API 30）+ 支持使用 `WindowInsetsAnimationCompat` 将应用布局过渡与键盘动画同步。

**整体流程：**

```
onPrepare() → [布局变化] → onStart() → onProgress()（每帧回调）→ onEnd()
```

#### 步骤一：配置回调

```kotlin
ViewCompat.setWindowInsetsAnimationCallback(
    view,
    object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_STOP) {
        // 实现以下方法
    }
)
```

#### 步骤二：记录动画起始状态（onPrepare）

```kotlin
var startBottom = 0f

override fun onPrepare(animation: WindowInsetsAnimationCompat) {
    // 在布局变化前记录视图的初始位置
    startBottom = view.bottom.toFloat()
}
```

#### 步骤三：记录动画结束状态（onStart）

```kotlin
var endBottom = 0f

override fun onStart(
    animation: WindowInsetsAnimationCompat,
    bounds: WindowInsetsAnimationCompat.BoundsCompat
): WindowInsetsAnimationCompat.BoundsCompat {
    // 布局已完成，记录视图的最终位置
    endBottom = view.bottom.toFloat()
    return bounds
}
```

#### 步骤四：每帧同步更新视图位置（onProgress）

```kotlin
override fun onProgress(
    insets: WindowInsetsCompat,
    runningAnimations: MutableList<WindowInsetsAnimationCompat>
): WindowInsetsCompat {
    // 找到 IME 动画
    val imeAnimation = runningAnimations.find {
        it.typeMask and WindowInsetsCompat.Type.ime() != 0
    } ?: return insets

    // 根据动画进度插值计算视图偏移量
    view.translationY =
        (startBottom - endBottom) * (1 - imeAnimation.interpolatedFraction)

    return insets
}
```

#### 步骤五：动画结束清理（onEnd，可选）

```kotlin
override fun onEnd(animation: WindowInsetsAnimationCompat) {
    // 清理所有临时更改
    view.translationY = 0f
}
```

### 6.4 完整 Java 示例

```java
ViewCompat.setWindowInsetsAnimationCallback(
    view,
    new WindowInsetsAnimationCompat.Callback(
        WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_STOP
    ) {
        float startBottom;
        float endBottom;

        @Override
        public void onPrepare(@NonNull WindowInsetsAnimationCompat animation) {
            startBottom = view.getBottom();
        }

        @NonNull
        @Override
        public WindowInsetsAnimationCompat.BoundsCompat onStart(
            @NonNull WindowInsetsAnimationCompat animation,
            @NonNull WindowInsetsAnimationCompat.BoundsCompat bounds
        ) {
            endBottom = view.getBottom();
            return bounds;
        }

        @NonNull
        @Override
        public WindowInsetsCompat onProgress(
            @NonNull WindowInsetsCompat insets,
            @NonNull List<WindowInsetsAnimationCompat> runningAnimations
        ) {
            WindowInsetsAnimationCompat imeAnimation = null;
            for (WindowInsetsAnimationCompat animation : runningAnimations) {
                if ((animation.getTypeMask() & WindowInsetsCompat.Type.ime()) != 0) {
                    imeAnimation = animation;
                    break;
                }
            }
            if (imeAnimation != null) {
                view.setTranslationY(
                    (startBottom - endBottom) * (1 - imeAnimation.getInterpolatedFraction())
                );
            }
            return insets;
        }
    }
);
```

---

## 七、API 速查表

### 7.1 核心类

| 类 / 接口 | 功能 |
|-----------|------|
| `WindowCompat` | 静态工具类，提供 `enableEdgeToEdge()`、`getInsetsController()` |
| `WindowInsetsCompat` | 边衬区信息，兼容旧版本 |
| `WindowInsetsCompat.Type` | 边衬区类型枚举（`systemBars()`、`ime()`、`displayCutout()` 等）|
| `ViewCompat` | 视图工具类，提供 `setOnApplyWindowInsetsListener()`、`setWindowInsetsAnimationCallback()` |
| `WindowInsetsControllerCompat` | 控制系统栏显示/隐藏 |
| `WindowInsetsAnimationCompat` | 边衬区动画回调 |
| `RoundedCorner` | 圆角信息（API 31+）|
| `DisplayCutout` | 刘海屏信息 |
| `ProtectionLayout` | 半透明系统栏渐变保护（AndroidX Core 1.16.0+）|

### 7.2 常用边衬区类型

| 类型方法 | 描述 |
|----------|------|
| `systemBars()` | 系统栏（状态栏 + 导航栏 + 标题栏） |
| `statusBars()` | 仅状态栏 |
| `navigationBars()` | 仅导航栏 |
| `captionBar()` | 仅标题栏（窗口化模式） |
| `displayCutout()` | 刘海屏区域 |
| `ime()` | 软键盘（IME）|
| `systemGestures()` | 系统手势区域 |

### 7.3 刘海屏圆角位置常量

| 常量 | 位置 |
|------|------|
| `RoundedCorner.POSITION_TOP_LEFT` | 左上角 |
| `RoundedCorner.POSITION_TOP_RIGHT` | 右上角 |
| `RoundedCorner.POSITION_BOTTOM_LEFT` | 左下角 |
| `RoundedCorner.POSITION_BOTTOM_RIGHT` | 右下角 |

### 7.4 沉浸模式行为常量

| 常量 | 行为 |
|------|------|
| `BEHAVIOR_SHOW_BARS_BY_TOUCH` | 任何触摸显示系统栏 |
| `BEHAVIOR_SHOW_BARS_BY_SWIPE` | 边缘手势显示系统栏 |
| `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE` | 边缘手势临时显示，超时自动隐藏 |

### 7.5 版本兼容性

| 功能 | 最低 API | 备注 |
|------|----------|------|
| 刘海屏官方支持 | API 28 (Android 9) | 部分厂商在 API 27 已支持 |
| Edge-to-Edge 强制执行 | API 35 (Android 15) | targetSdk 35 自动生效 |
| 圆角 API | API 31 (Android 12) | `RoundedCorner` |
| IME 动画同步 | API 30 (Android 11) | `WindowInsetsAnimationCompat` |
| 手势导航边衬区 | API 29 (Android 10) | `systemGestures()` |

---

## 附录：相关参考资源

- [WindowInsets - 从监听器到布局（Medium）](https://medium.com/androiddevelopers/windowinsets-listeners-to-layouts-8f9ccc8fa4d1)
- [Android 15 强制 Edge-to-Edge 的边衬区处理提示（Medium）](https://medium.com/androiddevelopers/insets-handling-tips-for-android-15s-edge-to-edge-enforcement-872774e8839b)
- [WindowInsetsAnimation 示例（GitHub）](https://github.com/android/user-interface-samples/tree/main/WindowInsetsAnimation)
- [Android 系统栏设计指南](https://developer.android.com/design/ui/mobile/guides/foundations/system-bars)
- [无边框设计指南](https://developer.android.com/design/ui/mobile/guides/layout-and-content/edge-to-edge)
