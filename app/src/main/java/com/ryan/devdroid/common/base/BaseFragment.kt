package com.ryan.devdroid.common.base


import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.annotation.CallSuper
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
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
 * 应用 Fragment 基类，提供以下能力：
 * - ViewBinding 泛型自动绑定（onDestroyView 自动释放）
 * - Insets 生命周期回调（系统栏、刘海屏、IME）
 * - 沉浸模式委托（复用宿主 Activity 的 WindowInsetsController）
 * - 返回键拦截（viewLifecycleOwner 绑定，自动随视图销毁注销）
 *
 * ## Fragment 与 Activity 的 Insets 职责划分
 *
 * ```
 * Activity（BaseActivity）
 *   └─ enableEdgeToEdge()          ← 只能在 Activity 层开启，Fragment 无此能力
 *   └─ WindowInsetsController      ← 沉浸模式控制入口
 *
 * Fragment（BaseFragment）
 *   └─ onApplySystemBarInsets()    ← 处理自身视图的 padding/margin
 *   └─ onApplyImeInsets()          ← 处理软键盘适配
 *   └─ 委托 Activity.windowInsetsController 执行沉浸操作
 * ```
 *
 * ## 重要说明
 *
 * Fragment 的 Insets 监听挂载在 **自身根视图** 上。当 Activity 已开启
 * Edge-to-Edge，系统会将 Insets 从 DecorView 向下分发到子视图树，
 * Fragment 的根视图同样能收到完整的 Insets 信息。
 *
 * 多个 Fragment 叠加时（如 ViewPager2、NavHost），通常只有一个 Fragment
 * 真正负责处理 Insets（如 NavHostFragment 内的当前目标页）。
 * 若多个 Fragment 同时处理同一个方向的 Insets，可能导致重复偏移，
 * 应结合具体布局结构决定由谁处理。
 *
 * @param VB ViewBinding 类型
 */
abstract class BaseFragment : Fragment() {
    
    // ─── Binding ─────────────────────────────────────────────────────────────
    
    private var _binding: ViewBinding? = null
    
    /**
     * ViewBinding 实例。
     * 仅在 [onCreateView] 之后、[onDestroyView] 之前可安全访问。
     * 在其他生命周期节点访问会抛出异常。
     */
    protected val binding: ViewBinding
        get() = requireNotNull(_binding) {
            "Binding accessed outside of onCreateView ~ onDestroyView lifecycle"
        }
    
    private var _vm: ViewModel? = null
    
    protected val vm: ViewModel
        get() = requireNotNull(_vm) {
            "ViewModel accessed outside of onCreateView ~ onDestroyView lifecycle"
        }
    
    protected open fun injectViewModel() = Unit
    protected var loadingManager: LoadingManager? = null
    
    /**
     * 子类提供 ViewBinding inflate 方式。
     *
     * 示例：
     * ```kotlin
     * override fun inflateViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
     *     FragmentArticleBinding.inflate(inflater, container, false)
     * ```
     */
    abstract fun inflateViewBinding(inflater: LayoutInflater, container: ViewGroup?): ViewBinding
    
    // ─── 配置项（子类 override 以修改行为）──────────────────────────────────
    
    /**
     * 是否在此 Fragment 中处理系统栏 Insets（状态栏 + 导航栏 + 刘海屏）。
     *
     * - true（默认）：在 [onApplySystemBarInsets] 中接收 Insets 回调，
     *   由子类决定对哪些视图设置 padding / margin。
     * - false：不处理，适用于以下情况：
     *   - 父 Fragment / Activity 已统一处理，当前 Fragment 只需适配内部内容
     *   - 当前 Fragment 是嵌套结构中的子页面（如 ViewPager2 内的 Tab）
     *
     * 默认：true
     */
    protected open val handleSystemBarInsets: Boolean = true
    
    /**
     * 是否在此 Fragment 中处理 IME（软键盘）Insets。
     *
     * - true（默认）：在 [onApplyImeInsets] 中接收键盘弹出/收起回调。
     * - false：适用于无输入框、或由父容器统一处理键盘适配的场景。
     *
     * 默认：true
     */
    protected open val handleImeInsets: Boolean = true
    
    /**
     * 是否在此 Fragment 激活时请求沉浸模式（隐藏系统栏）。
     *
     * Fragment 本身无法控制 Window，此选项会委托宿主 [BaseActivity]
     * 的 [WindowInsetsControllerCompat] 执行操作。
     * 宿主 Activity 必须已开启 Edge-to-Edge，否则无效。
     *
     * 默认：false
     */
    protected open val enableImmersiveMode: Boolean = false
    
    /**
     * 沉浸模式下系统栏重新显示的行为，与 [BaseActivity.ImmersiveBehavior] 保持一致。
     * 仅在 [enableImmersiveMode] = true 时生效。
     *
     * 默认：[BaseActivity.ImmersiveBehavior.SHOW_TRANSIENT_BY_SWIPE]
     */
    protected open val immersiveBehavior: BaseActivity.ImmersiveBehavior =
        BaseActivity.ImmersiveBehavior.SHOW_TRANSIENT_BY_SWIPE
    
    // ─── 内部成员 ─────────────────────────────────────────────────────────────
    
    /**
     * 宿主 Activity 的 WindowInsetsController 的快捷访问。
     * 仅在 Fragment attached 到 [BaseActivity] 时可用，否则为 null。
     */
    protected val windowInsetsController: WindowInsetsControllerCompat?
        get() = (activity as? BaseActivity)?.windowInsetsController
    
    // ─── 生命周期 ─────────────────────────────────────────────────────────────
    
    @CallSuper
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = inflateViewBinding(inflater, container)
        return binding.root
    }
    
    @CallSuper
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // ① 注册 Insets 监听（挂载在 Fragment 根视图）
        setupWindowInsetsListener()
        
        // ② 注册返回键拦截（绑定 viewLifecycleOwner，视图销毁自动注销）
        setupOnBackPressed()
        
        // ③ 子类初始化
        initView(savedInstanceState)
        observeData()
        loadData()
    }
    
    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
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
    protected open fun addObserver(scope: CoroutineScope) {
    
    }
    
    @CallSuper
    override fun onResume() {
        super.onResume()
        // Fragment 重新可见时，若需要沉浸模式则重新应用
        // （其他 Fragment 可能已改变过系统栏状态）
        if (enableImmersiveMode) {
            applyImmersiveMode()
        }
    }
    
    @CallSuper
    override fun onDestroyView() {
        super.onDestroyView()
        clearLoading()
        _binding = null
    }
    
    protected fun showLoading(type: LoadingType) {
        if (loadingManager == null) {
            loadingManager = LoadingManager(requireContext(), binding.root)
        }
        loadingManager?.show(type)
    }
    
    protected fun dismissLoading(type: LoadingType) {
        loadingManager?.dismiss(type)
    }
    
    protected fun clearLoading() {
        loadingManager?.clear()
    }
    
    // ─── Insets 监听 ──────────────────────────────────────────────────────────
    
    private fun setupWindowInsetsListener() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            
            // 系统栏 + 刘海屏 Insets
            if (handleSystemBarInsets) {
                val insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
                )
                onApplySystemBarInsets(
                    left = insets.left,
                    top = insets.top,
                    right = insets.right,
                    bottom = insets.bottom
                )
                
                // 系统栏可见性变化通知
                val systemBarsVisible =
                    windowInsets.isVisible(WindowInsetsCompat.Type.statusBars()) || windowInsets.isVisible(
                        WindowInsetsCompat.Type.navigationBars()
                    )
                onSystemBarsVisibilityChanged(systemBarsVisible)
            }
            
            // IME（软键盘）Insets
            if (handleImeInsets) {
                val imeVisible = windowInsets.isVisible(WindowInsetsCompat.Type.ime())
                val imeBottom = windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                onApplyImeInsets(imeVisible, imeBottom)
            }
            
            ViewCompat.onApplyWindowInsets(view, windowInsets)
        }
    }
    
    // ─── 沉浸模式 ─────────────────────────────────────────────────────────────
    
    private fun applyImmersiveMode() {
        val controller = windowInsetsController ?: return
        controller.systemBarsBehavior = when (immersiveBehavior) {
            BaseActivity.ImmersiveBehavior.SHOW_BY_SWIPE -> WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            BaseActivity.ImmersiveBehavior.SHOW_TRANSIENT_BY_SWIPE -> WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
    
    /**
     * 隐藏系统栏（委托宿主 Activity 执行）。
     * 宿主 Activity 必须已开启 Edge-to-Edge，否则无效。
     */
    fun hideSystemBars() {
        windowInsetsController?.hide(WindowInsetsCompat.Type.systemBars())
    }
    
    /**
     * 显示系统栏（委托宿主 Activity 执行）。
     */
    fun showSystemBars() {
        windowInsetsController?.show(WindowInsetsCompat.Type.systemBars())
    }
    
    /**
     * 单独控制状态栏的显示/隐藏。
     */
    fun setStatusBarVisible(visible: Boolean) {
        if (visible) windowInsetsController?.show(WindowInsetsCompat.Type.statusBars())
        else windowInsetsController?.hide(WindowInsetsCompat.Type.statusBars())
    }
    
    /**
     * 单独控制导航栏的显示/隐藏。
     */
    fun setNavigationBarVisible(visible: Boolean) {
        if (visible) windowInsetsController?.show(WindowInsetsCompat.Type.navigationBars())
        else windowInsetsController?.hide(WindowInsetsCompat.Type.navigationBars())
    }
    
    // ─── 子类可覆盖的回调 ─────────────────────────────────────────────────────
    
    /**
     * 系统栏（状态栏 + 导航栏 + 刘海屏）边衬区回调。
     * 当 [handleSystemBarInsets] = true 时，每次 Insets 分发时触发。
     *
     * 示例（全屏 Fragment，Toolbar 适配状态栏）：
     * ```kotlin
     * override fun onApplySystemBarInsets(left: Int, top: Int, right: Int, bottom: Int) {
     *     binding.toolbar.updatePadding(top = top)
     *     binding.recyclerView.updatePadding(bottom = bottom)
     * }
     * ```
     *
     * 示例（嵌套在 BottomSheet 内，只需处理底部）：
     * ```kotlin
     * override fun onApplySystemBarInsets(left: Int, top: Int, right: Int, bottom: Int) {
     *     binding.bottomActions.updatePadding(bottom = bottom)
     * }
     * ```
     *
     * @param left   左侧安全边距（px）
     * @param top    顶部安全边距（px），含状态栏 + 刘海屏
     * @param right  右侧安全边距（px）
     * @param bottom 底部安全边距（px），含导航栏
     */
    protected open fun onApplySystemBarInsets(left: Int, top: Int, right: Int, bottom: Int) = Unit
    
    /**
     * IME（软键盘）边衬区变化回调。
     * 当 [handleImeInsets] = true 时触发。
     *
     * 示例（输入框随键盘上移）：
     * ```kotlin
     * override fun onApplyImeInsets(visible: Boolean, bottomInset: Int) {
     *     binding.inputLayout.updateLayoutParams<MarginLayoutParams> {
     *         bottomMargin = bottomInset
     *     }
     * }
     * ```
     *
     * @param visible     软键盘当前是否可见
     * @param bottomInset 软键盘高度（px），隐藏时为 0
     */
    protected open fun onApplyImeInsets(visible: Boolean, bottomInset: Int) = Unit
    
    /**
     * 系统栏可见性变化回调（沉浸模式场景下有用）。
     * 当 [handleSystemBarInsets] = true 时触发。
     *
     * 示例（视频播放器控制栏同步显示/隐藏）：
     * ```kotlin
     * override fun onSystemBarsVisibilityChanged(visible: Boolean) {
     *     binding.playerControls.isVisible = visible
     * }
     * ```
     *
     * @param visible true = 系统栏当前可见，false = 已隐藏
     */
    protected open fun onSystemBarsVisibilityChanged(visible: Boolean) = Unit
    
    // ─── 返回键 ───────────────────────────────────────────────────────────────
    
    private fun setupOnBackPressed() {
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,                 // 绑定视图生命周期，onDestroyView 后自动注销
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!onInterceptBackPressed()) {
                        isEnabled = false       // 禁用自身，让事件继续传递到上层
                        requireActivity().onBackPressedDispatcher.onBackPressed()
                    }
                }
            })
    }
    
    /**
     * 拦截返回键事件。
     * 返回 true 表示事件已消费；返回 false 则继续向上传递（Activity 或系统处理）。
     *
     * 示例（底部弹出面板关闭优先）：
     * ```kotlin
     * override fun onInterceptBackPressed(): Boolean {
     *     if (binding.bottomSheet.state == BottomSheetBehavior.STATE_EXPANDED) {
     *         binding.bottomSheet.state = BottomSheetBehavior.STATE_COLLAPSED
     *         return true
     *     }
     *     return false
     * }
     * ```
     */
    protected open fun onInterceptBackPressed(): Boolean = false
    
    // ─── 子类初始化入口（必须实现）────────────────────────────────────────────
    
    /** 初始化 View：设置 RecyclerView、Adapter、点击监听等 */
    protected abstract fun initView(savedInstanceState: Bundle?)
    
    /** 初始化数据：触发 ViewModel 请求、观察 Flow / LiveData 等 */
    protected abstract fun loadData()
}