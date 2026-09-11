//package com.ryan.devdroid.common.base
//
//import android.graphics.Color
//import android.os.Build
//import android.os.Bundle
//import android.view.View
//import androidx.activity.SystemBarStyle
//import androidx.activity.enableEdgeToEdge
//import androidx.appcompat.app.AppCompatActivity
//import androidx.core.view.ViewCompat
//import androidx.core.view.WindowInsetsCompat
//import androidx.lifecycle.Lifecycle
//import androidx.lifecycle.lifecycleScope
//import androidx.lifecycle.repeatOnLifecycle
//import androidx.viewbinding.ViewBinding
//import kotlinx.coroutines.CoroutineScope
//import kotlinx.coroutines.launch
//
///**
// * 项目级基类 Activity，统一管理三件事：
// *
// * 1. **Window 配置** — 在 [onCreate] 中调用一次 [enableEdgeToEdge]，配置系统栏透明和对比度底衬。
// *    之后不再重复调用，切换 EdgeMode 时只影响 Insets 分发策略，不重新配置 Window。
// *
// * 2. **Insets 分发** — 根据 [edgeMode] 在 [insetsTargetView] 上安装 [ViewCompat.setOnApplyWindowInsetsListener]，
// *    将 systemBars Insets 转换为 padding 叠加到 [initialPaddingLeft]/[initialPaddingTop]/[initialPaddingRight]/[initialPaddingBottom] 之上。
// *
// * 3. **生命周期** — 提供标准的生命周期钩子：
// *    [beforeSetContentView] → [initViews] → [observeData] → [loadData]
// *
// * ### 使用方式
// *
// * 声明式（推荐）— 在子类中 override [edgeMode]：
// * ```kotlin
// * class HomeActivity : BaseActivity() {
// *     override val vb by lazy { ActivityHomeBinding.inflate(layoutInflater) }
// *     override val edgeMode = EdgeMode.FULL_PADDING
// * }
// * ```
// *
// * 命令式 — 在运行时切换：
// * ```kotlin
// * applyEdgeMode(EdgeMode.TRANSPARENT)
// * ```
// *
// * ### 注意事项
// *
// * - 子类 **不要** 直接给 [insetsTargetView] 设置 [ViewCompat.setOnApplyWindowInsetsListener]，
// *   会覆盖本类的 Listener。需要自定义 Insets 处理请使用 [EdgeMode.CUSTOM] 并 override [onApplyWindowInsets]。
// * - IME（软键盘）不在本类处理范围内，需要键盘避让的页面应自行通过 [WindowInsetsCompat.Type.ime] 处理。
// * - 窗口尺寸（分屏/小窗口/平板适配）不在本类处理范围内，应通过 WindowSizeClass 等独立方案处理。
// */
//abstract class BaseActivity : AppCompatActivity() {
//
//    // ==================== EdgeMode ====================
//
//    /**
//     * Insets 分发策略枚举。所有模式都基于 Edge-to-Edge（系统栏透明），
//     * 区别仅在于 BaseActivity 如何将 systemBars Insets 应用到 [insetsTargetView] 的 padding 上。
//     *
//     * | 模式             | Edge-to-Edge | 状态栏 Insets | 导航栏 Insets | 说明                              |
//     * |-----------------|:---:|:---:|:---:|----------------------------------|
//     * | [NONE]          | ✅  | ❌  | ❌  | BaseActivity 不干预 Insets，系统自行处理 |
//     * | [FULL_PADDING]  | ✅  | ✅  | ✅  | 四边都加 Insets padding              |
//     * | [STATUS_BAR_ONLY]| ✅  | ✅  | ❌  | 仅顶部加状态栏 padding                |
//     * | [NAV_BAR_ONLY]  | ✅  | ❌  | ✅  | 仅底部加导航栏 padding                |
//     * | [TRANSPARENT]   | ✅  | ❌  | ❌  | 透明系统栏，维持初始 padding 不加 Insets  |
//     * | [CUSTOM]        | ✅  | 自定义 | 自定义 | 子类 override [onApplyWindowInsets]  |
//     */
//    enum class EdgeMode {
//        /**
//         * BaseActivity 不干预 Insets。
//         *
//         * Window 仍然处于 Edge-to-Edge 状态（系统栏透明），
//         * 但 BaseActivity 不会为目标 View 设置任何 padding。
//         * 系统默认的 Insets 分发机制会恢复生效。
//         *
//         * 适用场景：页面自行处理 Insets，或页面内容不需要避开系统栏。
//         */
//        NONE,
//
//        /**
//         * 四边 Insets padding。
//         *
//         * 将状态栏（top）和导航栏（bottom）的 Insets 叠加到初始 padding 上。
//         * 内容完全在安全区域内，不会被系统栏遮挡。
//         *
//         * 适用场景：绝大多数普通页面（列表页、表单页、详情页等）。
//         */
//        FULL_PADDING,
//
//        /**
//         * 仅状态栏 Insets padding。
//         *
//         * 只将状态栏（top）的 Insets 叠加到初始 padding 上，
//         * 导航栏方向不加 padding，内容可以延伸到导航栏区域。
//         *
//         * 适用场景：底部有自定义导航栏或 FAB 覆盖导航栏区域的页面。
//         */
//        STATUS_BAR_ONLY,
//
//        /**
//         * 仅导航栏 Insets padding。
//         *
//         * 只将导航栏（bottom）的 Insets 叠加到初始 padding 上，
//         * 状态栏方向不加 padding，内容可以延伸到状态栏区域。
//         *
//         * 适用场景：需要内容延伸到状态栏后面（如沉浸式头部图片），但底部仍需避让导航栏。
//         */
//        NAV_BAR_ONLY,
//
//        /**
//         * 透明系统栏，维持初始 padding。
//         *
//         * 系统栏完全透明，不添加任何 systemBars Insets padding，
//         * 但保留页面在 XML 或 [initViews] 中设置的原始 padding。
//         * 内容会延伸到系统栏区域后面。
//         *
//         * 适用场景：全屏图片/视频、启动页、需要沉浸式视觉效果的页面。
//         *
//         * 注意：此模式使用 [SystemBarStyle.auto]，系统栏图标颜色会自动跟随亮/暗主题。
//         */
//        TRANSPARENT,
//
//        /**
//         * 自定义 Insets 处理。
//         *
//         * 子类 override [onApplyWindowInsets] 完全自行决定如何消费 Insets。
//         * 初始 padding 已通过 [initialPaddingLeft]/[initialPaddingTop]/
//         * [initialPaddingRight]/[initialPaddingBottom] 保存，可直接使用。
//         *
//         * 适用场景：需要特殊 Insets 逻辑的页面（如渐变遮罩、混合 padding、特定子 View 避让等）。
//         *
//         * 示例：
//         * ```kotlin
//         * override fun onApplyWindowInsets(view: View, insets: WindowInsetsCompat): WindowInsetsCompat {
//         *     val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
//         *     view.setPadding(initialPaddingLeft, initialPaddingTop + bars.top, initialPaddingRight, initialPaddingBottom)
//         *     return insets
//         * }
//         * ```
//         */
//        CUSTOM
//    }
//
//    /**
//     * 当前 Insets 分发策略。
//     *
//     * - 可在子类中直接 override 为常量（声明式）：`override val edgeMode = EdgeMode.FULL_PADDING`
//     * - 也可在运行时通过 [applyEdgeMode] 修改（命令式）
//     *
//     * 默认值为 [EdgeMode.NONE]，即 BaseActivity 不干预 Insets。
//     */
//    protected open var edgeMode: EdgeMode = EdgeMode.NONE
//
//    /**
//     * 标记内容是否已就绪（[setContentView] + [initViews] + 初始 padding 保存均已完成）。
//     *
//     * 在此之前调用 [applyEdgeMode] 只会记录 mode 值，不会执行 Window/Insets 操作。
//     * 这样子类可以在 [beforeSetContentView] 或构造阶段安全地设置 [edgeMode]，
//     * 不会因为 View 未就绪而崩溃。
//     */
//    private var contentReady = false
//
//    /**
//     * 运行时切换 Insets 分发策略。
//     *
//     * 调用后会立即重新安装 [ViewCompat.setOnApplyWindowInsetsListener] 并触发
//     * [ViewCompat.requestApplyInsets]，使新的 padding 策略立即生效。
//     *
//     * 注意：此方法只影响 Insets 分发，不会重新调用 [enableEdgeToEdge]。
//     * Window 的 Edge-to-Edge 状态在 [onCreate] 中配置一次后不再改变。
//     *
//     * @param mode 要切换到的 [EdgeMode]
//     */
//    fun applyEdgeMode(mode: EdgeMode) {
//        edgeMode = mode
//        if (!contentReady) return
//        dispatchInsets()
//    }
//
//    /**
//     * [EdgeMode.CUSTOM] 模式的 Insets 回调。
//     *
//     * 子类 override 此方法可完全自定义 Insets 处理逻辑。
//     * 初始 padding 通过 [initialPaddingLeft]、[initialPaddingTop]、
//     * [initialPaddingRight]、[initialPaddingBottom] 获取。
//     *
//     * @param view 接收 Insets 的目标 View（即 [insetsTargetView]）
//     * @param insets 完整的 WindowInsets，可从中提取 [WindowInsetsCompat.Type.systemBars]、
//     *               [WindowInsetsCompat.Type.ime] 等各类 Insets
//     * @return 处理后的 insets，通常直接返回即可
//     */
//    open fun onApplyWindowInsets(view: View, insets: WindowInsetsCompat): WindowInsetsCompat {
//        return insets
//    }
//
//    // ==================== ViewBinding ====================
//
//    /**
//     * 子类的 ViewBinding 实例。
//     *
//     * 推荐使用 lazy 初始化：
//     * ```kotlin
//     * override val vb by lazy { ActivityMainBinding.inflate(layoutInflater) }
//     * ```
//     */
//    protected abstract val vb: ViewBinding
//
//    /**
//     * 接收 Insets padding 的目标 View。
//     *
//     * 默认为 [vb.root]（布局根视图）。如果根布局是 ConstraintLayout 且内容
//     * 在 ScrollView 等子 View 中，子类应 override 为 ScrollView：
//     * ```kotlin
//     * override val insetsTargetView: View
//     *     get() = vb.scrollView
//     * ```
//     *
//     * 这样 padding 会作用在 ScrollView 上，确保滚动内容能正确避开系统栏。
//     */
//    protected open val insetsTargetView: View
//        get() = vb.root
//
//    // ==================== Window 配置 ====================
//
//    /**
//     * 配置 Window 的 Edge-to-Edge 状态。
//     *
//     * 在 [onCreate] 中 [setContentView] 之前调用一次，之后不再重复调用。
//     *
//     * - [EdgeMode.TRANSPARENT]：使用 [SystemBarStyle.auto] 透明系统栏，
//     *   图标颜色自动跟随亮/暗主题；关闭 [isNavigationBarContrastEnforced]，
//     *   防止系统在导航栏上添加半透明底衬。
//     * - 其他模式：使用 [enableEdgeToEdge] 默认配置，开启 [isNavigationBarContrastEnforced]
//     *   保证三键导航模式下导航栏有半透明底衬。
//     *
//     * 注意：[Build.VERSION_CODES.Q]（API 29）以下不支持 [isNavigationBarContrastEnforced]，
//     * 但 [enableEdgeToEdge] 内部会做兼容处理。
//     */
//    private fun configureWindow() {
//        if (edgeMode == EdgeMode.TRANSPARENT) {
//            enableEdgeToEdge(
//                statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
//                navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
//            )
//            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
//                window.isNavigationBarContrastEnforced = false
//            }
//        } else {
//            enableEdgeToEdge()
//            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
//                window.isNavigationBarContrastEnforced = true
//            }
//        }
//    }
//
//    // ==================== Insets 分发 ====================
//
//    /**
//     * [insetsTargetView] 在 Insets 分发前的原始 padding。
//     *
//     * 在 [initViews] 之后、[dispatchInsets] 之前通过 [saveInitialPadding] 保存。
//     * 这样即使子类在 [initViews] 中通过代码设置了 padding，也能被正确记录。
//     *
//     * Insets padding 始终在此基础上 **叠加**，而非覆盖：
//     * ```
//     * 最终 padding = initialPadding + systemBarsInsets
//     * ```
//     *
//     * 这确保了 XML 中设置的 `android:padding` 或代码中设置的 padding 不会丢失。
//     */
//    private var _initialLeft = 0
//    private var _initialTop = 0
//    private var _initialRight = 0
//    private var _initialBottom = 0
//
//    /** 初始左 padding（px），在 [initViews] 完成后保存。子类可在 [onApplyWindowInsets] 中使用。 */
//    protected val initialPaddingLeft get() = _initialLeft
//
//    /** 初始上 padding（px），在 [initViews] 完成后保存。子类可在 [onApplyWindowInsets] 中使用。 */
//    protected val initialPaddingTop get() = _initialTop
//
//    /** 初始右 padding（px），在 [initViews] 完成后保存。子类可在 [onApplyWindowInsets] 中使用。 */
//    protected val initialPaddingRight get() = _initialRight
//
//    /** 初始下 padding（px），在 [initViews] 完成后保存。子类可在 [onApplyWindowInsets] 中使用。 */
//    protected val initialPaddingBottom get() = _initialBottom
//
//    /**
//     * 保存 [insetsTargetView] 的当前 padding 作为初始值。
//     *
//     * 在 [initViews] 之后调用，确保子类通过代码设置的 padding 也被记录。
//     * 仅在 [onCreate] 中执行一次。
//     */
//    private fun saveInitialPadding() {
//        val target = insetsTargetView
//        _initialLeft = target.paddingLeft
//        _initialTop = target.paddingTop
//        _initialRight = target.paddingRight
//        _initialBottom = target.paddingBottom
//    }
//
//    /**
//     * 根据当前 [edgeMode] 安装 [ViewCompat.setOnApplyWindowInsetsListener] 并触发 Insets 分发。
//     *
//     * 核心逻辑：
//     * - [EdgeMode.NONE]：清除 Listener，恢复初始 padding，让系统自行处理。
//     * - 其他模式：安装 Listener，在 systemBars Insets 回调中根据模式计算并设置 padding。
//     * - [EdgeMode.CUSTOM]：委托给子类的 [onApplyWindowInsets]。
//     *
//     * 最后通过 [ViewCompat.requestApplyInsets] 触发一次 Insets 重新分发，
//     * 确保 Listener 立即被调用，不需要等待下一次系统 Insets 事件。
//     */
//    private fun dispatchInsets() {
//        val target = insetsTargetView
//
//        // NONE 模式：清除 Listener，恢复初始 padding，让系统默认行为接管
//        if (edgeMode == EdgeMode.NONE) {
//            ViewCompat.setOnApplyWindowInsetsListener(target, null)
//            target.setPadding(_initialLeft, _initialTop, _initialRight, _initialBottom)
//            return
//        }
//
//        ViewCompat.setOnApplyWindowInsetsListener(target) { v, insets ->
//            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
//            when (edgeMode) {
//                // 四边 Insets 叠加到初始 padding 上
//                EdgeMode.FULL_PADDING ->
//                    v.setPadding(
//                        _initialLeft + bars.left,
//                        _initialTop + bars.top,
//                        _initialRight + bars.right,
//                        _initialBottom + bars.bottom
//                    )
//                // 仅顶部状态栏 Insets
//                EdgeMode.STATUS_BAR_ONLY ->
//                    v.setPadding(_initialLeft, _initialTop + bars.top, _initialRight, _initialBottom)
//                // 仅底部导航栏 Insets
//                EdgeMode.NAV_BAR_ONLY ->
//                    v.setPadding(_initialLeft, _initialTop, _initialRight, _initialBottom + bars.bottom)
//                // 透明系统栏：不加 Insets，只恢复初始 padding
//                EdgeMode.TRANSPARENT ->
//                    v.setPadding(_initialLeft, _initialTop, _initialRight, _initialBottom)
//                // 自定义：委托给子类的 onApplyWindowInsets
//                EdgeMode.CUSTOM ->
//                    return@setOnApplyWindowInsetsListener onApplyWindowInsets(v, insets)
//                // NONE 已在上面提前返回，此处不会执行，仅为消除编译器警告
//                EdgeMode.NONE -> Unit
//            }
//            insets
//        }
//
//        // 触发 Insets 重新分发，使 Listener 立即生效
//        ViewCompat.requestApplyInsets(target)
//    }
//
//    // ==================== 生命周期 ====================
//
//    /**
//     * 标准生命周期流程：
//     *
//     * ```
//     * super.onCreate()
//     *   ↓
//     * beforeSetContentView()    ← 子类可在此做 setContentView 之前的准备工作
//     *   ↓
//     * configureWindow()         ← 配置 Edge-to-Edge（仅执行一次）
//     *   ↓
//     * setContentView(vb.root)   ← 创建 View 层级
//     *   ↓
//     * initViews()               ← 子类初始化 View、设置 Adapter、绑定事件等
//     *   ↓
//     * contentReady = true       ← 标记内容就绪，此后 applyEdgeMode() 可正常工作
//     *   ↓
//     * saveInitialPadding()      ← 保存 initViews 完成后的原始 padding
//     *   ↓
//     * dispatchInsets()          ← 安装 Insets Listener 并触发首次分发
//     *   ↓
//     * observeData()             ← 子类开始观察 Flow/LiveData 等数据流
//     *   ↓
//     * loadData()                ← 子类触发首次网络请求或数据库查询
//     * ```
//     *
//     * 子类 **不应** override 此方法。需要插入逻辑请 override 对应的钩子方法。
//     */
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        beforeSetContentView()
//        configureWindow()
//        setContentView(vb.root)
//        initViews()
//        contentReady = true
//        saveInitialPadding()
//        dispatchInsets()
//        observeData()
//        loadData()
//    }
//
//    /**
//     * 在 [setContentView] 之前调用。
//     *
//     * 适用场景：全屏 Flags、透明状态栏等需要在 View 创建前设置的 Window 属性。
//     * 默认空实现。
//     */
//    protected open fun beforeSetContentView() {}
//
//    /**
//     * View 初始化入口。
//     *
//     * 此时 [vb] 已通过 [setContentView] 绑定到 Window，可以安全访问 View。
//     * 适用场景：设置 Adapter、绑定点击事件、配置 RecyclerView LayoutManager 等。
//     *
//     * 注意：在此方法中设置的 padding 会被 [saveInitialPadding] 记录，
//     * 后续 Insets padding 会在此基础上叠加，不会覆盖。
//     *
//     * 默认空实现。
//     */
//    protected open fun initViews() {}
//
//    /**
//     * 数据观察入口。
//     *
//     * 默认实现使用 [repeatOnLifecycle]（[Lifecycle.State.STARTED]）启动协程，
//     * 并将 scope 传递给 [addObserver]。Activity 进入 STOPPED 状态时协程自动取消，
//     * 回到 STARTED 状态时重新启动。
//     *
//     * 子类通常不需要 override 此方法，只需 override [addObserver] 即可：
//     * ```kotlin
//     * override fun addObserver(scope: CoroutineScope) {
//     *     scope.launch {
//     *         vm.uiState.collect { state -> updateUi(state) }
//     *     }
//     *     scope.launch {
//     *         vm.events.collect { event -> handleEvent(event) }
//     *     }
//     * }
//     * ```
//     *
//     * 如果子类有更复杂的生命周期需求（如需要 [Lifecycle.State.CREATED] 阶段就观察），
//     * 可以直接 override 此方法。
//     */
//    protected open fun observeData() {
//        lifecycleScope.launch {
//            repeatOnLifecycle(Lifecycle.State.STARTED) {
//                addObserver(this)
//            }
//        }
//    }
//
//    /**
//     * 数据加载入口。
//     *
//     * 在 [initViews]、[observeData] 之后调用，用于触发首次网络请求或数据库查询。
//     * 此时 View 已初始化、数据观察已就绪，可以安全地发起异步操作。
//     *
//     * 默认空实现。
//     */
//    protected open fun loadData() {}
//
//    /**
//     * 在 [repeatOnLifecycle]（STARTED）scope 中添加数据观察。
//     *
//     * @param scope 已绑定 [Lifecycle.State.STARTED] 的 [CoroutineScope]，
//     *              Activity 进入 STOPPED 时此 scope 中的协程会自动取消。
//     *
//     * 默认空实现。
//     */
//    protected open fun addObserver(scope: CoroutineScope) {}
//}
