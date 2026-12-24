package per.goweii.wanandroid.core.util

import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText

/**
 * 软键盘弹出/隐藏辅助（原 `InputMethodUtils.java` 的 Kotlin 化）。
 */
object InputMethodUtils {

    /** 隐藏虚拟键盘。 */
    @JvmStatic
    fun hide(v: View) {
        val imm = v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(v.applicationWindowToken, 0)
    }

    /** 显示虚拟键盘。 */
    @JvmStatic
    fun show(v: View) {
        val imm = v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showSoftInput(v, 0)
    }
}
