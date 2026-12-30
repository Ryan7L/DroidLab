package per.goweii.wanandroid.ui.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withSave
import com.google.android.material.button.MaterialButton
import per.goweii.wanandroid.ui.motion.UiMotion
import kotlin.math.min

/** 在原按钮的布局范围内完成收拢、等待、成功和复原，不挤动相邻内容。 */
class MotionActionButton(context: Context, attrs: AttributeSet) : MaterialButton(context, attrs) {
    enum class State { IDLE, LOADING, SUCCESS }

    private val motion = UiMotion(context)
    private val labelColors = textColors
    private val mask = Path()
    private val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = labelColors.defaultColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2.5f * resources.displayMetrics.density
    }
    private var morph: ValueAnimator? = null
    private var rotationAnimator: ValueAnimator? = null
    private var angle = 0f
    private var collapse = 0f
    private var check = 0f
    private val idleDescription = contentDescription
    var actionState = State.IDLE
        private set

    var labelOpacity = 1f
        set(value) {
            if (field == value) return
            field = value
            updateLabel()
        }

    fun show(state: State, description: CharSequence? = null) {
        if (actionState == state) return
        actionState = state
        isEnabled = state == State.IDLE
        contentDescription = if (isEnabled) idleDescription else description
        morph?.cancel()
        updateSpinner()
        val from = collapse
        val fromCheck = check
        val target = if (isEnabled) 0f else 1f
        val success = state == State.SUCCESS
        fun render(t: Float) {
            val fraction = motion.standard.getInterpolation(if (success) (t * 2).coerceAtMost(1f) else t)
            collapse = from + (target - from) * fraction
            check = if (success) ((t - 0.35f) / 0.65f).coerceIn(0f, 1f) else fromCheck * (1f - fraction)
            updateLabel()
            invalidate()
        }
        if (!isLaidOut || !motion.enabled) {
            render(1f)
            return
        }
        morph = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (success) motion.medium else motion.exit
            interpolator = LinearInterpolator()
            addUpdateListener { render(it.animatedFraction) }
            start()
        }
    }

    override fun setPressed(pressed: Boolean) {
        if (pressed == isPressed) return
        super.setPressed(pressed)
        val scale = if (pressed && motion.enabled) 0.97f else 1f
        animate().scaleX(scale).scaleY(scale).setInterpolator(motion.standard)
            .setDuration(if (pressed) motion.press else motion.short).start()
    }

    private fun updateLabel() {
        val opacity = labelOpacity * (1f - collapse * 2f).coerceAtLeast(0f)
        if (opacity == 1f) {
            setTextColor(labelColors)
        } else {
            setTextColor(ColorUtils.setAlphaComponent(labelColors.defaultColor, (255 * opacity).toInt()))
        }
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        updateSpinner(isVisible)
    }

    private fun updateSpinner(visible: Boolean = isShown && windowVisibility == View.VISIBLE) {
        rotationAnimator?.cancel()
        if (!visible || actionState != State.LOADING || !motion.enabled) return
        rotationAnimator = ValueAnimator.ofFloat(angle, angle + 360f).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                angle = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun draw(canvas: Canvas) {
        if (collapse <= 0f) {
            super.draw(canvas)
            return
        }
        val cx = width / 2f
        val cy = height / 2f
        val r = min(cx, cy)
        val inset = (cx - r) * collapse
        canvas.withSave {
            mask.rewind()
            mask.addRoundRect(inset, 0f, width - inset, height.toFloat(), r, r, Path.Direction.CW)
            clipPath(mask)
            super.draw(this)
        }
        val radius = r * 0.43f
        val opacity = (collapse * 2f - 1f).coerceAtLeast(0f)
        if (check < 1f) {
            mark.alpha = (255 * opacity * (1f - check)).toInt()
            canvas.drawArc(cx - radius, cy - radius, cx + radius, cy + radius, angle, 255f, false, mark)
        }
        if (check > 0f) {
            mark.alpha = (255 * opacity * check).toInt()
            val size = radius * (0.8f + 0.2f * check)
            val midX = cx - size * 0.3f
            val midY = cy + size * 0.58f
            canvas.drawLine(cx - size, cy - size * 0.1f, midX, midY, mark)
            canvas.drawLine(midX, midY, cx + size, cy - size * 0.7f, mark)
        }
    }

    override fun onDetachedFromWindow() {
        rotationAnimator?.cancel()
        morph?.end()
        animate().cancel()
        scaleX = 1f
        scaleY = 1f
        super.onDetachedFromWindow()
    }
}
