package per.goweii.wanandroid.ui.base

import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.annotation.LayoutRes
import androidx.annotation.StyleRes
import androidx.core.view.WindowCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.SkinManager
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils

/**
 * BottomSheetDialogFragment 基础类（无 ViewBinding 依赖），统一承接动态皮肤主题覆盖、
 * 透明圆角容器、Edge-to-Edge 底部/侧边/IME 安全区避让与默认展开行为。
 * 需要 ViewBinding 的底部弹层请继承 [BaseBindingBottomSheetDialogFragment]。
 */
abstract class BaseBottomSheetDialogFragment(
    @LayoutRes contentLayoutId: Int = 0,
) : BottomSheetDialogFragment(contentLayoutId) {

    /** 是否在默认 [applyInsets] 中为根布局叠加左右与底部系统栏安全区。 */
    protected open val applyDefaultContentInsets: Boolean = true

    /** 底部弹层内包含输入框时设为 `true`，联合系统导航栏与软键盘避让。 */
    protected open val adjustForIme: Boolean = false

    /** 弹窗背后的遮罩透明度（0f ~ 1f）。 */
    protected open val dimAmount: Float = 0.6f

    @StyleRes
    protected open fun resolveThemeOverlayRes(): Int = SkinManager.current().overlay ?: 0

    override fun getTheme(): Int = R.style.AppTheme_BottomSheetDialog

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = BottomSheetDialog(requireContext(), theme)
        val overlayRes = resolveThemeOverlayRes()
        if (overlayRes != 0) {
            dialog.context.theme.applyStyle(overlayRes, true)
        }
        dialog.behavior.apply {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
        dialog.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setDimAmount(dimAmount)
            val lightNav = EdgeToEdgeUtils.isLight(
                dialog.context.themeColor(com.google.android.material.R.attr.colorSurface),
            )
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = lightNav
            }
        }
        return dialog
    }

    override fun onStart() {
        super.onStart()
        val sheetDialog = dialog as? BottomSheetDialog ?: return
        sheetDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(Color.TRANSPARENT)
        sheetDialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        applyInsets()
        initView(savedInstanceState)
        observeState()
        loadData()
    }

    /** 底部弹层系统栏与软键盘 Insets 适配入口。 */
    protected open fun applyInsets() {
        if (applyDefaultContentInsets) {
            view?.let { EdgeToEdgeUtils.applyContentInsets(it, includeIme = adjustForIme) }
        }
    }

    /** 初始化底部弹层控件与点击监听。 */
    protected open fun initView(savedInstanceState: Bundle?) = Unit

    /** 订阅底部弹层关联的状态流。 */
    protected open fun observeState() = Unit

    /** 触发底部弹层所需数据加载。 */
    protected open fun loadData() = Unit
}
