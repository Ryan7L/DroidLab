package per.goweii.wanandroid.core.util

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.TimeInterpolator
import android.animation.TypeEvaluator
import android.animation.ValueAnimator
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.Animation
import android.view.animation.DecelerateInterpolator
import android.view.animation.Interpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.RotateAnimation
import android.view.animation.ScaleAnimation
import android.widget.TextView
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Random

/**
 * 动画帮助类（原 `AnimatorUtils.java` 的 Kotlin 化，保留 Java 静态调用兼容）。
 */
object AnimatorUtils {

    /** 改变一个 View 的宽度和高度（ScaleAnimation 方式）。 */
    @JvmStatic
    fun changeLargeViewSize(target: View, toWidth: Int, toHeight: Int, duration: Long, interpolator: Interpolator?) {
        val params = target.layoutParams
        val toX = toWidth.toFloat() / params.width.toFloat()
        val toY = toHeight.toFloat() / params.height.toFloat()

        val scaleAnimation = ScaleAnimation(1f, toX, 1f, toY, 0f, 0f)
        scaleAnimation.duration = duration
        scaleAnimation.fillAfter = true
        scaleAnimation.interpolator = interpolator ?: DecelerateInterpolator()
        scaleAnimation.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(animation: Animation) {}

            override fun onAnimationEnd(animation: Animation) {
                val reset = ScaleAnimation(1f, 1f, 1f, 1f, 0f, 0f)
                reset.duration = 0
                reset.fillAfter = true
                target.startAnimation(reset)
                params.width = toWidth
                params.height = toHeight
                target.requestLayout()
            }

            override fun onAnimationRepeat(animation: Animation) {}
        })
        target.startAnimation(scaleAnimation)
    }

    /** 改变一个 View 的宽度和高度（ValueAnimator 方式）。 */
    @JvmStatic
    fun changeViewSize(target: View, toWidth: Int, toHeight: Int, duration: Long, interpolator: TimeInterpolator?) {
        val params = target.layoutParams
        val fromWidth = params.width
        val fromHeight = params.height
        val valueAnimator = ValueAnimator.ofFloat(0f, 1f)
        valueAnimator.duration = duration
        valueAnimator.interpolator = interpolator ?: DecelerateInterpolator()
        valueAnimator.addUpdateListener { animator ->
            val f = animator.animatedValue as Float
            params.width = (fromWidth + (toWidth - fromWidth) * f).toInt()
            params.height = (fromHeight + (toHeight - fromHeight) * f).toInt()
            target.requestLayout()
        }
        valueAnimator.start()
    }

    /** 改变一个 View 的宽度。 */
    @JvmStatic
    fun changeViewWidth(view: View, width: Int, duration: Long, interpolator: TimeInterpolator?) {
        val valueAnimator = ValueAnimator.ofInt(view.layoutParams.width, width)
        valueAnimator.duration = duration
        valueAnimator.interpolator = interpolator ?: DecelerateInterpolator()
        valueAnimator.addUpdateListener { animator ->
            view.layoutParams.width = animator.animatedValue as Int
            view.requestLayout()
        }
        valueAnimator.start()
    }

    /** 改变一个 View 的高度。 */
    @JvmStatic
    fun changeViewHeight(view: View, height: Int, duration: Long, interpolator: TimeInterpolator?) {
        val lastH = view.height
        val valueAnimator = ValueAnimator.ofInt(lastH, height)
        valueAnimator.duration = duration
        valueAnimator.interpolator = interpolator ?: DecelerateInterpolator()
        valueAnimator.addUpdateListener { animator ->
            view.layoutParams.height = animator.animatedValue as Int
            view.requestLayout()
        }
        valueAnimator.start()
    }

    /** 改变一个 View 的背景色。 */
    @JvmStatic
    fun changeViewBgColor(view: View, colorFrom: Int, colorTo: Int, duration: Long, interpolator: TimeInterpolator?) {
        val valueAnimator = ValueAnimator.ofFloat(0f, 1f)
        valueAnimator.duration = duration
        valueAnimator.interpolator = interpolator ?: DecelerateInterpolator()
        valueAnimator.addUpdateListener { animator ->
            val f = animator.animatedValue as Float
            view.setBackgroundColor(colorFrom.changingColor(colorTo, f))
        }
        valueAnimator.start()
    }

    /** 旋转动画。 */
    @JvmStatic
    fun rotateCenter(target: View, fromDegrees: Float, toDegrees: Float, duration: Long) {
        val centerX = target.width / 2.0f
        val centerY = target.height / 2.0f
        val rotateAnimation = RotateAnimation(fromDegrees, toDegrees, centerX, centerY)
        rotateAnimation.duration = duration
        rotateAnimation.fillAfter = true
        rotateAnimation.interpolator = DecelerateInterpolator()
        target.startAnimation(rotateAnimation)
    }

    @JvmStatic
    fun translationX(view: View, start: Int, end: Int, duration: Long) {
        ObjectAnimator.ofFloat(view, "translationX", start.toFloat(), end.toFloat()).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator()
            start()
        }
    }

    @JvmStatic
    fun translationY(view: View, start: Int, end: Int, duration: Long) {
        ObjectAnimator.ofFloat(view, "translationY", start.toFloat(), end.toFloat()).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator()
            start()
        }
    }

    @JvmStatic
    fun doBigDecimalAnim(target: TextView?, from: BigDecimal, to: BigDecimal, scaleCount: Int, duration: Long) {
        val animator = ValueAnimator.ofObject(object : TypeEvaluator<BigDecimal> {
            override fun evaluate(fraction: Float, startValue: BigDecimal, endValue: BigDecimal): BigDecimal =
                startValue.add(endValue.subtract(startValue).multiply(BigDecimal(fraction.toDouble())))
        }, from, to)
        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as BigDecimal
            target?.text = value.setScale(scaleCount, RoundingMode.DOWN).toString()
        }
        animator.duration = duration
        animator.interpolator = DecelerateInterpolator()
        animator.start()
    }

    @JvmStatic
    fun doBigDecimalAnim(target: TextView, to: BigDecimal, scaleCount: Int, duration: Long) {
        val from = try {
            BigDecimal(target.text.toString())
        } catch (e: NumberFormatException) {
            BigDecimal(0)
        }
        doBigDecimalAnim(target, from, to, scaleCount, duration)
    }

    @JvmStatic
    fun doBigDecimalAnim(target: TextView, to: String, scaleCount: Int, duration: Long) {
        val tob = try {
            BigDecimal(target.text.toString())
        } catch (e: NumberFormatException) {
            BigDecimal(0)
        }
        doBigDecimalAnim(target, tob, scaleCount, duration)
    }

    @JvmStatic
    fun doFloatAnim(target: TextView?, from: Float, to: Float, scaleCount: Int, duration: Long) {
        val animator = ValueAnimator.ofFloat(from, to)
        val format = "%.${scaleCount}f"
        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as Float
            target?.text = String.format(format, value)
        }
        animator.duration = duration
        animator.interpolator = DecelerateInterpolator()
        animator.start()
    }

    @JvmStatic
    fun doFloatAnim(target: TextView, to: Float, scaleCount: Int, duration: Long) {
        val from = try {
            target.text.toString().toFloat()
        } catch (e: NumberFormatException) {
            0f
        }
        doFloatAnim(target, from, to, scaleCount, duration)
    }

    @JvmStatic
    fun doFloatAnim(target: TextView, to: String, scaleCount: Int, duration: Long) {
        val tof = try {
            to.toFloat()
        } catch (e: NumberFormatException) {
            0f
        }
        doFloatAnim(target, tof, scaleCount, duration)
    }

    @JvmStatic
    fun doIntAnim(target: TextView?, from: Int, to: Int, duration: Long) {
        val animator = ValueAnimator.ofInt(from, to)
        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as Int
            target?.text = String.format("%d", value)
        }
        animator.duration = duration
        animator.interpolator = DecelerateInterpolator()
        animator.start()
    }

    @JvmStatic
    fun doIntAnim(target: TextView, to: Int, duration: Long) {
        val from = try {
            target.text.toString().toInt()
        } catch (e: NumberFormatException) {
            0
        }
        doIntAnim(target, from, to, duration)
    }

    @JvmStatic
    fun doIntAnim(target: TextView, to: String, duration: Long) {
        val toi = try {
            target.text.toString().toInt()
        } catch (e: NumberFormatException) {
            0
        }
        doIntAnim(target, toi, duration)
    }

    @JvmStatic
    fun doStringAnim(target: TextView?, from: String?, to: String?, duration: Long) {
        if (from == null || to == null) return
        if (TextUtils.equals(from, to)) return
        val animator = ValueAnimator.ofObject(object : TypeEvaluator<String> {
            private var startLength = 0
            private var endLength = 0
            private val baseBuilder = StringBuilder()
            private val random = Random()

            override fun evaluate(fraction: Float, startValue: String, endValue: String): String {
                if (fraction == 0f) {
                    startLength = startValue.length
                    endLength = endValue.length
                    val chars = (startValue + endValue).toCharArray()
                    for (c in chars) {
                        if (baseBuilder.indexOf(c.toString()) >= 0) continue
                        when {
                            c in '0'..'9' -> baseBuilder.append("0123456789")
                            c in 'a'..'z' -> baseBuilder.append("abcdefghijklmnopqrstuvwxyz")
                            c in 'A'..'Z' -> baseBuilder.append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
                            else -> baseBuilder.append(c)
                        }
                    }
                }
                if (baseBuilder.isEmpty()) return endValue
                if (fraction == 1f) return endValue
                val length = (startLength + (endLength - startLength) * fraction).toInt()
                val stringBuilder = StringBuilder()
                for (i in 0 until length) {
                    val number = random.nextInt(baseBuilder.length)
                    stringBuilder.append(baseBuilder[number])
                }
                return stringBuilder.toString()
            }
        }, from, to)
        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as String
            target?.text = value
        }
        animator.duration = duration
        animator.interpolator = DecelerateInterpolator()
        animator.start()
    }

    @JvmStatic
    fun flipHorizontal(target: View, oldView: View, newView: View, time: Long, downUp: Boolean) {
        val tag = target.tag
        if (tag is String && TextUtils.equals("flipHorizontal", tag)) return
        val from1: Float
        val to1: Float
        val from2: Float
        val to2: Float
        if (downUp) {
            from1 = target.rotationX; to1 = 90f; from2 = -90f; to2 = 0f
        } else {
            from1 = target.rotationX; to1 = -90f; from2 = 90f; to2 = 0f
        }
        val animator1 = ObjectAnimator.ofFloat(target, "rotationX", from1, to1).setDuration(time)
        animator1.interpolator = AccelerateInterpolator(2.0f)
        val animator2 = ObjectAnimator.ofFloat(target, "rotationX", from2, to2).setDuration(time)
        animator2.interpolator = OvershootInterpolator(2.0f)
        animator1.addListener(object : Animator.AnimatorListener {
            override fun onAnimationStart(animation: Animator) {}

            override fun onAnimationEnd(animation: Animator) {
                oldView.visibility = View.GONE
                newView.visibility = View.VISIBLE
                animator2.start()
            }

            override fun onAnimationCancel(animation: Animator) {}

            override fun onAnimationRepeat(animation: Animator) {}
        })
        target.tag = "flipHorizontal"
        animator1.start()
    }

    @JvmStatic
    fun flipVertical(target: View, oldView: View, newView: View, time: Long, cameraDistance: Float, leftRight: Boolean) {
        val tag = target.tag
        if (tag is String && TextUtils.equals("flipVertical", tag)) return
        val from1: Float
        val to1: Float
        val from2: Float
        val to2: Float
        if (leftRight) {
            from1 = target.rotationY; to1 = 90f; from2 = -90f; to2 = 0f
        } else {
            from1 = target.rotationY; to1 = -90f; from2 = 90f; to2 = 0f
        }
        val scale = target.context.resources.displayMetrics.density * cameraDistance
        target.cameraDistance = scale
        val animator1 = ObjectAnimator.ofFloat(target, "rotationY", from1, to1).setDuration(time)
        animator1.interpolator = AccelerateInterpolator(2.0f)
        val animator2 = ObjectAnimator.ofFloat(target, "rotationY", from2, to2).setDuration(time)
        animator2.interpolator = OvershootInterpolator(2.0f)
        animator1.addListener(object : Animator.AnimatorListener {
            override fun onAnimationStart(animation: Animator) {}

            override fun onAnimationEnd(animation: Animator) {
                target.tag = null
                oldView.visibility = View.INVISIBLE
                newView.visibility = View.VISIBLE
                animator2.start()
            }

            override fun onAnimationCancel(animation: Animator) {}

            override fun onAnimationRepeat(animation: Animator) {}
        })
        target.tag = "flipVertical"
        animator1.start()
    }
}
