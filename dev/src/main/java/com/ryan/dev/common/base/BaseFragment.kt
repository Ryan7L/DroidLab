package com.ryan.dev.common.base

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewbinding.ViewBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 项目级 Fragment 基类。
 *
 * 统一管理以下职责，子类无需重复处理：
 *
 * 1. **ViewBinding** — 通过 [createViewBinding] 创建，基类在 [onDestroyView] 中
 *    自动置 null，防止 ViewPager 等场景下 Fragment 实例存活但 View 已回收导致的内存泄漏。
 *
 * 2. **ViewModel** — [vm] 为可选属性。基类本身不使用 [vm]，仅为子类提供
 *    统一的存放位置。子类可通过 `by viewModels()` 获取独享 ViewModel，
 *    或 `by activityViewModels()` 获取与宿主 Activity 共享的 ViewModel。
 *
 * 3. **生命周期模板** — 提供标准的初始化钩子顺序：
 *    ```
 *    onCreateView  → createViewBinding（子类必须实现）
 *    onViewCreated → applyInsets → initViews → observeData → loadData
 *    onDestroyView → _vb = null
 *    ```
 *    子类按需 override 各钩子，不应 override [onCreateView]、[onViewCreated]、[onDestroyView]。
 *
 * 4. **viewLifecycleOwner** — 数据观察始终绑定 [viewLifecycleOwner] 而非 Fragment 自身，
 *    确保 ViewPager 翻走后 collect 自动停止，不会在 View 已销毁时更新 UI。
 *
 * ## 使用示例
 *
 * ### 两者都有（最常见的业务列表页）
 * ```kotlin
 * class ArticleListFragment : BaseFragment() {
 *     override val vm by viewModels<ArticleListViewModel>()
 *
 *     override fun createViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
 *         FragmentArticleListBinding.inflate(inflater, container, false)
 *
 *     override fun initViews() {
 *         vb.recyclerView.adapter = myAdapter
 *     }
 *
 *     override fun addObserver(scope: CoroutineScope) {
 *         scope.launch { vm.articles.collect { myAdapter.submitList(it) } }
 *     }
 *
 *     override fun loadData() {
 *         vm.refresh()
 *     }
 * }
 * ```
 *
 * ### 只有 ViewBinding（纯展示页）
 * ```kotlin
 * class AboutFragment : BaseFragment() {
 *     override fun createViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
 *         FragmentAboutBinding.inflate(inflater, container, false)
 * }
 * ```
 *
 * ### 共享 ViewModel（与宿主 Activity 共用）
 * ```kotlin
 * class UserAvatarFragment : BaseFragment() {
 *     override val vm by activityViewModels<UserViewModel>()  // 共享 Activity 的 ViewModel
 *
 *     override fun createViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
 *         FragmentUserAvatarBinding.inflate(inflater, container, false)
 *
 *     override fun addObserver(scope: CoroutineScope) {
 *         scope.launch { vm.userState.collect { vb.avatar.load(it.avatarUrl) } }
 *     }
 * }
 * ```
 *
 * ## 注意事项
 *
 * - 子类 **不应** override [onCreateView]、[onViewCreated]、[onDestroyView]。
 *   需要自定义 View 创建逻辑时 override [createViewBinding]。
 * - [vb] 在 [onDestroyView] 后变为 null。如果在异步回调中访问 [vb]，
 *   请使用 `if (_vb != null)` 守卫，或确认已绑定到 [viewLifecycleOwner]。
 * - [observeData] 使用 [viewLifecycleOwner] 而非 `this` 作为 LifecycleOwner。
 *   子类如果 override [observeData]，也必须使用 [viewLifecycleOwner]，否则
 *   ViewPager 翻走后 collect 不会停止，导致在已销毁的 View 上更新 UI。
 * - IME（软键盘）避让不在本类范围内，需要时子类自行通过
 *   [androidx.core.view.WindowInsetsCompat.Type.ime] 处理。
 */
abstract class BaseFragment : Fragment() {

    // ==================== ViewBinding ====================

    /**
     * ViewBinding 的内部持有引用。
     *
     * 在 [onCreateView] 中通过 [createViewBinding] 赋值，在 [onDestroyView] 中置 null。
     * **不要直接访问此字段**，请使用 [vb]。
     *
     * ## 为什么要置 null？
     *
     * ViewPager 中 Fragment 翻走后，`onDestroyView` 被调用但 Fragment 实例仍在
     * FragmentManager 中存活。如果保留 ViewBinding 引用：
     * - 已销毁的 View 树无法被 GC 回收 → 内存泄漏
     * - 异步回调中误用旧 View 引用 → 更新不可见的 View 甚至崩溃
     *
     * 置 null 后，任何对 [vb] 的误访问都会立刻抛 [NullPointerException]，
     * 让问题暴露而非静默失败。
     */
    private var _vb: ViewBinding? = null

    /**
     * 子类的 ViewBinding 实例。
     *
     * 在 [onCreateView] 到 [onDestroyView] 之间有效，其他生命周期阶段为 null。
     *
     * 子类通过 [createViewBinding] 提供 inflate 逻辑，基类负责创建和销毁：
     * ```kotlin
     * override fun createViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
     *     FragmentHomeBinding.inflate(inflater, container, false)
     *
     * override fun initViews() {
     *     vb.recyclerView.adapter = myAdapter  // vb 在此处非 null，智能转型为具体类型
     * }
     * ```
     *
     * ### 安全访问
     *
     * 在异步回调（网络请求、定时器、动画回调）中，View 可能已被销毁。
     * 此时直接访问 [vb] 会抛 [NullPointerException]。使用前应先判空：
     * ```kotlin
     * // ✗ 危险：View 可能已销毁
     * scope.launch {
     *     delay(3000)
     *     vb.title.text = "Done"  // NPE
     * }
     *
     * // ✓ 安全：判空守卫
     * scope.launch {
     *     delay(3000)
     *     _vb?.let { (it as FragmentHomeBinding).title.text = "Done" }
     * }
     * ```
     *
     * 但如果协程绑定的是 [viewLifecycleOwner]（如 [addObserver] 中的 scope），
     * 则 ViewPager 翻走时协程已被取消，不会执行到此处，天然安全。
     *
     * @throws NullPointerException 在 [onDestroyView] 之后访问时抛出。
     */
    protected val vb: ViewBinding
        get() = _vb ?: throw NullPointerException(
            "ViewBinding 已被销毁。Fragment 的 View 仅在 onCreateView ~ onDestroyView 之间有效，" +
            "请在该范围内访问 vb，或使用 _vb?.let { } 判空。"
        )

    // ==================== ViewModel ====================

    /**
     * 子类的 ViewModel 实例（可选）。
     *
     * - **独享 ViewModel**（默认）：Fragment 独有，销毁时一起清除。
     *   ```kotlin
     *   override val vm by viewModels<HomeViewModel>()
     *   ```
     *
     * - **共享 ViewModel**：与宿主 Activity 共用，Activity 销毁时才清除。
     *   ```kotlin
     *   override val vm by activityViewModels<UserViewModel>()
     *   ```
     *
     * - **null**（默认值）：不需要 ViewModel 的页面无需声明。
     *
     * 基类本身不使用 [vm]，仅提供统一存放位置。
     * 子类在 [addObserver] 中通过 `vm` 访问数据流。
     */
    protected open val vm: BaseViewModel? = null

    // ==================== 生命周期 ====================

    /**
     * 创建 View。子类 **不应** override 此方法。
     *
     * 调用 [createViewBinding] 获取 ViewBinding 并返回其根 View。
     * ViewBinding 实例暂存于 [_vb]，在 [onDestroyView] 中置 null。
     *
     * @return ViewBinding 的根 View，由 FragmentManager 管理
     */
    final override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val binding = createViewBinding(inflater, container)
        _vb = binding
        return binding.root
    }

    /**
     * 子类提供 ViewBinding 的 inflate 逻辑。
     *
     * 不需要传 `attachToRoot = true`，基类会通过 [setContentView] 管理根 View 的添加。
     *
     * 示例：
     * ```kotlin
     * override fun createViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
     *     FragmentHomeBinding.inflate(inflater, container, false)
     * ```
     *
     * @param inflater 布局加载器
     * @param container 父容器，可能为 null（Fragment 未 attach 时）
     * @return inflate 后的 ViewBinding 实例
     */
    protected abstract fun createViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): ViewBinding

    /**
     * View 创建完成后的初始化入口。子类 **不应** override 此方法。
     *
     * 执行顺序：
     * ```
     * applyInsets()    ← 为根 View 应用系统栏 Insets 避让
     * initViews()      ← 子类初始化 View、设置 Adapter、绑定事件等
     * observeData()    ← 子类开始观察 Flow/LiveData 等数据流
     * loadData()       ← 子类触发首次网络请求或数据库查询
     * ```
     *
     * 此时 [vb] 非 null 且已绑定到 Window，可以安全访问所有 View。
     * 与 Activity 的 [BaseActivity.loadData] 不同，Fragment 的 [loadData] 在
     * 自身 View 就绪后才调用，因此可以直接操作自己的 View。
     */
    final override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        applyInsets()
        initViews()
        observeData()
        loadData()
    }

    /**
     * 销毁 View 时清理 ViewBinding 引用。子类 **不应** override 此方法。
     *
     * ViewPager 等场景下 Fragment 翻走时触发，但 Fragment 实例仍存活。
     * 置 null 防止内存泄漏，并让误访问立刻暴露而非静默失败。
     *
     * 此方法之后 [vb] 不可访问，直到下一次 [onCreateView] 被调用。
     */
    final override fun onDestroyView() {
        onBeforeDestroyView()
        super.onDestroyView()
        _vb = null
    }

    /**
     * 在 `super.onDestroyView()` 之前调用，此时 [vb] 仍可安全访问。
     *
     * 适用场景：解绑 adapter、移除 listener、取消针对 View 的动画等
     * 需要 View 尚存活时完成的清理。默认空实现。
     */
    protected open fun onBeforeDestroyView() {}

    /**
     * 为根布局应用系统栏 Insets 避让。
     *
     * 默认为 [vb] 的根 View 设置四边系统栏 Insets padding。
     * 当 Fragment 嵌套在已处理 Insets 的 Activity（如 [BaseActivity]）中时，
     * Fragment 通常无需重复处理，override 为空实现即可。
     *
     * 子类需要精细控制时 override：
     * ```kotlin
     * override fun applyInsets() {
     *     ViewCompat.setOnApplyWindowInsetsListener(vb.toolbar) { v, insets ->
     *         val statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars())
     *         v.setPadding(v.paddingLeft, statusBar.top, v.paddingRight, v.paddingBottom)
     *         insets
     *     }
     * }
     * ```
     */
    protected open fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(vb.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    /**
     * View 初始化入口。
     *
     * 此时 [vb] 非 null 且已绑定到 Window，可以安全访问所有 View。
     *
     * 适用场景：设置 Adapter、绑定点击事件、配置 RecyclerView LayoutManager 等。
     * 默认空实现。
     */
    protected open fun initViews() {}

    /**
     * 数据观察入口。
     *
     * 默认实现使用 [viewLifecycleOwner] 的 [repeatOnLifecycle]（[Lifecycle.State.STARTED]）
     * 启动协程，并将 scope 传递给 [addObserver]。
     *
     * **必须使用 [viewLifecycleOwner] 而非 Fragment 自身**，原因：
     * - [viewLifecycleOwner] 的生命周期为 `onCreateView ~ onDestroyView`
     * - Fragment 自身的生命周期为 `onAttach ~ onDetach`（ViewPager 中可能远长于 View）
     * - 使用 Fragment 自身会导致 ViewPager 翻走后 collect 不停止，
     *   在已销毁的 View 上更新 UI → 崩溃或静默失败
     *
     * 子类通常不需要 override 此方法，只需 override [addObserver] 即可：
     * ```kotlin
     * override fun addObserver(scope: CoroutineScope) {
     *     scope.launch {
     *         vm.uiState.collect { state -> updateUi(state) }
     *     }
     * }
     * ```
     *
     * 如果子类有更复杂的生命周期需求（如需要 [Lifecycle.State.CREATED] 阶段就观察），
     * 可以 override 此方法，但仍必须使用 [viewLifecycleOwner]。
     */
    protected open fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                addObserver(this)
            }
        }
    }

    /**
     * 在 [repeatOnLifecycle]（STARTED）scope 中添加数据观察。
     *
     * [scope] 已绑定 [viewLifecycleOwner] 的 [Lifecycle.State.STARTED]，
     * ViewPager 翻走（`onDestroyView`）时协程自动取消，翻回时重新启动。
     *
     * @param scope 已绑定 STARTED 的 [CoroutineScope]，View 销毁时自动取消。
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
     * 在 [initViews]、[observeData] 之后调用，此时 Fragment 自身的 View 已就绪，
     * 可以安全地触发网络请求或数据库查询。
     *
     * 与 [BaseActivity.loadData] 不同，Fragment 的 [loadData] 在
     * [Fragment.onViewCreated] 中调用，此时 Fragment 的 View 已经创建完成，
     * 因此可以直接操作自己的 View（如设置 Loading 状态）。
     *
     * 推荐通过 ViewModel 发起异步请求，结果经由 StateFlow / SharedFlow 分发：
     * ```kotlin
     * override fun loadData() {
     *     vb.progressBar.isVisible = true  // 安全：View 已就绪
     *     vm.refresh()
     * }
     * ```
     *
     * 默认空实现，不需要预加载数据的页面无需 override。
     */
    protected open fun loadData() {}
}
