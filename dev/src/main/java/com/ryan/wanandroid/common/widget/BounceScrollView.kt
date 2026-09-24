package com.ryan.wanandroid.common.widget

import android.animation.ObjectAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.Interpolator
import androidx.core.content.withStyledAttributes
import androidx.core.widget.NestedScrollView
import com.ryan.wanandroid.R
import kotlin.math.abs
import androidx.core.view.isNotEmpty

class BounceScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : NestedScrollView(context, attrs, defStyleAttr) {

    companion object {
        private const val DEFAULT_DAMPING = 2.0f
        private const val DEFAULT_BOUNCE_DELAY = 400
        private const val DEFAULT_TRIGGER_THRESHOLD = 20
    }

    var isHorizontal: Boolean = false
    var damping: Float = DEFAULT_DAMPING
        set(value) {
            if (value > 0f) field = value
        }
    var incrementalDamping: Boolean = true
    var bounceDelay: Long = DEFAULT_BOUNCE_DELAY.toLong()
        set(value) {
            if (value >= 0) field = value
        }
    var triggerOverScrollThreshold: Int = DEFAULT_TRIGGER_THRESHOLD
        set(value) {
            if (value >= 0) field = value
        }
    var disableBounce: Boolean = false

    private val bounceInterpolator = BounceInterpolator()
    private var childView: View? = null
    private var startY = 0f
    private var startX = 0f
    private var preDelta = 0
    private var overScrolledDistance = 0
    private var bounceAnimator: ObjectAnimator? = null

    var onScrollListener: OnScrollListener? = null
    var onOverScrollListener: OnOverScrollListener? = null

    init {
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        isFillViewport = true
        overScrollMode = OVER_SCROLL_NEVER

        context.withStyledAttributes(attrs, R.styleable.BounceScrollView) {
            damping = getFloat(R.styleable.BounceScrollView_damping, DEFAULT_DAMPING)
            isHorizontal = getInt(R.styleable.BounceScrollView_scrollOrientation, 0) == 1
            incrementalDamping = getBoolean(R.styleable.BounceScrollView_incrementalDamping, true)
            bounceDelay = getInt(R.styleable.BounceScrollView_bounceDelay, DEFAULT_BOUNCE_DELAY).toLong()
            triggerOverScrollThreshold = getInt(R.styleable.BounceScrollView_triggerOverScrollThreshold, DEFAULT_TRIGGER_THRESHOLD)
            disableBounce = getBoolean(R.styleable.BounceScrollView_disableBounce, false)
            isNestedScrollingEnabled = getBoolean(R.styleable.BounceScrollView_nestedScrollingEnabled, true)
        }
    }

    override fun canScrollVertically(direction: Int): Boolean = !isHorizontal

    override fun canScrollHorizontally(direction: Int): Boolean = isHorizontal

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if ((childView == null && isNotEmpty()) || childView !== getChildAt(0)) {
            childView = getChildAt(0)
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val child = childView ?: return super.onTouchEvent(ev)
        if (disableBounce) return super.onTouchEvent(ev)

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = ev.x
                startY = ev.y
            }

            MotionEvent.ACTION_MOVE -> {
                val now = if (isHorizontal) ev.x else ev.y
                val delta = if (isHorizontal) startX - now else startY - now
                val dampingDelta = (delta / calculateDamping(child)).toInt()
                if (isHorizontal) startX = now else startY = now

                val sameDirection = !((preDelta <= 0 && dampingDelta > 0) || (preDelta >= 0 && dampingDelta < 0))
                preDelta = dampingDelta

                if (sameDirection && canMove(dampingDelta)) {
                    overScrolledDistance += dampingDelta
                    if (isHorizontal) {
                        child.translationX = -overScrolledDistance.toFloat()
                    } else {
                        child.translationY = -overScrolledDistance.toFloat()
                    }
                    onOverScrollListener?.onOverScrolling(
                        overScrolledDistance <= 0,
                        abs(overScrolledDistance)
                    )
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                preDelta = 0
                overScrolledDistance = 0
                cancelAnimator()

                val property = if (isHorizontal) TRANSLATION_X else TRANSLATION_Y
                bounceAnimator = ObjectAnimator.ofFloat(child, property, 0f).apply {
                    duration = bounceDelay
                    interpolator = bounceInterpolator
                    onOverScrollListener?.let { listener ->
                        addUpdateListener { animation ->
                            val value = animation.animatedValue as Float
                            listener.onOverScrolling(value <= 0f, abs(value).toInt())
                        }
                    }
                    start()
                }
            }
        }

        return super.onTouchEvent(ev)
    }

    private fun calculateDamping(child: View): Float {
        val translation = if (isHorizontal) child.translationX else child.translationY
        val size = if (isHorizontal) child.measuredWidth else child.measuredHeight
        if (size <= 0) return damping
        val ratio = abs(translation) / size + 0.2f

        return if (incrementalDamping) {
            damping / (1f - ratio * ratio)
        } else {
            damping
        }
    }

    private fun canMove(delta: Int): Boolean =
        if (delta < 0) canMoveFromStart() else canMoveFromEnd()

    private fun canMoveFromStart(): Boolean =
        if (isHorizontal) scrollX == 0 else scrollY == 0

    private fun canMoveFromEnd(): Boolean {
        val child = childView ?: return false
        val maxOffset = if (isHorizontal) {
            (child.measuredWidth - width).coerceAtLeast(0)
        } else {
            (child.measuredHeight - height).coerceAtLeast(0)
        }
        return if (isHorizontal) scrollX == maxOffset else scrollY == maxOffset
    }

    private fun cancelAnimator() {
        bounceAnimator?.takeIf { it.isRunning }?.cancel()
    }

    override fun onScrollChanged(scrollX: Int, scrollY: Int, oldX: Int, oldY: Int) {
        super.onScrollChanged(scrollX, scrollY, oldX, oldY)
        onScrollListener?.onScrolling(scrollX, scrollY)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelAnimator()
    }

    private class BounceInterpolator : Interpolator {
        override fun getInterpolation(t: Float): Float {
            // 五次方缓出：平滑减速归零，无过冲
            val t1 = 1f - t
            return 1f - t1 * t1 * t1 * t1 * t1
        }
    }

    fun interface OnScrollListener {
        fun onScrolling(scrollX: Int, scrollY: Int)
    }

    fun interface OnOverScrollListener {
        fun onOverScrolling(fromStart: Boolean, overScrolledDistance: Int)
    }
}
