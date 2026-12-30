package per.goweii.wanandroid.ui.motion

import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.animation.AnimationUtils
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import per.goweii.wanandroid.R

/** 全局动效参数。按页面或组件持有，遵循仓库 UI_MOTION_GUIDE.md。 */
class UiMotion(private val context: Context) {
    private val resources = context.resources
    val press = resources.getInteger(R.integer.motion_duration_press).toLong()
    val short = resources.getInteger(R.integer.motion_duration_short).toLong()
    val exit = resources.getInteger(R.integer.motion_duration_exit).toLong()
    val medium = resources.getInteger(R.integer.motion_duration_medium).toLong()
    val long = resources.getInteger(R.integer.motion_duration_long).toLong()
    val standard by lazy { AnimationUtils.loadInterpolator(context, R.interpolator.motion_standard) }
    val enter by lazy { AnimationUtils.loadInterpolator(context, R.interpolator.motion_enter) }
    val leave by lazy { AnimationUtils.loadInterpolator(context, R.interpolator.motion_leave) }

    val enabled: Boolean
        get() = if (Build.VERSION.SDK_INT >= 26) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }

    companion object {
        /** 归一化进度。快速改向时复用同一实例，保留速度；位移和透明度应限制在合法范围。 */
        fun progressSpring(initial: Float, render: (Float) -> Unit): SpringAnimation =
            SpringAnimation(FloatValueHolder(initial)).apply {
                spring = SpringForce(initial).apply {
                    dampingRatio = 0.82f
                    stiffness = 460f
                }
                minimumVisibleChange = 0.001f
                addUpdateListener { _, value, _ -> render(value) }
            }
    }
}
