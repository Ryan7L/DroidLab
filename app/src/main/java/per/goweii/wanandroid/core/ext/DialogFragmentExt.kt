package per.goweii.wanandroid.core.ext

import android.content.Context
import android.content.ContextWrapper
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager

/**
 * 从任意 [Context] 向上解包查找宿主 [FragmentActivity]。
 */
fun Context.findFragmentActivity(): FragmentActivity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is FragmentActivity) return current
        current = current.baseContext
    }
    return null
}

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
