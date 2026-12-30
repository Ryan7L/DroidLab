package per.goweii.wanandroid.ui.base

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
 * 统一承载动态皮肤主题色覆盖、Edge-to-Edge 适配与标准初始化流程；
 * 需要 ViewBinding 的页面请继承 [BaseBindingActivity]。
 */
abstract class BaseActivity(
    @LayoutRes private val contentLayoutId: Int = 0,
) : AppCompatActivity() {

    /**
     * 是否在 [applyInsets] 中为根布局预留底部和侧边安全区域。
     * 已自行在底部栏或全屏页面处理 WindowInsets 的 Activity 可重写为 `false`。
     */
    protected open val applyDefaultBottomSystemBarInset: Boolean = true

    /**
     * 可选的自定义主题覆盖层。返回 0 表示跟随 [SkinManager]（自动处理 Material You 动态取色与 5 套 M3 皮肤）。
     */
    @StyleRes
    protected open fun resolveThemeOverlayRes(): Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        SkinManager.applyTo(this, resolveThemeOverlayRes())
        // 允许背景画到系统栏后面，时间、电量和导航键仍然可见。
        // 顶部由 TopBarLayout 或页面自己的占位处理，避免根布局和标题栏各留一次空白。
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        EdgeToEdgeUtils.applyBarColors(this)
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
     * 顶栏自行适配顶部，根视图默认只避让侧边和底部。
     */
    protected open fun applyInsets() {
        if (applyDefaultBottomSystemBarInset) {
            resolveInsetsRootView()?.let { EdgeToEdgeUtils.applyContentInsets(it) }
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
