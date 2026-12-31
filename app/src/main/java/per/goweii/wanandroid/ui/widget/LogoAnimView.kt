package per.goweii.wanandroid.ui.widget

import android.animation.Animator
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.animation.doOnCancel
import androidx.core.animation.doOnEnd
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import kotlin.math.min
import kotlin.random.Random

/**
 * @author CuiZhen
 * @date 2020/3/14
 */
class LogoAnimView : FrameLayout, Runnable {
    constructor(context: Context) : super(context)
    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(
        context,
        attrs,
        defStyleAttr
    )
    
    private val mascotTint: Int =
        context.themeColor(com.google.android.material.R.attr.colorOnPrimary)
    
    private val logo: ImageView = ImageView(context).apply {
        setImageResource(R.drawable.logo)
        setColorFilter(mascotTint)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    private val eyeLeft: ImageView = ImageView(context).apply {
        setImageResource(R.drawable.bg_white_circle)
        setColorFilter(mascotTint)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    private val eyeRight: ImageView = ImageView(context).apply {
        setImageResource(R.drawable.bg_white_circle)
        setColorFilter(mascotTint)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    
    init {
        addViewInLayout(
            logo,
            childCount,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
                gravity = Gravity.CENTER
            })
        addViewInLayout(eyeLeft, childCount, LayoutParams(0, 0).apply {
            gravity = Gravity.START
        })
        addViewInLayout(eyeRight, childCount, LayoutParams(0, 0).apply {
            gravity = Gravity.END
        })
    }
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val size = min(w, h)
        val eyeSize = (size * 0.1F).toInt()
        eyeLeft.layoutParams.apply {
            this as LayoutParams
            width = eyeSize
            height = eyeSize
            leftMargin = (size * 0.23F).toInt()
            topMargin = (size * 0.45F).toInt()
        }
        eyeRight.layoutParams.apply {
            this as LayoutParams
            width = eyeSize
            height = eyeSize
            rightMargin = (size * 0.23F).toInt()
            topMargin = (size * 0.45F).toInt()
        }
        // 必须在 super.onMeasure 前设置眼睛尺寸，否则首次测量时眼睛会按 init 中的 0×0 布局。
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        setMeasuredDimension(size, size)
    }
    
    override fun onDetachedFromWindow() {
        removeCallbacks(this)
        eyeAnim?.cancel()
        eyeAnim = null
        super.onDetachedFromWindow()
    }
    
    private var eyeAnim: Animator? = null
    
    fun close(onEnd: (() -> Unit)? = null) {
        removeCallbacks(this)
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(
                    eyeLeft,
                    "translationY",
                    eyeLeft.translationY,
                    eyeLeft.height.toFloat()
                ),
                ObjectAnimator.ofFloat(
                    eyeRight,
                    "translationY",
                    eyeRight.translationY,
                    eyeRight.height.toFloat()
                )
            )
            interpolator = DecelerateInterpolator()
            duration = 110
            onEnd(onEnd)
        }.also {
            eyeAnim?.cancel()
            eyeAnim = it
        }.start()
    }
    
    fun open(onEnd: (() -> Unit)? = null) {
        removeCallbacks(this)
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(eyeLeft, "translationY", eyeLeft.translationY, 0F),
                ObjectAnimator.ofFloat(eyeRight, "translationY", eyeRight.translationY, 0F)
            )
            interpolator = DecelerateInterpolator()
            duration = 190
            onEnd(onEnd)
        }.also {
            eyeAnim?.cancel()
            eyeAnim = it
        }.start()
    }
    
    fun blink(times: Int, onEnd: (() -> Unit)? = null) {
        removeCallbacks(this)
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(eyeLeft, "translationY", 0F, eyeLeft.height.toFloat(), 0F)
                    .apply {
                        repeatCount = times
                    },
                ObjectAnimator.ofFloat(eyeRight, "translationY", 0F, eyeRight.height.toFloat(), 0F)
                    .apply {
                        repeatCount = times
                    }
            )
            interpolator = AccelerateInterpolator()
            duration = 400
            onEnd(onEnd)
        }.also {
            eyeAnim?.cancel()
            eyeAnim = it
        }.start()
    }
    
    fun randomBlink() {
        removeCallbacks(this)
        postDelayed(this, Random.nextLong(1000L) + 2000L)
    }
    
    fun setEyesImmediately(closed: Boolean) {
        removeCallbacks(this)
        eyeAnim?.cancel()
        eyeLeft.translationY = if (closed) eyeLeft.height.toFloat() else 0f
        eyeRight.translationY = if (closed) eyeRight.height.toFloat() else 0f
    }
    
    override fun run() {
        blink(Random.nextInt(2)) {
            randomBlink()
        }
    }
    
    private fun Animator.onEnd(onEnd: (() -> Unit)? = null) {
        var cancelled = false
        doOnCancel { cancelled = true }
        doOnEnd { if (!cancelled) onEnd?.invoke() }
    }
}
