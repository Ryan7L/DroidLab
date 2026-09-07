package com.ryan.devdroid.common.widget

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import android.view.Gravity
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.Interpolator
import android.widget.FrameLayout
import android.widget.ImageView
import com.ryan.wanandroid.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/**
 * Logo 动画视图
 *
 * 一个带有"眼睛"动效的 Logo 展示控件，支持：
 * - 眼睛开合动画（[open] / [close]）
 * - 眨眼动画（[blink]）
 * - 随机自动眨眼（[randomBlink]），基于协程实现，生命周期安全
 *
 * 布局结构（正方形控件）：
 * ┌─────────────────────────┐
 * │         Logo            │
 * │   [leftEye] [rightEye]  │  ← 眼睛叠在 Logo 上，通过 translationY 实现开合
 * └─────────────────────────┘
 *
 * 生命周期说明：
 * - onAttachedToWindow：创建协程 scope
 * - onDetachedFromWindow：取消协程 scope 及所有动画，防止内存泄漏
 *
 * @author CuiZhen
 * @date 2020/3/14
 */
class LogoAnimView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    
    // -------------------------------------------------------------------------
    // 常量
    // -------------------------------------------------------------------------
    companion object {
        /** 开眼 / 闭眼动画时长（毫秒） */
        private const val ANIM_DURATION_OPEN_CLOSE = 200L
        
        /** 单次眨眼动画时长：一个完整的"闭→开"周期（毫秒） */
        private const val ANIM_DURATION_BLINK = 400L
        
        /** 随机眨眼的最短等待时间（毫秒） */
        private const val BLINK_DELAY_MIN = 2000L
        
        /**
         * 随机眨眼的随机附加范围（毫秒）
         * 实际延迟 = BLINK_DELAY_MIN + [0, BLINK_DELAY_RANDOM_RANGE)
         * 即 2000ms ~ 3000ms 之间随机
         */
        private const val BLINK_DELAY_RANDOM_RANGE = 1000L
    }
    
    // -------------------------------------------------------------------------
    // 子 View
    // -------------------------------------------------------------------------
    
    /** Logo 图标，铺满整个控件并着白色滤镜 */
    private val logo = ImageView(context).apply {
        setImageResource(R.drawable.ic_logo)
        setColorFilter(Color.WHITE)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    
    /** 左眼（白色圆形），translationY > 0 时向下移出视野，模拟"闭眼" */
    private val eyeLeft = ImageView(context).apply {
        setImageResource(R.drawable.bg_white_circle)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    
    /** 右眼，与左眼左右对称，动画始终保持同步 */
    private val eyeRight = ImageView(context).apply {
        setImageResource(R.drawable.bg_white_circle)
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    
    // -------------------------------------------------------------------------
    // 动画 & 协程状态
    // -------------------------------------------------------------------------
    
    /** 当前正在执行的眼睛动画，启动新动画前先 cancel 旧的，避免动画叠加 */
    private var eyeAnim: Animator? = null
    
    /**
     * 协程作用域，绑定 View 的 attach/detach 生命周期：
     * - Dispatchers.Main：所有协程默认在主线程执行，可直接操作 View
     * - SupervisorJob：子协程失败不会取消整个 scope，各动画任务互不影响
     */
    private var blinkScope: CoroutineScope? = null
    
    /**
     * 当前随机眨眼协程的 Job 句柄。
     * 通过持有 Job 可以单独取消眨眼循环，而不影响 blinkScope 中的其他协程。
     */
    private var blinkJob: Job? = null
    
    // -------------------------------------------------------------------------
    // 初始化：将子 View 添加到布局
    // -------------------------------------------------------------------------
    init {
        // Logo 居中铺满
        addViewInLayout(
            logo, childCount,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
                gravity = Gravity.CENTER
            }
        )
        // 左眼靠左对齐，具体 margin 在 onMeasure 中按比例计算
        addViewInLayout(
            eyeLeft, childCount,
            LayoutParams(0, 0).apply { gravity = Gravity.START }
        )
        // 右眼靠右对齐
        addViewInLayout(
            eyeRight, childCount,
            LayoutParams(0, 0).apply { gravity = Gravity.END }
        )
    }
    
    // -------------------------------------------------------------------------
    // 生命周期
    // -------------------------------------------------------------------------
    
    /**
     * View 挂载到窗口时创建协程 scope。
     * 对应 onDetachedFromWindow 中的销毁，确保 scope 与 View 可见性同步。
     */
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // 每次 attach 都创建新的 scope，防止复用已取消的 scope
        blinkScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    }
    
    /**
     * View 从窗口移除时释放所有资源：
     * 1. 取消协程 scope（会级联取消 scope 内所有子协程，包括 blinkJob）
     * 2. 取消正在播放的属性动画
     *
     * 不需要单独 cancel blinkJob，因为 scope.cancel() 已经处理。
     */
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        blinkScope?.cancel()
        blinkScope = null
        blinkJob = null
        eyeAnim?.cancel()
    }
    
    // -------------------------------------------------------------------------
    // 测量：保持控件为正方形，按比例定位眼睛
    // -------------------------------------------------------------------------
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        
        // 取宽高较小值，始终保持正方形
        val size = min(
            MeasureSpec.getSize(widthMeasureSpec),
            MeasureSpec.getSize(heightMeasureSpec)
        )
        setMeasuredDimension(size, size)
        
        // 眼睛直径 = 控件尺寸的 10%
        val eyeSize = (size * 0.10f).toInt()
        
        // 左眼：距左边缘 23%，距顶部 45%
        (eyeLeft.layoutParams as LayoutParams).apply {
            width = eyeSize
            height = eyeSize
            leftMargin = (size * 0.23f).toInt()
            topMargin = (size * 0.45f).toInt()
        }
        
        // 右眼：距右边缘 23%，距顶部 45%，与左眼镜像对称
        (eyeRight.layoutParams as LayoutParams).apply {
            width = eyeSize
            height = eyeSize
            rightMargin = (size * 0.23f).toInt()
            topMargin = (size * 0.45f).toInt()
        }
    }
    
    // -------------------------------------------------------------------------
    // 公开动画接口
    // -------------------------------------------------------------------------
    
    /**
     * 闭眼动画：双眼 translationY 从当前位置移动到自身高度处（移出下边界）。
     * 使用 DecelerateInterpolator 模拟眼睑受重力影响逐渐加重的下落感。
     *
     * @param onEnd 动画正常结束后的回调（被 cancel 时不触发）
     */
    fun close(onEnd: (() -> Unit)? = null) {
        buildEyeAnimSet(
            leftTarget = eyeLeft.height.toFloat(),
            rightTarget = eyeRight.height.toFloat(),
            interpolator = DecelerateInterpolator(),
            duration = ANIM_DURATION_OPEN_CLOSE,
            onEnd = onEnd
        ).startAsCurrent()
    }
    
    /**
     * 开眼动画：双眼 translationY 归零，回到原始位置。
     * 使用 AccelerateInterpolator 模拟眼睑弹起时的加速感。
     *
     * @param onEnd 动画正常结束后的回调（被 cancel 时不触发）
     */
    fun open(onEnd: (() -> Unit)? = null) {
        buildEyeAnimSet(
            leftTarget = 0f,
            rightTarget = 0f,
            interpolator = AccelerateInterpolator(),
            duration = ANIM_DURATION_OPEN_CLOSE,
            onEnd = onEnd
        ).startAsCurrent()
    }
    
    /**
     * 眨眼动画：执行若干次"闭→开"周期。
     *
     * ObjectAnimator.repeatCount 的语义是"额外重复次数"：
     * - repeatCount = 0 → 播放 1 次（眨眼 1 次）
     * - repeatCount = 1 → 播放 2 次（眨眼 2 次）
     * 因此传入 times = 0 时只会眨一次眼。
     *
     * @param times 额外重复次数，总眨眼次数 = times + 1
     * @param onEnd 动画正常结束后的回调
     */
    fun blink(times: Int = 0, onEnd: (() -> Unit)? = null) {
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(
                    eyeLeft, "translationY",
                    0f, eyeLeft.height.toFloat(), 0f  // 闭→开 为一个完整周期
                ).apply { repeatCount = times },
                ObjectAnimator.ofFloat(
                    eyeRight, "translationY",
                    0f, eyeRight.height.toFloat(), 0f
                ).apply { repeatCount = times }
            )
            interpolator = AccelerateInterpolator()
            duration = ANIM_DURATION_BLINK
            addEndListener(onEnd)
        }.startAsCurrent()
    }
    
    /**
     * 启动随机自动眨眼循环（协程实现）。
     *
     * 流程：
     * ┌─────────────────────────────────────────┐
     * │  delay(随机 2000~3000ms)                 │
     * │  → blink(随机 0~1 次额外重复)            │ ← 无限循环
     * │  → 回到 delay ...                        │
     * └─────────────────────────────────────────┘
     *
     * 与原 Runnable 方案的区别：
     * - 不依赖 View.postDelayed，无需手动 removeCallbacks
     * - 协程在 onDetachedFromWindow 时随 scope 自动取消，天然防内存泄漏
     * - delay 是非阻塞挂起，不占用主线程
     *
     * 重复调用此方法会取消上一个眨眼循环再启动新的，避免多个循环并发。
     */
    fun randomBlink() {
        // 取消上一个循环（如果有），防止多个 blinkJob 并发导致动画错乱
        blinkJob?.cancel()
        
        // blinkScope 为 null 说明 View 尚未 attach，此时忽略调用
        blinkScope?.let { scope ->
            blinkJob = scope.launch {
                // isActive 由协程框架维护：scope cancel 后自动变为 false，循环安全退出
                while (isActive) {
                    // 非阻塞挂起，等待随机延迟后继续，不会卡住主线程
                    delay((Random.nextLong(BLINK_DELAY_RANDOM_RANGE) + BLINK_DELAY_MIN).milliseconds)
                    
                    // delay 结束后再次检查 isActive，避免 scope 在 delay 期间被取消
                    // 后仍然执行动画（协程取消是协作式的）
                    if (isActive) {
                        // Random.nextInt(2) 结果为 0 或 1，对应眨眼 1 或 2 次
                        blink(Random.nextInt(2))
                    }
                }
            }
        }
    }
    
    /**
     * 停止随机眨眼循环。
     * 仅取消眨眼 Job，不影响 scope 内其他协程，也不取消当前正在播放的眨眼动画。
     */
    fun stopRandomBlink() {
        blinkJob?.cancel()
        blinkJob = null
    }
    
    // -------------------------------------------------------------------------
    // 私有辅助方法
    // -------------------------------------------------------------------------
    
    /**
     * 构建同时控制双眼 translationY 的 AnimatorSet。
     * 将重复的动画构建逻辑集中在此处，供 [open] / [close] 复用。
     */
    private fun buildEyeAnimSet(
        leftTarget: Float,
        rightTarget: Float,
        interpolator: Interpolator,
        duration: Long,
        onEnd: (() -> Unit)?
    ) = AnimatorSet().apply {
        playTogether(
            ObjectAnimator.ofFloat(eyeLeft, "translationY", eyeLeft.translationY, leftTarget),
            ObjectAnimator.ofFloat(eyeRight, "translationY", eyeRight.translationY, rightTarget)
        )
        this.interpolator = interpolator
        this.duration = duration
        addEndListener(onEnd)
    }
    
    /**
     * 为 Animator 添加"仅正常结束时触发"的监听器。
     * 使用 AnimatorListenerAdapter 只重写需要的方法，避免空实现噪音。
     * cancel 时不会触发 onEnd，防止状态机出现意外跳转。
     */
    private fun Animator.addEndListener(onEnd: (() -> Unit)?) {
        if (onEnd == null) return
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                onEnd()
            }
        })
    }
    
    /**
     * 将当前 AnimatorSet 设为活跃动画并启动。
     * 启动前取消旧动画，保证同一时刻只有一个眼睛动画在运行。
     */
    private fun AnimatorSet.startAsCurrent() {
        eyeAnim?.cancel()
        eyeAnim = this
        start()
    }
}