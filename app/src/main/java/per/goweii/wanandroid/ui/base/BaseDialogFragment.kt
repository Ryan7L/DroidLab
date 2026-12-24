package per.goweii.wanandroid.ui.base

import android.app.Dialog
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.LayoutRes
import androidx.annotation.StyleRes
import androidx.core.view.WindowCompat
import androidx.fragment.app.DialogFragment
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.SkinManager

/**
 * DialogFragment 基础类（无 ViewBinding 依赖），统一承接动态皮肤主题覆盖、
 * 全屏/居中 Edge-to-Edge 窗口配置与生命周期初始化钩子。
 * 需要 ViewBinding 的弹窗请继承 [BaseBindingDialogFragment]。
 */
abstract class BaseDialogFragment(
    @LayoutRes contentLayoutId: Int = 0,
) : DialogFragment(contentLayoutId) {

    /** 是否以全屏 Edge-to-Edge 窗口展示（背景铺满系统状态栏与导航栏背后）。 */
    protected open val fullScreenEdgeToEdge: Boolean = false

    /**
     * 是否以透明全屏 Edge-to-Edge 遮罩包裹居中卡片（保留原 XML 根节点的 `layout_margin` 与
     * `layout_gravity="center"`，同时让背景遮罩铺满系统栏、支持点击外部关闭并自动避让安全区）。
     */
    protected open val centerInWindow: Boolean = false

    /** 弹窗窗口背后的遮罩透明度（0f ~ 1f）。 */
    protected open val dimAmount: Float = 0.6f

    /** 可选的背景模糊半径（仅 Android 12+ / API 31+ 生效，0 表示不开启模糊）。 */
    protected open val backgroundBlurRadiusPx: Int = 0

    /** 弹窗是否处于深色/半透明暗色背景之上，用于自动设置浅色系统栏图标。 */
    protected open val darkBackgroundScrim: Boolean = true

    protected val usesFullScreenWindow: Boolean
        get() = fullScreenEdgeToEdge || centerInWindow

    @StyleRes
    protected open fun resolveThemeOverlayRes(): Int = SkinManager.current().overlay ?: 0

    override fun getTheme(): Int {
        return if (usesFullScreenWindow) {
            R.style.AppTheme_Dialog_FullScreen
        } else {
            super.getTheme()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        val overlayRes = resolveThemeOverlayRes()
        if (overlayRes != 0) {
            dialog.context.theme.applyStyle(overlayRes, true)
        }
        if (usesFullScreenWindow) {
            dialog.window?.let { window ->
                WindowCompat.setDecorFitsSystemWindows(window, false)
                if (dimAmount <= 0f) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    window.setDimAmount(0f)
                } else {
                    window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                    window.setDimAmount(dimAmount)
                }
                if (backgroundBlurRadiusPx > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = backgroundBlurRadiusPx
                    }
                }
                if (dimAmount > 0f || fullScreenEdgeToEdge) {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkBackgroundScrim
                        isAppearanceLightNavigationBars = !darkBackgroundScrim
                    }
                }
            }
        }
        return dialog
    }

    override fun onStart() {
        super.onStart()
        if (usesFullScreenWindow) {
            dialog?.window?.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        applyInsets()
        initView(savedInstanceState)
        observeState()
        loadData()
    }

    /** 弹窗系统栏/刘海/软键盘 Insets 适配入口，在 [initView] 之前调用。 */
    protected open fun applyInsets() = Unit

    /** 初始化弹窗控件与点击监听。 */
    protected open fun initView(savedInstanceState: Bundle?) = Unit

    /** 订阅弹窗关联的状态流。 */
    protected open fun observeState() = Unit

    /** 触发弹窗所需数据加载。 */
    protected open fun loadData() = Unit
}
