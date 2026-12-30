package per.goweii.wanandroid.feature.login.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View
import androidx.core.animation.doOnRepeat
import per.goweii.wanandroid.databinding.ActivityAuthBinding
import per.goweii.wanandroid.ui.motion.UiMotion

/** 外层容器跟随键盘停靠，表情、浮动和点头只修改内部吉祥物。 */
internal class AuthMascotMotion(binding: ActivityAuthBinding, private val motion: UiMotion) {
    private val mascot = binding.lav
    private val dp = mascot.resources.displayMetrics.density
    private var movement: ObjectAnimator? = null
    private var shake: ObjectAnimator? = null
    private var pose: Pose? = null

    private enum class Pose { PAUSED, IDLE, ACCOUNT, PRIVATE, BUSY, SUCCESS }

    fun update(active: Boolean, account: Boolean, concealed: Boolean, busy: Boolean, success: Boolean) {
        val next = when {
            !active -> Pose.PAUSED
            success -> Pose.SUCCESS
            concealed -> Pose.PRIVATE
            busy -> Pose.BUSY
            account -> Pose.ACCOUNT
            else -> Pose.IDLE
        }
        if (next == pose) return
        val previous = pose
        pose = next
        movement?.cancel()
        mascot.animate().cancel()
        val closed = next == Pose.PRIVATE
        if (!active || !motion.enabled) {
            shake?.cancel()
            mascot.setEyesImmediately(concealed && !success)
            mascot.scaleX = 1f
            mascot.scaleY = 1f
            mascot.rotation = 0f
            mascot.translationY = 0f
            return
        }
        if (closed) {
            mascot.close()
        } else if (previous == Pose.PRIVATE || previous == Pose.PAUSED || next == Pose.SUCCESS) {
            mascot.open { if (pose == Pose.IDLE || pose == Pose.ACCOUNT) mascot.randomBlink() }
        } else if (next == Pose.IDLE || next == Pose.ACCOUNT) {
            mascot.randomBlink()
        }
        val scale = if (closed) 0.94f else 1f
        mascot.animate().scaleX(scale).scaleY(scale).setDuration(motion.short)
            .setInterpolator(motion.standard).start()
        val y = mascot.translationY
        movement = when (next) {
            Pose.IDLE -> ObjectAnimator.ofFloat(mascot, View.TRANSLATION_Y, y, -2f * dp).apply {
                duration = 1900L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                // 首次从当前点平滑移到最高处，再往返于静止点和最高点之间。
                if (y != 0f) doOnRepeat { setFloatValues(0f, -2f * dp) }
            }
            Pose.SUCCESS -> ObjectAnimator.ofFloat(mascot, View.TRANSLATION_Y, y, -5f * dp, 0f).apply {
                duration = motion.medium
            }
            else -> ObjectAnimator.ofFloat(
                mascot, View.TRANSLATION_Y, y, if (next == Pose.ACCOUNT) 2f * dp else 0f,
            ).apply { duration = motion.short }
        }.also { it.start() }
    }

    fun shakeHead() {
        if (!motion.enabled) return
        shake?.cancel()
        shake = ObjectAnimator.ofFloat(mascot, View.ROTATION, mascot.rotation, -5f, 4f, -2f, 0f).apply {
            duration = motion.medium
            start()
        }
    }

    fun dispose() {
        movement?.cancel()
        shake?.cancel()
        mascot.animate().cancel()
        mascot.setEyesImmediately(false)
    }
}
