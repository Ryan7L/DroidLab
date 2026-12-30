package per.goweii.wanandroid.ui.motion

import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.R
import com.google.android.material.textfield.TextInputLayout
import per.goweii.wanandroid.core.theme.themeColor
import kotlin.math.abs

/** 给描边输入框添加焦点和错误反馈，不替换 Material 的密码切换逻辑。 */
class InputMotion(private val field: TextInputLayout, private val motion: UiMotion) {
    private val icon = field.findViewById<View>(R.id.text_input_start_icon)
    private val toggle = field.findViewById<View>(R.id.text_input_end_icon)
    private val primary = field.boxStrokeColor
    private val outline = field.themeColor(R.attr.colorOutlineVariant)
    private val muted = field.themeColor(R.attr.colorOnSurfaceVariant)
    private val error = field.themeColor(androidx.appcompat.R.attr.colorError)
    private var focus = 0f
    private var flash = 0f
    private var focusAnimator: ValueAnimator? = null
    private var feedback: ValueAnimator? = null
    private var toggleAnimator: ValueAnimator? = null

    fun focusChanged(focused: Boolean) {
        focusAnimator?.cancel()
        val end = if (focused) 1f else 0f
        if (!motion.enabled || !field.isLaidOut) {
            focus = end
            render()
            return
        }
        focusAnimator = ValueAnimator.ofFloat(focus, end).apply {
            duration = motion.short
            interpolator = motion.standard
            addUpdateListener {
                focus = it.animatedValue as Float
                render()
            }
            start()
        }
    }

    fun invalid() {
        feedback?.cancel()
        if (!motion.enabled) {
            field.translationX = 0f
            flash = 0f
            render()
            return
        }
        val distance = 4f * field.resources.displayMetrics.density
        feedback = ValueAnimator.ofFloat(field.translationX, -distance, distance * 0.65f, -distance * 0.3f, 0f).apply {
            duration = motion.exit
            interpolator = LinearInterpolator()
            addUpdateListener {
                field.translationX = it.animatedValue as Float
                flash = (1f - it.animatedFraction) * 1.2f
                render()
            }
            start()
        }
    }

    private fun render() {
        val base = ColorUtils.blendARGB(outline, primary, focus)
        val stroke = ColorUtils.blendARGB(base, error, flash.coerceAtMost(1f))
        field.setBoxStrokeColorStateList(ColorStateList(states, intArrayOf(outline, stroke, stroke)))
        val tint = ColorUtils.blendARGB(muted, primary, focus)
        field.setStartIconTintList(ColorStateList.valueOf(tint))
        icon?.scaleX = 1f + focus * 0.08f
        icon?.scaleY = 1f + focus * 0.08f
    }

    fun passwordVisibilityChanged(visible: Boolean) {
        val eye = toggle ?: return
        if (!motion.enabled) return
        toggleAnimator?.cancel()
        toggleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = motion.short
            addUpdateListener {
                val pulse = 1f - abs(2f * it.animatedFraction - 1f)
                eye.alpha = 1f - 0.45f * pulse
                eye.rotation = (if (visible) 10f else -10f) * pulse
            }
            start()
        }
    }

    fun dispose() {
        focusAnimator?.cancel()
        feedback?.cancel()
        toggleAnimator?.cancel()
    }

    private companion object {
        val states = arrayOf(
            intArrayOf(-android.R.attr.state_enabled),
            intArrayOf(android.R.attr.state_focused, android.R.attr.state_enabled),
            intArrayOf(),
        )
    }
}

/** 保留已有焦点逻辑，弹层使用 viewLifecycleOwner，避免重建后继续操纵旧输入框。 */
internal fun TextInputLayout.bindInputMotion(owner: LifecycleOwner): InputMotion {
    val input = checkNotNull(editText)
    val controller = InputMotion(this, UiMotion(context))
    val previous = input.onFocusChangeListener
    val listener = View.OnFocusChangeListener { view, focused ->
        previous?.onFocusChange(view, focused)
        controller.focusChanged(focused)
    }
    input.onFocusChangeListener = listener
    if (input.hasFocus()) controller.focusChanged(true)
    owner.lifecycle.addObserver(object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
            if (input.onFocusChangeListener === listener) input.onFocusChangeListener = previous
            controller.dispose()
        }
    })
    return controller
}
