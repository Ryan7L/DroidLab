package per.goweii.refactory.base

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.annotation.LayoutRes
import androidx.annotation.StyleRes
import androidx.appcompat.app.AppCompatActivity
import per.goweii.wanandroid.core.theme.SkinManager
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils

/**
 * Activity 基础类（无 ViewBinding 依赖）。
 *
 * 统一承载动态皮肤主题色覆盖、渐进式 Edge-to-Edge 适配与标准初始化流程；
 * 需要 ViewBinding 的页面请继承 [BaseBindingActivity]。
 */
abstract class BaseActivity(
    @LayoutRes private val contentLayoutId: Int = 0,
) : AppCompatActivity() {

    /**
     * 过渡期默认关闭主动 `enableEdgeToEdge()`，与复用旧 `ActionBarEx` 顶栏的页面保持一致；
     * 已移除 `ActionBarEx` 并自行处理顶部 `statusBars` 与状态栏图标色的页面可重写为 `true`。
     */
    protected open val enableEdgeToEdgeByDefault: Boolean = false

    /**
     * 是否默认在 [applyInsets] 中为根布局叠加底部系统导航栏安全边距（兼容 Android 15+ 强制 Edge-to-Edge）；
     * 已自行在底部栏或全屏页面处理 WindowInsets 的 Activity 可重写为 `false`。
     */
    protected open val applyDefaultBottomSystemBarInset: Boolean = true

    /**
     * 可选的动态主题色覆盖层，默认跟随 [SkinManager] 当前所选皮肤（返回 0 表示使用默认蓝主题）。
     */
    @StyleRes
    protected open fun resolveThemeOverlayRes(): Int = SkinManager.current().overlay ?: 0

    override fun onCreate(savedInstanceState: Bundle?) {
        val overlayRes = resolveThemeOverlayRes()
        if (overlayRes != 0) {
            theme.applyStyle(overlayRes, true)
        }
        if (enableEdgeToEdgeByDefault) {
            enableEdgeToEdge()
        }
        super.onCreate(savedInstanceState)
        setupContentView()
        applyInsets()
        initView(savedInstanceState)
        observeState()
        loadData()
    }

    /**
     * 挂载内容视图，默认在 [contentLayoutId] 非 0 时调用 `setContentView`；
     * ViewBinding 子类可重写此方法完成绑定并设置根视图。
     */
    protected open fun setupContentView() {
        if (contentLayoutId != 0) {
            setContentView(contentLayoutId)
        }
    }

    /**
     * 返回默认应用底部安全边距的根视图，默认为 `android.R.id.content` 的首个子视图。
     */
    protected open fun resolveInsetsRootView(): View? =
        findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0)

    /**
     * Edge-to-Edge 系统栏/刘海/软键盘 Insets 适配入口。
     * 默认在 [applyDefaultBottomSystemBarInset] 为 `true` 时为根视图叠加底部系统导航栏边距。
     */
    protected open fun applyInsets() {
        if (applyDefaultBottomSystemBarInset) {
            resolveInsetsRootView()?.let { EdgeToEdgeUtils.applyBottomSystemBarInset(it) }
        }
    }

    /**
     * 初始化控件、适配器与点击事件，在 [applyInsets] 之后调用。
     */
    protected open fun initView(savedInstanceState: Bundle?) = Unit

    /**
     * 注册 ViewModel 状态流与一次性事件订阅，在 [initView] 之后调用。
     */
    protected open fun observeState() = Unit

    /**
     * 触发页面数据加载。注意配置变更（旋转、切主题）也会重走 onCreate，建议在 ViewModel 内部判重或使用 StateFlow 缓存。
     */
    protected open fun loadData() = Unit
}
