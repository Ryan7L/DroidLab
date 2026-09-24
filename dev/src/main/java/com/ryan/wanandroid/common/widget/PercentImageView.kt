package com.ryan.wanandroid.common.widget

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.withStyledAttributes
import androidx.core.view.doOnLayout
import androidx.core.view.updateLayoutParams
import com.ryan.wanandroid.R

/**
 * PercentImageView —— 按比例自动计算宽高的 ImageView
 *
 * 核心逻辑：
 *   以宽为基准：height = width  × percent
 *   以高为基准：width  = height × percent
 *
 * XML 示例（实现 16:9）：
 *   <PercentImageView
 *       app:piv_basics="width"
 *       app:piv_percent="0.5625"
 *       android:layout_width="match_parent"
 *       android:layout_height="wrap_content" />
 */
class PercentImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatImageView(context, attrs, defStyleAttr) {
    
    /**
     * 基准方向枚举
     *
     */
    enum class Basics {
        /** 以宽度为基准，自动计算高度 */
        WIDTH,
        
        /** 以高度为基准，自动计算宽度 */
        HEIGHT
    }
    
    
    /** basics 的实际存储变量 */
    private var _basics: Basics = Basics.WIDTH
    
    /** percent 的实际存储变量，初始值 1.0 表示宽高相等 */
    private var _percent: Float = 1.0f
    private var _widthMeasureSize: Int = 0
    private var _heightMeasureSize: Int = 0
    /**
     * 基准方向
     * setter 中：值未变化时直接 return，避免无意义的重绘
     */
    var basics: Basics
        get() = _basics
        set(value) {
            if (_basics == value) return  // 防抖：值未变化则跳过
            _basics = value
            scheduleReset()               // 触发重新布局
        }
    
    /**
     * 宽高比系数，必须大于 0
     * setter 中：非法值抛出异常，值未变化时直接 return
     */
    var percent: Float
        get() = _percent
        set(value) {
            require(value > 0) { "percent must be positive, got $value" }
            if (_percent == value) return  // 防抖：值未变化则跳过
            _percent = value
            scheduleReset()
        }
    
    // -------------------------------------------------------------------------
    // 初始化：从 XML 属性读取配置
    // -------------------------------------------------------------------------
    init {
        context.withStyledAttributes(attrs, R.styleable.PercentImageView){
            _basics = when (getInt(R.styleable.PercentImageView_piv_basics, 0)) {
                0    -> Basics.WIDTH
                else -> Basics.HEIGHT
            }
            _percent = getFloat(R.styleable.PercentImageView_piv_percent, 1.0f)
        }
    }
    
    // -------------------------------------------------------------------------
    // 公开 API
    // -------------------------------------------------------------------------
    
    /**
     * 同时修改基准方向和比例系数
     *
     * 为什么需要这个方法：
     *   如果分别调用 basics = x 和 percent = y，每次 setter 都会触发 scheduleReset()，
     *   造成两次 requestLayout()。此方法直接操作 backing field，最终只触发一次重绘。
     *
     * @param basics  新的基准方向
     * @param percent 新的比例系数，必须大于 0
     */
    fun setBoth(basics: Basics, percent: Float) {
        require(percent > 0) { "percent must be positive, got $percent" }
        if (_basics == basics && _percent == percent) return  // 两个值都没变，直接跳过
        _basics = basics    // 直接写 backing field，不触发 setter，不触发 scheduleReset
        _percent = percent
        scheduleReset()     // 两个值都改完后，统一触发一次重绘
    }
    
    /**
     * 带动画地修改比例系数，适合比例切换时需要过渡效果的场景
     *
     * 原理：ValueAnimator 在每一帧更新 _percent 并调用 requestLayout()，
     *       从而形成平滑的布局动画
     *
     * @param target   目标比例系数，必须大于 0
     * @param duration 动画时长，单位毫秒，默认 300ms
     */
    fun setPercentAnimated(target: Float, duration: Long = 300L) {
        require(target > 0) { "target percent must be positive, got $target" }
        ValueAnimator.ofFloat(_percent, target).apply {
            this.duration = duration
            // DecelerateInterpolator：先快后慢，视觉上更自然
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                // 每帧直接更新 backing field，绕过 setter 的防抖逻辑，
                // 避免动画过程中被 "值相同则 return" 提前终止
                _percent = animator.animatedValue as Float
                requestLayout()  // 通知系统重新测量和布局
            }
        }.start()
    }
    
    // -------------------------------------------------------------------------
    // 测量逻辑
    // -------------------------------------------------------------------------
    
    /**
     * 重写 onMeasure，根据 basics 和 percent 计算最终宽高
     *
     * 与原版的区别：
     *   原版未调用 super.onMeasure()，导致 padding 被完全忽略。
     *   此版本在计算结果中用 coerceAtLeast 保证尺寸不小于对应方向的 padding 之和，
     *   防止内容区域出现负数。
     *
     * @param widthMeasureSpec  父容器传入的宽度约束（含模式和尺寸）
     * @param heightMeasureSpec 父容器传入的高度约束（含模式和尺寸）
     */
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // MeasureSpec.getSize 提取父容器允许的最大尺寸
        _widthMeasureSize = MeasureSpec.getSize(widthMeasureSpec)
        _heightMeasureSize = MeasureSpec.getSize(heightMeasureSpec)
        
        val (w, h) = when (_basics) {
            Basics.WIDTH -> {
                // 高度由宽度 × percent 得出
                // coerceAtLeast 确保高度至少能容纳垂直方向的 padding，不会出现负数内容区
                val height = (_percent * _widthMeasureSize).toInt()
                    .coerceAtLeast(paddingTop + paddingBottom)
                _widthMeasureSize to height
            }
            Basics.HEIGHT -> {
                // 宽度由高度 × percent 得出
                val width = (_percent * _heightMeasureSize).toInt()
                    .coerceAtLeast(paddingLeft + paddingRight)
                width to _heightMeasureSize
            }
        }
        
        // 将计算结果告知系统，替代 super.onMeasure() 的默认行为
        setMeasuredDimension(w, h)
    }
    
    // -------------------------------------------------------------------------
    // 内部工具方法
    // -------------------------------------------------------------------------
    
    /**
     * 安全地调度一次布局重置
     *
     * 为什么需要判断 isAttachedToWindow：
     *   若 View 尚未 attach（例如在 XML inflate 完成前调用了 setter），
     *   此时 layoutParams 可能为 null，直接调用 resetNewSize() 会崩溃。
     *   doOnLayout 会在 View 完成首次布局后再执行，规避这个时序问题。
     */
    private fun scheduleReset() {
        if (isAttachedToWindow) {
            resetNewSize()           // 已 attach，立即执行
        } else {
            doOnLayout { resetNewSize() }  // 未 attach，延迟到首次 layout 后执行
        }
    }
    
    /**
     * 更新 layoutParams 中的宽高，并触发重新布局
     *
     * updateLayoutParams 是 androidx.core.view 提供的扩展函数，
     * 内部封装了 layoutParams 的 get/set 和 requestLayout() 调用，
     * 等价于：
     *   val lp = layoutParams
     *   lp.width = w
     *   lp.height = h
     *   layoutParams = lp  // 触发 requestLayout
     */
    private fun resetNewSize() {
        // this@PercentImageView.width/height 是 View 当前实测宽高（单位 px）
        val (w, h) = calculateNewSize(_widthMeasureSize, _heightMeasureSize)
        updateLayoutParams {
            width  = w
            height = h
        }
    }
    
    /**
     * 纯函数：根据传入的可用宽高和当前配置，计算目标宽高
     *
     * 设计为纯函数（无副作用、不依赖成员变量以外的状态）的好处：
     *   - 可单独对此函数编写单元测试，无需构造完整的 View 环境
     *   - onMeasure 和 resetNewSize 都可以复用同一套计算逻辑，保持一致性
     *
     * @param width  当前可用宽度（px）
     * @param height 当前可用高度（px）
     * @return Pair(目标宽度, 目标高度)，配合解构声明使用
     */
    private fun calculateNewSize(width: Int, height: Int): Pair<Int, Int> = when (_basics) {
        Basics.WIDTH  -> width  to (_percent * width).toInt()
        Basics.HEIGHT -> (_percent * height).toInt() to height
        // enum 穷尽，无需 else
    }
}