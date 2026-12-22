package per.goweii.wanandroid.core.util

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * Edge-to-Edge WindowInsets 适配工具（适配 Android 15/16/17 强制全面屏底栏避让）
 */
object EdgeToEdgeUtils {

    /**
     * 为 View 底部自动叠加系统导航栏高度（保留原有 padding）
     */
    @JvmStatic
    fun applyBottomSystemBarInset(view: View) {
        val initialBottom = view.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            v.updatePadding(bottom = initialBottom + bottom)
            insets
        }
        if (view.isAttachedToWindow) {
            ViewCompat.requestApplyInsets(view)
        }
    }

    /**
     * 为包含输入框的容器底部叠加系统导航栏与软键盘（IME）高度（保留原有 padding）
     */
    @JvmStatic
    fun applyBottomSystemBarAndImeInset(view: View) {
        val initialBottom = view.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bottom = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            ).bottom
            v.updatePadding(bottom = initialBottom + bottom)
            insets
        }
        if (view.isAttachedToWindow) {
            ViewCompat.requestApplyInsets(view)
        }
    }
}
