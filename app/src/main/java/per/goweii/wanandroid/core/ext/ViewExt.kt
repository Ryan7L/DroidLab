package per.goweii.wanandroid.core.ext

import android.content.Context
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * 防重复点击监听，使用单调时钟避免系统时间跳变影响；[intervalMs] 为最小点击间隔（毫秒）。
 */
fun View.setOnDebouncedClickListener(
    intervalMs: Long = 500L,
    onClick: (View) -> Unit,
) {
    var lastClickElapsedMs = -1L
    setOnClickListener { view ->
        val currentElapsedMs = SystemClock.elapsedRealtime()
        if (lastClickElapsedMs < 0L || currentElapsedMs - lastClickElapsedMs >= intervalMs) {
            lastClickElapsedMs = currentElapsedMs
            onClick(view)
        }
    }
}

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

fun View?.setPadding(px: Int) = this?.run {
    setPadding(px, px, px, px)
}

fun View?.visible() {
    this?.visibility = View.VISIBLE
}

fun View?.gone() {
    this?.visibility = View.GONE
}

fun View?.invisible() {
    this?.visibility = View.INVISIBLE
}

fun View?.onPreDraw(block: View.() -> Unit) = this?.run {
    viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
        override fun onPreDraw(): Boolean {
            if (viewTreeObserver.isAlive) {
                viewTreeObserver.removeOnPreDrawListener(this)
            }
            block.invoke(this@run)
            return true
        }
    })
}

fun View?.measureSize(): IntArray? {
    this?.apply {
        var lp: ViewGroup.LayoutParams? = layoutParams
        if (lp == null) {
            lp = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }
        val widthSpec = ViewGroup.getChildMeasureSpec(0, 0, lp.width)
        val lpHeight = lp.height
        val heightSpec = if (lpHeight > 0) {
            View.MeasureSpec.makeMeasureSpec(lpHeight, View.MeasureSpec.EXACTLY)
        } else {
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        }
        measure(widthSpec, heightSpec)
        return intArrayOf(measuredWidth, measuredHeight)
    }
    return null
}
