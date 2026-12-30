package per.goweii.wanandroid.core.ext

import android.content.Context
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import per.goweii.wanandroid.R

/**
 * 为 Edge-to-Edge 页面按需叠加系统栏（状态栏/导航栏/刘海区）Padding，同时保留 XML 初始 Padding。
 * [consume] 为 `true` 时消费 Insets，不再向下分发给子视图。
 */
fun View.applySystemBarsPadding(
    left: Boolean = false,
    top: Boolean = false,
    right: Boolean = false,
    bottom: Boolean = false,
    consume: Boolean = false,
) {
    val initialLeft = paddingLeft
    val initialTop = paddingTop
    val initialRight = paddingRight
    val initialBottom = paddingBottom

    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val systemBarInsets = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
        )
        view.updatePadding(
            left = initialLeft + if (left) systemBarInsets.left else 0,
            top = initialTop + if (top) systemBarInsets.top else 0,
            right = initialRight + if (right) systemBarInsets.right else 0,
            bottom = initialBottom + if (bottom) systemBarInsets.bottom else 0,
        )
        if (consume) WindowInsetsCompat.CONSUMED else insets
    }
    requestApplyInsetsWhenAttached()
}

/**
 * 若视图已挂载到窗口则立即请求分发 WindowInsets，否则延迟至挂载时一次性触发。
 */
fun View.requestApplyInsetsWhenAttached() {
    if (isAttachedToWindow) {
        ViewCompat.requestApplyInsets(this)
    } else {
        addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(attachedView: View) {
                    attachedView.removeOnAttachStateChangeListener(this)
                    ViewCompat.requestApplyInsets(attachedView)
                }

                override fun onViewDetachedFromWindow(detachedView: View) = Unit
            },
        )
    }
}

/** 将 dp 转换为像素值（向零截断取整）。 */
fun Context.dpToPx(dp: Float): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP,
    dp,
    resources.displayMetrics,
).toInt()

/** 将整数 dp 转换为像素值（向零截断取整）。 */
fun Context.dpToPx(dp: Int): Int = dpToPx(dp.toFloat())

/** 将 dp 转换为像素值（基于当前 View 的 [Context]）。 */
fun View.dpToPx(dp: Float): Int = context.dpToPx(dp)

/** 将整数 dp 转换为像素值（基于当前 View 的 [Context]）。 */
fun View.dpToPx(dp: Int): Int = context.dpToPx(dp)

/**
 * 按当前 [View] 实例独立防连点（使用单调时钟，避免不同按钮互相干扰）。
 */
fun View.setOnDebouncedClickListener(
    delayMs: Long = 500L,
    onClick: (View) -> Unit,
) {
    setOnClickListener { view ->
        val now = SystemClock.elapsedRealtime()
        val lastTime = view.getTag(R.id.tag_click_debounce_time) as? Long
        if (lastTime != null && now - lastTime <= delayMs) {
            return@setOnClickListener
        }
        view.setTag(R.id.tag_click_debounce_time, now)
        onClick(view)
    }
}
