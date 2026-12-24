package per.goweii.wanandroid.core.util

import android.app.Activity
import android.view.View
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import per.goweii.wanandroid.core.ext.requestApplyInsetsWhenAttached
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor

object EdgeToEdgeUtils {
    private val safeArea = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()

    // 保留原有皮肤的明暗切换阈值。深色模式下标题文字另有自己的阈值。
    fun isLight(@ColorInt color: Int): Boolean = ColorUtils.calculateLuminance(color) >= 0.382

    fun applyBarColors(activity: Activity) {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).apply {
            isAppearanceLightStatusBars = isLight(activity.themeColor(R.attr.colorHeaderBackground))
            isAppearanceLightNavigationBars = isLight(activity.themeColor(com.google.android.material.R.attr.colorSurface))
        }
    }

    fun setDarkStatusIcons(activity: Activity, dark: Boolean) {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            .isAppearanceLightStatusBars = dark
    }

    /** 顶部由标题栏负责。底部与侧边只在窗口的内容容器上处理一次。 */
    fun applyContentInsets(view: View, includeIme: Boolean = false) {
        val left = view.paddingLeft
        val right = view.paddingRight
        val bottom = view.paddingBottom
        // 键盘通常会盖住系统导航栏，联合查询取每一边的最大遮挡量，不能把两者高度相加。
        val types = if (includeIme) safeArea or WindowInsetsCompat.Type.ime() else safeArea
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val safe = insets.getInsets(types)
            v.updatePadding(left = left + safe.left, right = right + safe.right, bottom = bottom + safe.bottom)
            insets
        }
        view.requestApplyInsetsWhenAttached()
    }

    /** 用于阅读页和折叠内容的独立占位，随窗口、刘海和系统栏显隐更新。 */
    fun applyTopSpacer(view: View) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val top = insets.getInsets(safeArea).top
            if (v.layoutParams.height != top) v.updateLayoutParams { height = top }
            insets
        }
        view.requestApplyInsetsWhenAttached()
    }
}
