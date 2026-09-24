package com.crayon.droidlab.common.ui.layout

import android.animation.Animator
import android.animation.TimeInterpolator
import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewAnimationUtils
import android.widget.Checkable
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.crayon.droidlab.R
import kotlin.math.hypot

/**
 * 双状态圆形揭示切换容器。
 *
 * 用两个 View 分别表示 checked / unchecked 两种状态，
 * 当状态发生变化时，通过 Android Framework 提供的
 * ViewAnimationUtils.createCircularReveal() 执行圆形揭示动画。
 *
 * =========================================================================
 * 适用场景
 * =========================================================================
 *
 * 这个控件不关心具体业务，只关心「两个状态之间的切换」。
 *
 * 例如：
 *
 * 1. 点赞
 *
 *    unchecked -> checked
 *    未点赞   -> 已点赞
 *
 * 2. 收藏
 *
 *    unchecked -> checked
 *    未收藏   -> 已收藏
 *
 * 3. 关注
 *
 *    unchecked -> checked
 *    未关注   -> 已关注
 *
 * 4. 日夜主题
 *
 *    unchecked -> checked
 *    日间     -> 夜间
 *
 * 5. 开关
 *
 *    unchecked -> checked
 *    disabled  -> enabled
 *
 * 6. 其他二态 UI
 *
 * =========================================================================
 * 核心设计
 * =========================================================================
 *
 * RevealLayout 本身不关心：
 *
 * - 什么是点赞
 * - 什么是收藏
 * - 什么是主题
 * - 是否需要请求网络
 * - 网络请求是否成功
 *
 * 它只负责：
 *
 *     状态
 *       ↓
 *     View
 *       ↓
 *     Circular Reveal
 *
 * 业务层负责决定：
 *
 *     checked == true 代表什么
 *     checked == false 代表什么
 *
 * =========================================================================
 * View 结构
 * =========================================================================
 *
 * 推荐始终保持两个 child：
 *
 *     RevealLayout
 *     ├── uncheckedView
 *     └── checkedView
 *
 * 两个 View 最好使用：
 *
 *     match_parent
 *     match_parent
 *
 * 这样两个 View 的坐标系完全一致，可以直接使用点击位置
 * 作为 Circular Reveal 的圆心。
 *
 * =========================================================================
 * 为什么不继续使用 Canvas + Path？
 * =========================================================================
 *
 * 旧版本通过：
 *
 *     Canvas
 *       ↓
 *     Path.addCircle()
 *       ↓
 *     canvas.clipPath()
 *       ↓
 *     ValueAnimator 修改半径
 *
 * 自己实现 Circular Reveal。
 *
 * Android API 21 已经提供：
 *
 *     ViewAnimationUtils.createCircularReveal()
 *
 * 当前项目 minSdk = 24，因此可以直接使用 Framework API，
 * 没有必要继续维护一套自定义 Reveal 绘制逻辑。
 *
 * =========================================================================
 */
open class RevealLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr), Checkable {
    
    /**
     * 当前 checked 状态。
     *
     * true：
     *     显示 checkedView
     *
     * false：
     *     显示 uncheckedView
     */
    private var checked = false
    
    /**
     * checked 状态对应的 View。
     */
    private var checkedView: View? = null
    
    /**
     * unchecked 状态对应的 View。
     */
    private var uncheckedView: View? = null
    
    /**
     * 当前正在执行的 Circular Reveal Animator。
     *
     * 正常情况下同时只允许存在一个 Reveal Animator。
     */
    private var revealAnimator: Animator? = null
    
    /**
     * 最近一次触摸位置的 X 坐标。
     *
     * 坐标系：
     *
     *     RevealLayout
     *
     * 而不是屏幕坐标。
     */
    private var revealCenterX = 0f
    
    /**
     * 最近一次触摸位置的 Y 坐标。
     *
     * 坐标系：
     *
     *     RevealLayout
     */
    private var revealCenterY = 0f
    
    /**
     * 是否已经设置过有效的 Reveal 起点。
     *
     * 如果用户还没有点击过控件，而外部直接调用：
     *
     *     setChecked(true)
     *
     * 那么默认从控件中心开始 Reveal。
     */
    private var hasRevealCenter = false
    
    /**
     * Reveal 动画持续时间。
     *
     * 默认 300ms。
     */
    var animationDuration: Long = DEFAULT_ANIMATION_DURATION
    
    /**
     * Reveal 动画插值器。
     *
     * 如果为 null，则使用 Animator 默认插值器。
     */
    var animationInterpolator: TimeInterpolator? = null
    
    /**
     * Reveal 动画结束后，是否隐藏旧状态 View。
     *
     * true：
     *
     *     最终只显示当前状态 View。
     *
     * false：
     *
     *     两个 View 都保持可见。
     *
     * 通常建议保持 true。
     */
    var hidePreviousViewOnEnd: Boolean = true
    
    /**
     * 是否允许在 Reveal 动画执行期间再次触发状态切换。
     *
     * false：
     *
     *     动画期间的点击会被忽略。
     *
     * true：
     *
     *     可以在动画期间切换状态。
     *
     * 默认 false。
     *
     * 对点赞、收藏等小型交互控件来说，
     * 一般不建议动画过程中不断切换。
     */
    var allowInteractionDuringAnimation: Boolean = false
    
    /**
     * 状态变化监听。
     *
     * 注意：
     *
     * 这里只表示「状态已经发生变化」，
     * 不代表服务器请求成功。
     */
    var onCheckedChangeListener: (((view: RevealLayout, checked: Boolean) -> Unit)?) = null
    
    /**
     * Reveal 动画开始监听。
     */
    var onRevealStartListener: (((view: RevealLayout, checked: Boolean) -> Unit)?) = null
    
    /**
     * Reveal 动画结束监听。
     */
    var onRevealEndListener: (((view: RevealLayout, checked: Boolean) -> Unit)?) = null
    
    /**
     * 手势检测器。
     *
     * 这里不直接在 onTouchEvent() 中判断 ACTION_UP，
     * 而是使用 GestureDetector 处理点击。
     */
    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            
            /**
             * 必须返回 true，
             * 后续手势事件才能继续交给 GestureDetector。
             */
            override fun onDown(event: MotionEvent): Boolean {
                return true
            }
            
            /**
             * 单击。
             */
            override fun onSingleTapUp(event: MotionEvent): Boolean {/*
                 * 首先记录点击位置。
                 *
                 * Reveal 动画会从用户点击的位置开始。
                 */
                setRevealCenter(
                    x = event.x,
                    y = event.y,
                )
                
                /*
                 * 如果当前正在执行动画，
                 * 并且不允许动画期间再次操作，
                 * 则直接忽略这次点击。
                 */
                if (isRevealRunning() && !allowInteractionDuringAnimation) {
                    return true
                }
                
                toggle()
                
                /*
                 * 调用 performClick()，
                 * 让系统的点击语义 / Accessibility 行为保持正确。
                 */
                performClick()
                
                return true
            }
        },
    )
    
    init {/*
         * RevealLayout 本身是一个可点击控件。
         */
        isClickable = true
        
        /*
         * 读取 XML 属性。
         */
        context.obtainStyledAttributes(
            attrs,
            R.styleable.RevealLayout,
            defStyleAttr,
            0,
        ).apply {
            
            animationDuration = getInt(
                R.styleable.RevealLayout_rl_animationDuration,
                DEFAULT_ANIMATION_DURATION.toInt(),
            ).toLong()
            
            hidePreviousViewOnEnd = getBoolean(
                R.styleable.RevealLayout_rl_hidePreviousViewOnEnd,
                true,
            )
            
            allowInteractionDuringAnimation = getBoolean(
                R.styleable.RevealLayout_rl_allowInteractionDuringAnimation,
                false,
            )
            
            recycle()
        }
    }
    
    // ========================================================================
    // View 设置
    // ========================================================================
    
    /**
     * 设置两个状态 View。
     *
     * 推荐优先使用这个方法。
     *
     * 例如点赞：
     *
     *     setStateViews(
     *         checkedView = likedView,
     *         uncheckedView = unlikedView,
     *     )
     *
     * 注意：
     *
     * 两个 View 最好都使用：
     *
     *     match_parent
     *
     * 这样 RevealLayout、checkedView、uncheckedView
     * 三者坐标系完全一致。
     */
    fun setStateViews(
        checkedView: View?,
        uncheckedView: View?,
    ) {/*
         * 停止当前动画。
         */
        cancelReveal()
        
        /*
         * 删除旧 child。
         */
        removeAllViews()
        
        /*
         * 保存新的状态 View。
         */
        this.checkedView = checkedView
        this.uncheckedView = uncheckedView
        
        /*
         * 添加 child。
         *
         * 注意添加顺序：
         *
         * unchecked
         * checked
         *
         * checked 最后添加，所以位于最上层。
         *
         * 后续 Reveal 时也会通过 bringToFront()
         * 再次确保目标 View 位于最上层。
         */
        uncheckedView?.let(::addView)
        checkedView?.let(::addView)
        
        /*
         * 当前没有动画，
         * 直接同步最终显示状态。
         */
        syncStateViews()
    }
    
    /**
     * 设置 checked 状态 View。
     *
     * 如果只是需要单独替换一个状态 View，可以使用这个方法。
     *
     * 如果两个 View 一起设置，推荐使用 setStateViews()。
     */
    fun setCheckedView(view: View?) {
        if (checkedView === view) {
            return
        }
        
        cancelReveal()
        
        checkedView?.let(::removeView)
        
        checkedView = view
        
        view?.let {
            addView(it)
        }
        
        syncStateViews()
    }
    
    /**
     * 设置 unchecked 状态 View。
     */
    fun setUncheckedView(view: View?) {
        if (uncheckedView === view) {
            return
        }
        
        cancelReveal()
        
        uncheckedView?.let(::removeView)
        
        uncheckedView = view
        
        view?.let {
            /*
             * unchecked View 添加到最后也没有问题，
             * 因为 syncStateViews() 会重新调整层级。
             */
            addView(it)
        }
        
        syncStateViews()
    }
    
    /**
     * 获取 checked 状态 View。
     */
    fun getCheckedView(): View? {
        return checkedView
    }
    
    /**
     * 获取 unchecked 状态 View。
     */
    fun getUncheckedView(): View? {
        return uncheckedView
    }
    
    // ========================================================================
    // Checkable
    // ========================================================================
    
    /**
     * 返回当前 checked 状态。
     */
    override fun isChecked(): Boolean {
        return checked
    }
    
    /**
     * 设置 checked 状态，并执行 Reveal 动画。
     *
     * 等价于：
     *
     *     setChecked(checked, true)
     */
    override fun setChecked(checked: Boolean) {
        setChecked(
            checked = checked,
            animate = true,
        )
    }
    
    /**
     * 设置 checked 状态。
     *
     * @param checked 目标状态
     * @param animate 是否执行 Reveal 动画
     */
    fun setChecked(
        checked: Boolean,
        animate: Boolean,
    ) {/*
         * 如果目标状态和当前状态一样，
         * 没有必要再次执行动画。
         */
        if (this.checked == checked) {
            return
        }
        
        /*
         * 如果当前正在执行动画：
         *
         * 例如：
         *
         *     unchecked
         *        ↓
         *     checked 动画中
         *        ↓
         *     外部又调用 setChecked(false)
         *
         * 此时先取消旧动画，
         * 然后以新的目标状态重新处理。
         */
        if (isRevealRunning()) {
            cancelReveal()
        }
        
        /*
         * 更新内部状态。
         */
        this.checked = checked
        
        /*
         * 通知业务层状态发生变化。
         *
         * 注意：
         *
         * 这里不是网络请求结果通知。
         */
        onCheckedChangeListener?.invoke(
            this,
            checked,
        )
        
        /*
         * 根据调用方要求决定是否动画。
         */
        if (animate) {
            revealToCurrentState()
        } else {
            syncStateViews()
        }
    }
    
    /**
     * 切换当前状态。
     *
     *     true  -> false
     *     false -> true
     */
    override fun toggle() {
        isChecked = !checked
    }
    
    // ========================================================================
    // Touch
    // ========================================================================
    
    /**
     * 接收触摸事件。
     */
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) {
            return false
        }
        
        /*
         * 优先交给 GestureDetector。
         *
         * 如果 GestureDetector 没有消费，
         * 再交给父类处理。
         */
        return gestureDetector.onTouchEvent(event) || super.onTouchEvent(event)
    }
    
    /**
     * 记录 Reveal 动画的起始位置。
     *
     * 参数坐标必须是 RevealLayout 本地坐标。
     */
    fun setRevealCenter(
        x: Float,
        y: Float,
    ) {
        revealCenterX = x.coerceIn(
            0f,
            width.toFloat(),
        )
        
        revealCenterY = y.coerceIn(
            0f,
            height.toFloat(),
        )
        
        hasRevealCenter = true
    }
    
    /**
     * 将 Reveal 起点设置为控件中心。
     */
    fun resetRevealCenter() {
        revealCenterX = width / 2f
        revealCenterY = height / 2f
        
        hasRevealCenter = true
    }
    
    // ========================================================================
    // Reveal 动画
    // ========================================================================
    
    /**
     * 将当前状态对应的 View 执行 Circular Reveal。
     */
    private fun revealToCurrentState() {
        val targetView = getCurrentStateView()
        
        /*
         * 当前状态没有对应 View。
         *
         * 例如：
         *
         * checked = true
         * 但是 checkedView == null
         *
         * 此时无法执行 Reveal，
         * 直接同步现有 View。
         */
        if (targetView == null) {
            syncStateViews()
            return
        }
        
        /*
         * 如果 View 还没有完成布局，
         * width / height 可能为 0。
         *
         * 延迟到下一帧再执行。
         */
        if (width <= 0 || height <= 0 || targetView.width <= 0 || targetView.height <= 0) {
            post {
                /*
                 * post 之后状态可能已经发生变化。
                 *
                 * 所以重新判断目标 View 是否还是当前状态。
                 */
                if (targetView === getCurrentStateView()) {
                    revealToCurrentState()
                }
            }
            
            return
        }
        
        /*
         * 如果没有有效的点击位置，
         * 默认从控件中心开始。
         */
        if (!hasRevealCenter) {
            resetRevealCenter()
        }
        
        /*
         * Circular Reveal 的圆心必须使用 targetView
         * 自身的坐标系。
         *
         * 因为我们要求两个状态 View 都是 RevealLayout 的
         * match_parent child，所以它们与 RevealLayout
         * 使用相同的坐标系。
         */
        val centerX = revealCenterX
        val centerY = revealCenterY
        
        /*
         * 计算覆盖整个目标 View 所需的最大半径。
         */
        val finalRadius = calculateRevealRadius(
            view = targetView,
            centerX = centerX,
            centerY = centerY,
        )
        
        /*
         * 找到旧状态 View。
         */
        val previousView = getPreviousStateView()
        
        /*
         * 目标 View 必须先显示出来。
         *
         * 因为 Circular Reveal 是：
         *
         *     0 -> finalRadius
         *
         * 如果 targetView 是 GONE，
         * 就没有东西可以执行 Reveal。
         */
        targetView.isVisible = true
        
        /*
         * 确保目标 View 在最上层。
         */
        targetView.bringToFront()
        
        /*
         * 创建 Android Framework Circular Reveal。
         *
         * 这里不再自己维护：
         *
         *     Path
         *     radius
         *     ValueAnimator
         *     clipPath
         *
         * 全部由 Framework 负责。
         */
        val animator = ViewAnimationUtils.createCircularReveal(
            targetView,
            centerX.toInt(),
            centerY.toInt(),
            0f,
            finalRadius,
        )
        
        /*
         * 保存当前 Animator。
         */
        revealAnimator = animator
        
        /*
         * 设置动画参数。
         */
        animator.duration = animationDuration
        
        animationInterpolator?.let {
            animator.interpolator = it
        }
        
        /*
         * 监听动画生命周期。
         */
        animator.addListener(
            object : Animator.AnimatorListener {
                
                override fun onAnimationStart(animation: Animator) {
                    onRevealStartListener?.invoke(
                        this@RevealLayout,
                        checked,
                    )
                }
                
                override fun onAnimationEnd(animation: Animator) {/*
                     * 非常重要：
                     *
                     * 如果旧 Animator 被取消后，
                     * 外部又创建了新的 Animator，
                     * 旧 Animator 仍然可能回调 onAnimationEnd。
                     *
                     * 因此这里只处理当前 Animator。
                     */
                    if (revealAnimator !== animation) {
                        return
                    }
                    
                    /*
                     * 当前动画已经结束。
                     */
                    revealAnimator = null
                    
                    /*
                     * 确保目标 View 保持可见。
                     */
                    targetView.isVisible = true
                    
                    /*
                     * 隐藏旧状态 View。
                     */
                    if (hidePreviousViewOnEnd) {
                        previousView?.isVisible = false
                    }
                    
                    /*
                     * 通知外部动画结束。
                     */
                    onRevealEndListener?.invoke(
                        this@RevealLayout,
                        checked,
                    )
                }
                
                override fun onAnimationCancel(animation: Animator) {/*
                     * Animator.cancel() 通常会继续触发 onAnimationEnd()。
                     *
                     * 所以这里不要在 cancel 中修改 revealAnimator，
                     * 统一交给 onAnimationEnd() 处理。
                     */
                }
                
                override fun onAnimationRepeat(animation: Animator) {
                    // Circular Reveal 不使用重复动画。
                }
            },
        )
        
        /*
         * 开始动画。
         */
        animator.start()
    }
    
    /**
     * 获取当前状态对应的 View。
     */
    private fun getCurrentStateView(): View? {
        return if (checked) {
            checkedView
        } else {
            uncheckedView
        }
    }
    
    /**
     * 获取当前状态对应的前一个 View。
     */
    private fun getPreviousStateView(): View? {
        return if (checked) {
            uncheckedView
        } else {
            checkedView
        }
    }
    
    /**
     * 计算 Circular Reveal 最终半径。
     *
     * 只要圆覆盖四个角中的最远角，
     * 就可以保证整个 View 都被覆盖。
     *
     *       ┌─────────────────┐
     *       │╲               ╱│
     *       │  ╲           ╱  │
     *       │    ╲   •   ╱    │
     *       │      ╲   ╱      │
     *       │        ╲        │
     *       └─────────────────┘
     *
     * 其中 • 是 Reveal 起点。
     */
    private fun calculateRevealRadius(
        view: View,
        centerX: Float,
        centerY: Float,
    ): Float {
        
        val right = view.width - centerX
        
        val bottom = view.height - centerY
        
        /*
         * 找到距离圆心最远的水平 / 垂直距离。
         */
        val maxHorizontalDistance = maxOf(
            centerX,
            right,
        )
        
        val maxVerticalDistance = maxOf(
            centerY,
            bottom,
        )
        
        /*
         * 勾股定理：
         *
         *     r² = x² + y²
         */
        return hypot(
            maxHorizontalDistance.toDouble(),
            maxVerticalDistance.toDouble(),
        ).toFloat()
    }
    
    // ========================================================================
    // 状态同步
    // ========================================================================
    
    /**
     * 不执行动画，直接让 View 与 checked 状态保持一致。
     *
     * 最终状态：
     *
     * checked == true
     *
     *     checkedView   = VISIBLE
     *     uncheckedView = GONE
     *
     * checked == false
     *
     *     checkedView   = GONE
     *     uncheckedView = VISIBLE
     */
    private fun syncStateViews() {
        
        checkedView?.isVisible = checked
        uncheckedView?.isVisible = !checked
        
        /*
         * 确保当前 View 在最上层。
         */
        getCurrentStateView()?.bringToFront()
    }
    
    /**
     * 取消当前 Reveal 动画。
     *
     * 取消后立即同步最终状态。
     *
     * 例如：
     *
     *     A
     *     ↓
     *     Reveal 进行到 40%
     *     ↓
     *     cancelReveal()
     *
     * 最终直接恢复为当前 checked 对应状态。
     */
    fun cancelReveal() {/*
         * 先保存 Animator。
         */
        val animator = revealAnimator
        
        /*
         * 清空引用。
         *
         * 这样旧 Animator 的回调不会再被认为是当前 Animator。
         */
        revealAnimator = null
        
        /*
         * 取消动画。
         */
        animator?.cancel()
        
        /*
         * 直接同步最终状态。
         */
        syncStateViews()
    }
    
    /**
     * 当前是否正在执行 Reveal 动画。
     */
    fun isRevealRunning(): Boolean {
        return revealAnimator?.isRunning == true
    }
    
    // ========================================================================
    // Layout
    // ========================================================================
    
    /**
     * View 尺寸发生变化。
     */
    override fun onSizeChanged(
        width: Int,
        height: Int,
        oldWidth: Int,
        oldHeight: Int,
    ) {
        super.onSizeChanged(
            width,
            height,
            oldWidth,
            oldHeight,
        )
        
        /*
         * 如果之前还没有记录 Reveal 起点，
         * 默认设置到中心。
         */
        if (!hasRevealCenter && width > 0 && height > 0) {
            resetRevealCenter()
        }
    }
    
    // ========================================================================
    // Lifecycle
    // ========================================================================
    
    /**
     * 从 Window 中移除时停止动画。
     *
     * 防止 Activity / Fragment 销毁后 Animator 仍然运行。
     */
    override fun onDetachedFromWindow() {
        cancelReveal()
        super.onDetachedFromWindow()
    }
    
    companion object {
        
        /**
         * 默认 Reveal 动画时长。
         */
        private const val DEFAULT_ANIMATION_DURATION = 300L
    }
}