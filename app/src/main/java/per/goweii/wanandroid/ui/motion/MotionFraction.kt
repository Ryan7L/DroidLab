package per.goweii.wanandroid.ui.motion

import android.animation.TimeInterpolator
import android.animation.ValueAnimator

/** 一个可反向的归一化进度。手势直接定位，自动过渡从上一帧接续。 */
internal class MotionFraction(
    private val motion: UiMotion,
    initial: Float,
    private val render: (Float) -> Unit,
) {
    var value = initial
        private set
    private var target = initial
    private var animator: ValueAnimator? = null
    
    fun snap(end: Float) {
        animator?.cancel()
        animator = null
        target = end
        value = end
        render(value)
    }
    
    fun moveTo(
        end: Float,
        duration: Long = motion.short,
        curve: TimeInterpolator = motion.standard,
        animate: Boolean = true,
    ) {
        if (!animate || !motion.enabled) return snap(end)
        if (target == end && animator?.isRunning == true) return
        if (value == end) return snap(end)
        animator?.cancel()
        target = end
        animator = ValueAnimator.ofFloat(value, end).apply {
            this.duration = duration
            interpolator = curve
            addUpdateListener {
                value = it.animatedValue as Float
                render(value)
            }
            start()
        }
    }
    
    fun finish() = snap(target)
}
