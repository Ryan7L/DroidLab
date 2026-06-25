package com.ryan.devdroid.common.base

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.OnBackPressedCallback
import androidx.annotation.CallSuper
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import com.ryan.devdroid.common.manager.LoadingManager
import com.ryan.devdroid.common.manager.LoadingType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 应用 Activity 基类，提供以下能力：
 * - ViewBinding 泛型自动绑定
 * - ViewModel 泛型注入（通过子类覆盖）
 * - Edge-to-Edge（边到边）全屏显示
 * - 沉浸模式（Immersive Mode）系统栏隐藏
 * - WindowInsets 生命周期回调
 * - 返回键统一拦截
 *
 */
abstract class BaseActivity : AppCompatActivity() {
    
    // ─── Binding ─────────────────────────────────────────────────────────────
    
    private var _binding: ViewBinding? = null
    protected val binding: ViewBinding get() = requireNotNull(_binding) { "Binding accessed before onCreate or after onDestroy" }
    
    /** 子类提供 ViewBinding inflate 方式，例如：`ActivityMainBinding::inflate` */
    abstract fun inflateViewBinding(inflater: LayoutInflater): ViewBinding
    
    
    private var _vm: ViewModel? = null
    
    protected val vm: ViewModel get() = requireNotNull(_vm) { "ViewModel accessed before onCreate or after onDestroy" }
    
    protected open fun injectViewModel() = Unit
    
    
    private var loadingManager: LoadingManager? = null
    // ─── 配置项（子类 override 以修改行为）──────────────────────────────────
    
    /**
     * 是否启用 Edge-to-Edge（边到边）显示。
     * 开启后：
     *  - 状态栏和导航栏变透明
     *  - 应用布局延伸到系统栏后面
     *  - 需在子类 [onApplySystemBarInsets] 中处理 Insets 防遮挡
     *
     * 注：targetSdk 35 + 时系统自动启用，此标志在旧版本中生效。
     * 默认：true
     *
     * 注:边到边是为了扩展屏幕，让屏幕侵入系统栏，而 insets是为了保护关键UI不会被系统栏遮挡
     */
    protected open val enableEdgeToEdge: Boolean = true
    
    /**
     * 是否启用沉浸模式（隐藏状态栏 + 导航栏）。
     * 适用场景：全屏视频、游戏、图片浏览、阅读等。
     *
     * 隐藏后的系统栏重新显示行为由 [immersiveBehavior] 控制。
     * 默认：false
     */
    protected open val enableImmersiveMode: Boolean = false
    
    /**
     * 沉浸模式下，用户手势触发系统栏重新显示的行为。
     * 仅在 [enableImmersiveMode] = true 时生效。
     *
     * - [ImmersiveBehavior.SHOW_BY_SWIPE]：从边缘滑动显示系统栏（持久）
     * - [ImmersiveBehavior.SHOW_TRANSIENT_BY_SWIPE]：从边缘滑动临时显示，超时后自动消失（推荐视频/游戏）
     *
     * 默认：[ImmersiveBehavior.SHOW_TRANSIENT_BY_SWIPE]
     */
    protected open val immersiveBehavior: ImmersiveBehavior =
        ImmersiveBehavior.SHOW_TRANSIENT_BY_SWIPE
    
    /**
     * 状态栏图标/文字颜色是否使用深色（适配浅色背景）。
     * - true  → 深色图标（适合白色/浅色状态栏背景）
     * - false → 浅色图标（适合深色状态栏背景）
     *
     * 仅在 [enableEdgeToEdge] = true 时生效。
     * 默认：true（深色图标）
     */
    protected open val lightStatusBarIcons: Boolean = true
    
    /**
     * 导航栏图标颜色是否使用深色（适配浅色背景）。
     * - true  → 深色图标
     * - false → 浅色图标
     *
     * 仅在 [enableEdgeToEdge] = true 时生效。
     * 默认：true（深色图标）
     */
    protected open val lightNavigationBarIcons: Boolean = true
    
    // ─── 内部成员 ─────────────────────────────────────────────────────────────
    
    /** WindowInsetsController，用于控制系统栏的显示/隐藏和外观 */
    lateinit var windowInsetsController: WindowInsetsControllerCompat
        private set
    
    // ─── 生命周期 ─────────────────────────────────────────────────────────────
    
    @CallSuper
    override fun onCreate(savedInstanceState: Bundle?) {
        // ① Edge-to-Edge 必须在 super.onCreate 和 setContentView 之前调用
        if (enableEdgeToEdge) {
            WindowCompat.enableEdgeToEdge(window)
        }
        
        super.onCreate(savedInstanceState)
        
        runCatching {
            _binding = inflateViewBinding(layoutInflater)
            setContentView(binding.root)
        }
        
        // ② 初始化 InsetsController
        // ② 初始化 InsetsController
        windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        
        // ③ 配置 Edge-to-Edge 附加选项
        if (enableEdgeToEdge) {
            setupEdgeToEdge()
        }
        
        // ④ 配置沉浸模式
        if (enableImmersiveMode) {
            setupImmersiveMode()
        }
        
        // ⑤ 注册 Insets 监听
        setupWindowInsetsListener()
        
        // ⑥ 初始化返回键
        setupOnBackPressed()
        
        // ⑦ 子类初始化
        initView(savedInstanceState)
        observeData()
        loadData()
        
    }
    
    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                addObserver(this)
            }
        }
    }
    
    /**
     * 在此处添加业务数据观察。
     *
     * [scope] 已绑定 [Lifecycle.State.STARTED]，每次从后台回到前台会重新执行，
     * 上一次启动的协程会在进入后台时自动取消，无需手动管理。
     *
     * 推荐写法：
     * ```
     * override fun addObserver(scope: CoroutineScope) {
     *     super.addObserver(scope)
     *     scope.launch {
     *         vm.someFlow.collect { ... }
     *     }
     * }
     * ```
     */
    protected open fun addObserver(scope: CoroutineScope) {}
    override fun onDestroy() {
        super.onDestroy()
        clearLoading()
        _binding = null
    }
    
    protected fun showLoading(type: LoadingType) {
        if (loadingManager == null) {
            loadingManager = LoadingManager(this, binding.root)
        }
        loadingManager?.show(type)
    }
    
    protected fun dismissLoading(type: LoadingType) {
        loadingManager?.dismiss(type)
    }
    
    protected fun clearLoading() {
        loadingManager?.clear()
    }
    
    // ─── 边到边设置 ───────────────────────────────────────────────────────────
    
    private fun setupEdgeToEdge() {
        // 系统栏图标颜色
        windowInsetsController.apply {
            isAppearanceLightStatusBars = lightStatusBarIcons
            isAppearanceLightNavigationBars = lightNavigationBarIcons
        }
    }
    
    // ─── 沉浸模式设置 ──────────────────────────────────────────────────────────
    
    private fun setupImmersiveMode() {
        windowInsetsController.systemBarsBehavior = when (immersiveBehavior) {
            ImmersiveBehavior.SHOW_BY_SWIPE -> WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            ImmersiveBehavior.SHOW_TRANSIENT_BY_SWIPE -> WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        hideSystemBars()
    }
    
    /**
     * 隐藏状态栏 + 导航栏（进入沉浸模式）。
     * 可在子类中主动调用，例如视频全屏时。
     */
    fun hideSystemBars() {
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
    }
    
    /**
     * 显示状态栏 + 导航栏（退出沉浸模式）。
     * 可在子类中主动调用，例如弹出控制栏时。
     */
    fun showSystemBars() {
        windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
    }
    
    /**
     * 单独控制状态栏的显示/隐藏。
     */
    fun setStatusBarVisible(visible: Boolean) {
        if (visible) windowInsetsController.show(WindowInsetsCompat.Type.statusBars())
        else windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
    }
    
    /**
     * 单独控制导航栏的显示/隐藏。
     */
    fun setNavigationBarVisible(visible: Boolean) {
        if (visible) windowInsetsController.show(WindowInsetsCompat.Type.navigationBars())
        else windowInsetsController.hide(WindowInsetsCompat.Type.navigationBars())
    }
    
    // ─── Insets 监听 ──────────────────────────────────────────────────────────
    
    private fun setupWindowInsetsListener() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            // 系统栏可见性变化回调
            val systemBarsVisible =
                windowInsets.isVisible(WindowInsetsCompat.Type.statusBars()) || windowInsets.isVisible(
                    WindowInsetsCompat.Type.navigationBars()
                )
            onSystemBarsVisibilityChanged(systemBarsVisible)
            
            if (enableEdgeToEdge) {
                // 同时考虑系统栏 + 刘海屏的安全区域
                val insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
                )
                onApplySystemBarInsets(
                    left = insets.left,
                    top = insets.top,
                    right = insets.right,
                    bottom = insets.bottom
                )
            }
            
            // IME（软键盘）边衬区变化回调
            val imeInsets = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = windowInsets.isVisible(WindowInsetsCompat.Type.ime())
            onApplyImeInsets(imeVisible, imeInsets.bottom)
            
            ViewCompat.onApplyWindowInsets(view, windowInsets)
        }
    }
    
    // ─── 子类可覆盖的回调 ─────────────────────────────────────────────────────
    
    /**
     * 系统栏（状态栏 + 导航栏 + 刘海屏）边衬区回调。
     * 当 [enableEdgeToEdge] = true 时，每次 Insets 应用时触发。
     *
     * 子类通过此方法为根视图或特定子视图设置 padding / margin，
     * 防止内容被系统栏遮挡。
     *
     * 示例：
     * ```kotlin
     * override fun onApplySystemBarInsets(left: Int, top: Int, right: Int, bottom: Int) {
     *     binding.toolbar.updatePadding(top = top)
     *     binding.bottomNav.updatePadding(bottom = bottom)
     * }
     * ```
     *
     * @param left   左侧安全边距（px），含导航栏或刘海屏
     * @param top    顶部安全边距（px），含状态栏或刘海屏
     * @param right  右侧安全边距（px），含导航栏或刘海屏
     * @param bottom 底部安全边距（px），含导航栏
     */
    protected open fun onApplySystemBarInsets(left: Int, top: Int, right: Int, bottom: Int) = Unit
    
    /**
     * 软键盘（IME）边衬区变化回调。
     *
     * @param visible    软键盘当前是否可见
     * @param bottomInset 软键盘高度（px），键盘隐藏时为 0
     */
    protected open fun onApplyImeInsets(visible: Boolean, bottomInset: Int) = Unit
    
    /**
     * 系统栏可见性变化回调（适用于沉浸模式场景）。
     * 当系统栏显示/隐藏时触发，可用于同步显示/隐藏应用内控件。
     *
     * 示例：
     * ```kotlin
     * override fun onSystemBarsVisibilityChanged(visible: Boolean) {
     *     binding.playerControls.isVisible = visible
     * }
     * ```
     *
     * @param visible true = 系统栏可见，false = 系统栏已隐藏
     */
    protected open fun onSystemBarsVisibilityChanged(visible: Boolean) = Unit
    
    // ─── 返回键 ───────────────────────────────────────────────────────────────
    
    private fun setupOnBackPressed() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!onInterceptBackPressed()) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }
    
    /**
     * 拦截返回键事件。
     * 返回 true 表示事件已消费（不执行默认返回），返回 false 则执行默认返回。
     *
     * 示例（侧边栏关闭优先）：
     * ```kotlin
     * override fun onInterceptBackPressed(): Boolean {
     *     if (binding.drawer.isOpen) {
     *         binding.drawer.close()
     *         return true
     *     }
     *     return false
     * }
     * ```
     */
    protected open fun onInterceptBackPressed(): Boolean = false
    
    // ─── 子类初始化入口（必须实现）────────────────────────────────────────────
    
    /** 初始化 View：设置 RecyclerView、Adapter、点击事件等 */
    protected open fun initView(savedInstanceState: Bundle?) = Unit
    
    /** 初始化数据：触发 ViewModel 请求、观察 Flow/LiveData 等 */
    protected open fun loadData() = Unit
    
    // ─── 枚举 ─────────────────────────────────────────────────────────────────
    
    /**
     * 沉浸模式下系统栏重新显示的触发行为。
     */
    enum class ImmersiveBehavior {
        /**
         * 从屏幕边缘滑动显示系统栏（持久显示，需再次隐藏）。
         * 适用于：需要用户手动切换全屏/非全屏的场景。
         */
        SHOW_BY_SWIPE,
        
        /**
         * 从屏幕边缘滑动临时显示系统栏（短暂显示后自动消失）。
         * 适用于：视频播放、游戏等全程沉浸的场景（推荐）。
         */
        SHOW_TRANSIENT_BY_SWIPE
    }
}