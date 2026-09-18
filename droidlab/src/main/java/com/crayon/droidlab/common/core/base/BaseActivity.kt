package com.crayon.droidlab.common.core.base

import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 项目级 Activity 基类。
 *
 * 统一管理以下职责，子类无需重复处理：
 *
 * 1. **Edge-to-Edge** — [onCreate] 中自动调用 [enableEdgeToEdge]，并显式配置
 *    系统栏图标颜色（亮/暗主题），避免部分 OEM ROM 的 [isLightTheme] 推断不可靠。
 *
 * 2. **ViewBinding** — [vb] 为可选属性。非 null 时基类自动完成 [setContentView]
 *    和默认的系统栏 Insets 避让；null 时基类不调用 [setContentView]，
 *    子类需自行管理内容视图（适用于 WebView、Fragment 容器等场景）。
 *
 * 3. **ViewModel** — [vm] 为可选属性。基类本身不使用 [vm]，仅为子类提供
 *    统一的存放位置和文档约定。子类在 [addObserver] 中通过 `vm` 访问数据流。
 *
 * 4. **生命周期模板** — 提供标准的初始化钩子顺序：
 *    `onCreate → enableEdgeToEdge → setContentView → applyInsets → initViews → observeData → loadData`
 *    子类按需 override 各钩子，无需 override [onCreate]。
 *
 * ## 使用示例
 *
 * ### 两者都有（最常见的业务页面）
 * ```kotlin
 * class HomeActivity : BaseActivity() {
 *     override val vb by lazy { ActivityHomeBinding.inflate(layoutInflater) }
 *     override val vm by viewModels<HomeViewModel>()
 *
 *     override fun initViews() {
 *         // 设置 RecyclerView、Adapter 等
 *     }
 *
 *     override fun addObserver(scope: CoroutineScope) {
 *         scope.launch { vm.uiState.collect { updateUi(it) } }
 *     }
 *
 *     override fun loadData() {
 *         vm.refresh()
 *     }
 * }
 * ```
 *
 * ### 只有 ViewBinding（纯展示页、设置页）
 * ```kotlin
 * class AboutActivity : BaseActivity() {
 *     override val vb by lazy { ActivityAboutBinding.inflate(layoutInflater) }
 * }
 * ```
 *
 * ### 只有 ViewModel（无自定义布局，使用代码构建 UI）
 * ```kotlin
 * class ProgressActivity : BaseActivity() {
 *     override val vm by viewModels<ProgressViewModel>()
 *     // 不设置 vb，基类不调用 setContentView，子类自行处理
 * }
 * ```
 *
 * ### 两者都没有（WebView 中间页、跳板 Activity）
 * ```kotlin
 * class RouterActivity : BaseActivity() {
 *     // vb = null, vm = null，基类只做 Edge-to-Edge 配置
 * }
 * ```
 *
 * ## 注意事项
 *
 * - 子类 **不应** override [onCreate]。需要在 [setContentView] 之前执行逻辑，
 *   请使用 [onPreCreate]。
 * - [applyInsets] 默认对 [vb] 的根 View 应用四边系统栏避让。
 *   需要精细控制（如仅避让状态栏、或作用于特定子 View）时 override 即可。
 * - IME（软键盘）避让、窗口尺寸适配（分屏/平板）不在本类范围内，
 *   需要时子类自行通过 [WindowInsetsCompat.Type.ime] 或 WindowSizeClass 处理。
 */
abstract class BaseActivity : AppCompatActivity() {

    // ==================== ViewBinding ====================

    /**
     * 子类的 ViewBinding 实例。
     *
     * - **非 null**（推荐写法）：基类自动调用 [setContentView] 并应用默认 Insets 避让。
     *   ```kotlin
     *   override val vb by lazy { ActivityHomeBinding.inflate(layoutInflater) }
     *   ```
     *
     * - **null**（默认值）：基类不调用 [setContentView]，子类需自行管理内容视图。
     *   适用于 WebView 页面、Fragment 容器、或代码动态构建 UI 的场景。
     *
     * 访问具体 Binding 类型时，使用 [vb] 即可，Kotlin 智能转型会自动推断：
     * ```kotlin
     * override val vb by lazy { ActivityHomeBinding.inflate(layoutInflater) }
     *
     * override fun initViews() {
     *     // vb 在此处已被推断为 ActivityHomeBinding，可直接访问生成方法
     *     vb.recyclerView.adapter = myAdapter
     * }
     * ```
     */
    protected open val vb: ViewBinding? = null

    // ==================== ViewModel ====================

    /**
     * 子类的 ViewModel 实例（可选）。
     *
     * - **非 null**：子类在 [addObserver] 中通过 `vm` 访问数据流。
     *   ```kotlin
     *   override val vm by viewModels<HomeViewModel>()
     *
     *   override fun addObserver(scope: CoroutineScope) {
     *       scope.launch { vm.uiState.collect { ... } }
     *   }
     *   ```
     *
     * - **null**（默认值）：不需要 ViewModel 的页面无需声明。
     *
     * 基类本身不使用 [vm]，仅提供统一存放位置。子类可自行通过
     * `by viewModels()` 或手动创建实例赋值。
     */
    protected open val vm: BaseViewModel? = null

    // ==================== 生命周期 ====================

    /**
     * 标准生命周期流程，子类 **不应** override 此方法。
     *
     * 执行顺序：
     * ```
     * super.onCreate()
     *   ↓
     * onPreCreate()                ← 子类可在此做 setContentView 之前的准备工作
     *   ↓
     * enableEdgeToEdge()           ← 开启 Edge-to-Edge，系统栏透明
     *   ↓
     * configureStatusBarIcons()    ← 显式设置系统栏图标颜色（亮/暗主题）
     *   ↓
     * setContentView(vb.root)      ← 仅当 vb != null 时调用
     *   ↓
     * applyInsets()                ← 为 vb.root 应用系统栏 Insets 避让
     *   ↓
     * initViews()                  ← 子类初始化 View、设置 Adapter、绑定事件等
     *   ↓
     * observeData()                ← 子类开始观察 Flow/LiveData 等数据流
     *   ↓
     * loadData()                   ← 子类触发首次网络请求或数据库查询
     * ```
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onPreCreate()
        enableEdgeToEdge()
        configureStatusBarIcons()
        vb?.let {
            setContentView(it.root)
            applyInsets()
        }
        initViews()
        observeData()
        loadData()
    }

    /**
     * 在 [setContentView] 之前调用。
     *
     * 适用场景：全屏 Flags、透明状态栏等需要在 View 创建前设置的 Window 属性。
     * 默认空实现。
     */
    protected open fun onPreCreate() {}

    /**
     * 配置状态栏和导航栏图标颜色。
     *
     * 亮色主题：深色图标（[WindowCompat.isAppearanceLightStatusBars] = true）
     * 暗色主题：浅色图标（[WindowCompat.isAppearanceLightStatusBars] = false）
     *
     * [enableEdgeToEdge] 内部会根据 [DayNight] 主题自动推断，
     * 但某些 OEM ROM（如 MIUI、EMUI）或自定义 Theme 的 [isLightTheme] 属性不可靠，
     * 这里显式按 [Configuration.UI_MODE_NIGHT_MASK] 判定，确保图标始终可见。
     *
     * 当 [vb] 为 null 时，使用 [Window.getDecorView] 作为 [WindowCompat] 的目标 View。
     */
    private fun configureStatusBarIcons() {
        val isLight = (resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES
        val anchorView = vb?.root ?: window.decorView
        WindowCompat.getInsetsController(window, anchorView).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }

    /**
     * 为 [vb] 的根布局应用系统栏 Insets 避让。
     *
     * 默认将 [WindowInsetsCompat.Type.systemBars] 的 Insets 叠加到根 View 的 padding 上，
     * 保证内容不被状态栏和导航栏遮挡。此方法仅在 [vb] 非 null 时被 [onCreate] 调用。
     *
     * 子类需要更精细的控制时，override 此方法即可。例如：
     *
     * 仅避让状态栏，底部交给沉浸式滚动：
     * ```kotlin
     * override fun applyInsets() {
     *     ViewCompat.setOnApplyWindowInsetsListener(vb.titleBar) { v, insets ->
     *         val statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars())
     *         v.setPadding(v.paddingLeft, statusBar.top, v.paddingRight, v.paddingBottom)
     *         insets
     *     }
     * }
     * ```
     *
     * 或者完全不避让（全屏图片/视频页面）：
     * ```kotlin
     * override fun applyInsets() { /* 空实现，内容铺满全屏 */ }
     * ```
     */
    protected open fun applyInsets() {
        val root = vb?.root ?: return
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    /**
     * View 初始化入口。
     *
     * 此时 [vb] 已通过 [setContentView] 绑定到 Window（如果非 null），
     * 可以安全访问 View。
     *
     * 适用场景：设置 Adapter、绑定点击事件、配置 RecyclerView LayoutManager 等。
     * 默认空实现。
     */
    protected open fun initViews() {}

    /**
     * 数据观察入口。
     *
     * 默认实现使用 [repeatOnLifecycle]（[Lifecycle.State.STARTED]）启动协程，
     * 并将 scope 传递给 [addObserver]。Activity 进入 STOPPED 状态时协程自动取消，
     * 回到 STARTED 状态时重新启动。
     *
     * 子类通常不需要 override 此方法，只需 override [addObserver] 即可：
     * ```kotlin
     * override fun addObserver(scope: CoroutineScope) {
     *     scope.launch {
     *         vm.uiState.collect { state -> updateUi(state) }
     *     }
     *     scope.launch {
     *         vm.events.collect { event -> handleEvent(event) }
     *     }
     * }
     * ```
     *
     * 如果子类有更复杂的生命周期需求（如需要 [Lifecycle.State.CREATED] 阶段就观察），
     * 可以直接 override 此方法。
     */
    protected open fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                addObserver(this)
            }
        }
    }

    /**
     * 在 [repeatOnLifecycle]（STARTED）scope 中添加数据观察。
     *
     * [scope] 已绑定 [Lifecycle.State.STARTED]，每次从后台回到前台会重新执行，
     * 上一次启动的协程会在进入后台时自动取消，无需手动管理。
     *
     * @param scope 已绑定 [Lifecycle.State.STARTED] 的 [CoroutineScope]，
     *              Activity 进入 STOPPED 时此 scope 中的协程会自动取消。
     *
     * 推荐写法：
     * ```kotlin
     * override fun addObserver(scope: CoroutineScope) {
     *     scope.launch {
     *         vm.uiState.collect { state -> updateUi(state) }
     *     }
     * }
     * ```
     *
     * 默认空实现，不需要观察数据的页面无需 override。
     */
    protected open fun addObserver(scope: CoroutineScope) {}

    /**
     * 数据加载入口。
     *
     * 在 [initViews]、[observeData] 之后、[onCreate] 返回之前调用，
     * 用于触发首次网络请求或数据库查询。
     *
     * ## 推荐用法
     *
     * 通过 ViewModel 发起异步请求，结果经由 StateFlow / SharedFlow 分发：
     * ```kotlin
     * override fun loadData() {
     *     vm.refresh()   // 内部启动协程，结果写入 StateFlow
     * }
     * ```
     *
     * ## Fragment 安全须知
     *
     * 此方法在 [onCreate] 末尾执行，此时 **FragmentManager 尚未分发 Fragment 生命周期**，
     * 即 ViewPager / FragmentContainerView 中的 Fragment 连 [Fragment.onAttach] 都未发生，
     * 其 View 不存在。
     *
     * - **安全**：通过 ViewModel 的 StateFlow / SharedFlow 传递数据。
     *   StateFlow 有 `replay` 能力，Fragment 在 `onStart` 后 collect 时自动拿到最新值。
     * - **不安全**：直接访问 Fragment 的 View 或调用 Fragment 的 UI 方法。
     *   ```kotlin
     *   // ✗ 错误：Fragment 的 view 此时为 null
     *   val frag = supportFragmentManager.findFragmentByTag("list") as ListFragment
     *   frag.showLoading()   // NullPointerException
     *
     *   // ✗ 错误：同上，Fragment 尚未 attach
     *   listFragment.updateData(data)  // NullPointerException
     *   ```
     *
     * 如果需要在 Fragment View 就绪后执行操作，应在 Fragment 自身的
     * [Fragment.onViewCreated] 或 [Fragment.onStart] 中触发，
     * 而非在 Activity 的 [loadData] 中直接操作。
     *
     * 默认空实现，不需要预加载数据的页面无需 override。
     */
    protected open fun loadData() {}
}
