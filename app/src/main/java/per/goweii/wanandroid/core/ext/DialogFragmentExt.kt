package per.goweii.wanandroid.core.ext

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager

/**
 * 从任意 [Context] 向上解包查找宿主 [Activity]（带自引用保护，防止异常 `ContextWrapper` 死循环）。
 */
fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current != null) {
        if (current is Activity) return current
        val next = (current as? ContextWrapper)?.baseContext ?: return null
        if (next === current) return null
        current = next
    }
    return null
}

/**
 * 从任意 [Context] 向上解包查找宿主 [FragmentActivity]。
 */
fun Context.findFragmentActivity(): FragmentActivity? = findActivity() as? FragmentActivity

/**
 * 安全展示 [DialogFragment]：在状态已保存或宿主已销毁时静默忽略，避免 `IllegalStateException`，
 * 若存在同 [tag] 的旧实例会先移除后再展示。
 */
fun DialogFragment.showSafely(
    fragmentManager: FragmentManager,
    tag: String,
): Boolean {
    if (fragmentManager.isDestroyed || fragmentManager.isStateSaved) return false
    val existing = fragmentManager.findFragmentByTag(tag)
    if (existing != null) {
        fragmentManager.beginTransaction()
            .remove(existing)
            .commitNowAllowingStateLoss()
    }
    show(fragmentManager, tag)
    return true
}

/**
 * 通过 [Context] 查找宿主 [FragmentActivity] 并安全展示 [DialogFragment]。
 */
fun DialogFragment.showSafely(
    context: Context,
    tag: String,
): Boolean {
    val activity = context.findFragmentActivity() ?: return false
    if (activity.isFinishing || activity.isDestroyed) return false
    return showSafely(activity.supportFragmentManager, tag)
}
