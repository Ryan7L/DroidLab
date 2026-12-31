package per.goweii.wanandroid.ui.widget.refresh

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import androidx.core.graphics.withTranslation

/**
 * 诗词下拉刷新头十二格渐变转轮（每秒旋转一圈）。
 *
 * 直接继承 [Drawable]（不继承 `ShapeDrawable`），避免 `ShapeDrawable` 默认
 * `intrinsicWidth == 0` 导致 `ImageView.onDraw()` 提前 return 不绘制的问题。
 */
class ShiciProgressDrawable : Drawable(), Animatable {
    
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private var baseAlpha = 255
    private var step = 0
    
    private val animator = ValueAnimator.ofInt(0, PETAL_COUNT).apply {
        duration = DURATION_MS
        interpolator = LinearInterpolator()
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener { anim ->
            val nextStep = (anim.animatedValue as Int) % PETAL_COUNT
            if (nextStep != step) {
                step = nextStep
                invalidateSelf()
            }
        }
    }
    
    fun setColor(color: Int) {
        paint.color = color
        baseAlpha = paint.alpha
        invalidateSelf()
    }
    
    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width()
        val h = b.height()
        if (w <= 0 || h <= 0) return
        
        val radius = minOf(w, h) / 2f
        val barHalfThickness = (radius / 11f).coerceAtLeast(1f)
        val innerRadius = radius * 5f / 11f
        
        canvas.withTranslation(b.left + w / 2f, b.top + h / 2f) {
            rotate(30f * step)
            repeat(PETAL_COUNT) { index ->
                paint.alpha = baseAlpha * (index + 5) / 16
                drawRoundRect(
                    innerRadius,
                    -barHalfThickness,
                    radius,
                    barHalfThickness,
                    barHalfThickness,
                    barHalfThickness,
                    paint,
                )
                rotate(30f)
            }
            paint.alpha = baseAlpha
        }
    }
    
    override fun setAlpha(alpha: Int) {
        baseAlpha = alpha.coerceIn(0, 255)
        paint.alpha = baseAlpha
        invalidateSelf()
    }
    
    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }
    
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    
    override fun isRunning(): Boolean = animator.isRunning
    
    override fun start() {
        if (!animator.isRunning) {
            animator.start()
        }
    }
    
    override fun stop() {
        if (animator.isRunning) {
            animator.cancel()
        }
    }
    
    private companion object {
        const val PETAL_COUNT = 12
        const val DURATION_MS = 1000L
    }
}
