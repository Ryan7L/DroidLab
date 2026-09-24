package com.ryan.wanandroid.common.widget

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.TypedArray
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.animation.AccelerateInterpolator
import androidx.annotation.FloatRange
import androidx.appcompat.widget.AppCompatButton
import androidx.core.graphics.toColorInt
import com.ryan.wanandroid.common.widget.SubmitButton.Companion.STYLE_LOADING
import com.ryan.wanandroid.common.widget.SubmitButton.Companion.STYLE_PROGRESS
import com.ryan.wanandroid.R
import kotlin.math.sqrt

/**
 * 带提交动画的按钮，支持以下状态流转：
 *
 * ```
 * Idle
 *   │ 点击 / showProgress()
 *   ▼
 * Submitting（按钮收缩动画）
 *   │ 动画结束
 *   ├─── 已有结果 ──▶ Result(succeed)（直接展示结果）
 *   └─── 无结果   ──▶ Loading（转圈 / 进度条）
 *                          │ showSucceed() / showError()
 *                          ▼
 *                     Result(succeed)（结果动画 → 展开）
 *                          │ reset()
 *                          ▼
 *                        Idle
 * ```
 *
 * 原作者：Unstoppable & Android 轮子哥
 * 原仓库：https://github.com/Someonewow/SubmitButton
 */
class SubmitButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatButton(context, attrs, defStyleAttr) {
    
    // ----------------------------------------------------------------
    // 状态机
    // ----------------------------------------------------------------
    
    /**
     * 按钮状态，使用 sealed class 替代 Int 常量：
     * - 编译器可在 when 表达式中强制穷举所有分支
     * - [Result] 直接携带 [succeed] 数据，无需额外字段
     */
    private sealed class ButtonState {
        /** 默认状态，按钮可点击 */
        data object Idle : ButtonState()
        
        /** 提交状态：按钮正在执行收缩动画（矩形 → 圆形） */
        data object Submitting : ButtonState()
        
        /** 加载状态：显示转圈或进度弧，等待结果 */
        data object Loading : ButtonState()
        
        /**
         * 结果状态：显示成功（✓）或失败（✗），并执行展开动画（圆形 → 矩形）。
         * @param succeed true = 成功；false = 失败
         */
        data class Result(val succeed: Boolean) : ButtonState()
    }
    
    /** 当前按钮状态，驱动 [onDraw] 的绘制分支和动画流转 */
    private var buttonState: ButtonState = ButtonState.Idle
    
    /**
     * 在 [Submitting] 阶段提前标记结果意图。
     *
     * 当收缩动画尚未结束时调用了 [showResult]，无法立即跳转至 [ButtonState.Result]，
     * 此时将目标结果暂存于此，等动画结束后由 [startSubmitAnim] 的 listener 读取并跳转。
     * 重置为 null 意味着当前无待处理的结果。
     */
    private var pendingResult: ButtonState.Result? = null
    
    // ----------------------------------------------------------------
    // 进度条样式
    // ----------------------------------------------------------------
    
    companion object {
        /** 进度样式：纯转圈，无进度值 */
        private const val STYLE_LOADING: Int = 0x00
        
        /** 进度样式：带百分比进度弧，由 [setProgress] 驱动 */
        private const val STYLE_PROGRESS: Int = 0x01
        
        /**
         * 防止描边被画布边缘裁剪的单侧边距，单位 px。
         * 取值为描边宽度（9px）的一半向上取整，再加 1px 安全余量。
         */
        private const val EDGE_PADDING_PX: Int = 6
    }
    
    // ----------------------------------------------------------------
    // 外观配置（由 XML 属性或默认值决定，初始化后不变）
    // ----------------------------------------------------------------
    
    /** 进度条 / 加载圆圈的颜色，对应 XML 属性 progressColor */
    private val progressColor: Int
    
    /** 成功状态的背景填充色，对应 XML 属性 succeedColor */
    private val succeedColor: Int
    
    /** 失败状态的背景填充色，对应 XML 属性 errorColor */
    private val errorColor: Int
    
    /** 进度条样式：[STYLE_LOADING] 或 [STYLE_PROGRESS] */
    private val progressStyle: Int
    
    // ----------------------------------------------------------------
    // 动态状态
    // ----------------------------------------------------------------
    
    /**
     * 当前进度值，范围 [0f, 1f]，仅 [STYLE_PROGRESS] 模式有效。
     * 由外部调用 [setProgress] 写入，在 [drawLoading] 中读取。
     */
    private var currentProgress: Float = 0f
    
    /**
     * 加载转圈动画的驱动值，范围 [0f, 1f]，由 [loadingAnim] 的 animatedFraction 驱动。
     * 在 [drawLoading] 中用于计算弧段的起止位置，产生"旋转延伸"视觉效果。
     */
    private var loadValue: Float = 0f
    
    // ----------------------------------------------------------------
    // 布局尺寸缓存
    // ----------------------------------------------------------------
    
    /**
     * 当前绘制宽度，在动画过程中于 [maxViewWidth] 和 [maxViewHeight] 之间线性变化：
     * - 收缩动画：maxViewWidth → maxViewHeight（矩形变圆形）
     * - 展开动画：maxViewHeight → maxViewWidth（圆形变矩形）
     */
    private var viewWidth: Int = 0
    
    /**
     * 当前绘制高度，在 [onSizeChanged] 后固定不变。
     * 按钮始终保持固定高度，仅宽度参与动画。
     */
    private var viewHeight: Int = 0
    
    /** View 实际可绘制宽度（= 测量宽度 - EDGE_PADDING_PX * 2），动画的起止最大值 */
    private var maxViewWidth: Int = 0
    
    /** View 实际可绘制高度（= 测量高度 - EDGE_PADDING_PX * 2），动画的收缩目标值 */
    private var maxViewHeight: Int = 0
    
    /**
     * 画布 X 轴平移量，始终等于 View 水平中心。
     * 将坐标系原点移至 View 中心后，所有绘制操作均可用对称的正负坐标表达，
     * 避免在每次绘制时手动计算偏移。
     */
    private var canvasX: Int = 0
    
    /** 画布 Y 轴平移量，始终等于 View 垂直中心 */
    private var canvasY: Int = 0
    
    // ----------------------------------------------------------------
    // 绘制对象（在 onDraw 之外创建并复用，避免 GC 压力）
    // ----------------------------------------------------------------
    
    /** 绘制按钮圆角矩形背景（填充 + 描边） */
    private lateinit var backgroundPaint: Paint
    
    /** 绘制加载圆弧或进度弧（仅描边） */
    private lateinit var loadingPaint: Paint
    
    /** 绘制结果符号 ✓ / ✗（仅描边，圆端线帽） */
    private lateinit var resultPaint: Paint
    
    /** 按钮圆角矩形的路径，每帧在 [drawButton] 中重建（宽度动态变化） */
    private val buttonPath: Path = Path()
    
    /**
     * 加载圆弧的完整圆路径，在 [onSizeChanged] 后缓存，之后不再重建。
     * [pathMeasure] 绑定此路径以获取总长度和截取片段。
     */
    private val loadPath: Path = Path()
    
    /**
     * 从 [loadPath] 截取的当前帧弧段，每帧在 [drawLoading] 中通过
     * [PathMeasure.getSegment] 更新，实际绘制此路径。
     */
    private val dstPath: Path = Path()
    
    /**
     * 绑定 [loadPath] 以支持按长度截取弧段。
     * 在 [onSizeChanged] 时绑定一次，后续仅更新 [dstPath]，无需重复 setPath。
     */
    private val pathMeasure: PathMeasure = PathMeasure()
    
    /**
     * 结果符号的路径（✓ 或 ✗），每次进入 [drawResult] 前 reset 并重建，
     * 确保不会在上次路径基础上累加线段。
     */
    private val resultPath: Path = Path()
    
    /** 按钮左端半圆的外接矩形，在 [drawButton] 中按当前 [viewWidth] 动态计算 */
    private val circleLeft: RectF = RectF()
    
    /** 按钮右端半圆的外接矩形，在 [drawButton] 中按当前 [viewWidth] 动态计算 */
    private val circleRight: RectF = RectF()
    
    /**
     * 加载圆圈的外接矩形（以坐标系原点为中心），在 [onSizeChanged] 中计算并缓存，
     * 圆的大小由 [maxViewHeight] 决定，后续不再变化。
     */
    private val circleMid: RectF = RectF()
    
    /**
     * 加载圆弧的总周长，在 [onSizeChanged] 中由 [pathMeasure] 测量后缓存。
     * [drawLoading] 中直接使用此值计算弧段比例，避免每帧重复测量。
     */
    private var cachedPathLength: Float = 0f
    
    // ----------------------------------------------------------------
    // 动画对象
    // ----------------------------------------------------------------
    
    /** 收缩动画：Idle → Submitting，宽度从 [maxViewWidth] 缩至 [maxViewHeight] */
    private var submitAnim: ValueAnimator? = null
    
    /** 转圈动画：Loading 期间无限循环，驱动 [loadValue] 从 0f 到 1f */
    private var loadingAnim: ValueAnimator? = null
    
    /** 展开动画：Loading/Submitting → Result，宽度从 [maxViewHeight] 扩至 [maxViewWidth] */
    private var resultAnim: ValueAnimator? = null
    
    /**
     * [showError] 延迟重置的 Runnable 引用。
     * 保存引用以便在新的延迟任务投递前或 [onDetachedFromWindow] 时取消，防止泄漏。
     */
    private var resetRunnable: Runnable? = null
    
    // ----------------------------------------------------------------
    // 初始化
    // ----------------------------------------------------------------
    
    init {
        // Path.op 等操作在硬件加速下不受支持，必须切换为软件渲染层
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        
        // 读取 XML 自定义属性
        val typedArray: TypedArray =
            context.obtainStyledAttributes(attrs, R.styleable.SubmitButton, defStyleAttr, 0)
        try {
            progressColor = typedArray.getColor(
                R.styleable.SubmitButton_progressColor, getAccentColor()
            )
            succeedColor = typedArray.getColor(
                R.styleable.SubmitButton_succeedColor, "#19CC95".toColorInt()
            )
            errorColor = typedArray.getColor(
                R.styleable.SubmitButton_errorColor, "#FC8E34".toColorInt()
            )
            progressStyle = typedArray.getInt(
                R.styleable.SubmitButton_progressStyle, STYLE_LOADING
            )
        } finally {
            typedArray.recycle()
        }
        
        // 颜色读取完毕后才能初始化 Paint（Paint 颜色依赖 progressColor）
        initPaints()
    }
    
    // ----------------------------------------------------------------
    // 尺寸测量
    // ----------------------------------------------------------------
    
    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        
        // Loading 动画执行期间跳过尺寸更新，防止动画中途因 requestLayout 导致画面跳变。
        // 动画结束后 startResultAnim 的 listener 会主动调用 requestLayout 触发一次更新。
        if (buttonState == ButtonState.Loading) return
        
        viewWidth = width - EDGE_PADDING_PX * 2
        viewHeight = height - EDGE_PADDING_PX * 2
        canvasX = width / 2
        canvasY = height / 2
        maxViewWidth = viewWidth
        maxViewHeight = viewHeight
        
        // 圆的大小由 maxViewHeight 决定，尺寸确定后缓存路径和总长度，
        // 避免在 drawLoading 中每帧重复构建和测量
        circleMid.set(
            -maxViewHeight / 2f, -maxViewHeight / 2f,
            maxViewHeight / 2f, maxViewHeight / 2f
        )
        loadPath.reset()
        // 起点 270°（12 点钟方向），扫过 359.999° 以避免首尾坐标重合导致 PathMeasure 异常
        loadPath.addArc(circleMid, 270f, 359.999f)
        pathMeasure.setPath(loadPath, true)
        cachedPathLength = pathMeasure.length
    }
    
    // ----------------------------------------------------------------
    // 绘制
    // ----------------------------------------------------------------
    
    override fun onDraw(canvas: Canvas) {
        when (val state = buttonState) {
            // 默认状态：交由父类绘制文字、背景等原生内容
            ButtonState.Idle -> super.onDraw(canvas)
            
            // 提交 / 加载状态：自绘圆角矩形 + 加载弧
            ButtonState.Submitting,
            ButtonState.Loading -> {
                // 清除画布上残留的系统背景，防止与自绘内容叠加产生视觉错误
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                // 将坐标系原点移至 View 中心，后续绘制均以中心为基准使用对称坐标
                canvas.translate(canvasX.toFloat(), canvasY.toFloat())
                drawButton(canvas)
                drawLoading(canvas)
            }
            
            // 结果状态：自绘圆角矩形 + 结果符号（succeed 来自 state 携带的数据）
            is ButtonState.Result -> {
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                canvas.translate(canvasX.toFloat(), canvasY.toFloat())
                drawButton(canvas)
                drawResult(canvas, state.succeed)
            }
        }
    }
    
    /**
     * 绘制圆角矩形按钮轮廓（坐标系以 View 中心为原点）。
     *
     * 形状由两段直线和两个半圆弧拼合：
     * - 左端半圆（从底部 90° 顺时针扫 180° 至顶部）
     * - 顶边直线（向右延伸至右半圆左端）
     * - 右端半圆（从顶部 270° 顺时针扫 180° 至底部）
     * - 底边直线（Path 自动闭合至起点）
     */
    private fun drawButton(canvas: Canvas) {
        buttonPath.reset()
        val halfW = viewWidth / 2f
        val halfH = viewHeight / 2f
        
        circleLeft.set(-halfW, -halfH, -halfW + viewHeight, halfH)
        buttonPath.arcTo(circleLeft, 90f, 180f)
        buttonPath.lineTo(halfW - halfH, -halfH)
        
        circleRight.set(halfW - viewHeight, -halfH, halfW, halfH)
        buttonPath.arcTo(circleRight, 270f, 180f)
        buttonPath.lineTo(-halfW + halfH, halfH)
        
        canvas.drawPath(buttonPath, backgroundPaint)
    }
    
    /**
     * 绘制加载弧段（坐标系以 View 中心为原点）。
     *
     * [STYLE_LOADING] 模式（转圈）：
     *   弧段起点随 [loadValue] 在圆周上旋转，弧长从 0 延伸到半圆后随之旋转，
     *   产生"追尾"的动态效果。
     *
     * [STYLE_PROGRESS] 模式（进度条）：
     *   弧段固定从 12 点钟方向起，长度跟随 [currentProgress] 线性增长。
     *
     * [loadPath] 和 [cachedPathLength] 已在 [onSizeChanged] 中缓存，此处直接使用。
     */
    private fun drawLoading(canvas: Canvas) {
        dstPath.reset()
        val startD: Float
        val stopD: Float
        if (progressStyle == STYLE_LOADING) {
            startD = cachedPathLength * loadValue
            stopD = startD + cachedPathLength / 2f * loadValue
        } else {
            startD = 0f
            stopD = cachedPathLength * currentProgress
        }
        pathMeasure.getSegment(startD, stopD, dstPath, true)
        canvas.drawPath(dstPath, loadingPaint)
    }
    
    /**
     * 绘制结果符号（坐标系以 View 中心为原点）。
     *
     * 成功（✓）：三点折线，折点的 y 坐标由黄金比例推导以保持视觉平衡。
     * 失败（✗）：两条互相交叉的对角线，用 moveTo 分隔两笔避免连接。
     *
     * 基础绘制单元 unit = viewHeight / 6，使符号尺寸与按钮高度成比例缩放。
     */
    private fun drawResult(canvas: Canvas, succeed: Boolean) {
        // 每次重建前必须 reset，否则路径会在上次基础上累加线段导致重影
        resultPath.reset()
        val unit = viewHeight / 6f
        if (succeed) {
            resultPath.moveTo(-unit, 0f)
            resultPath.lineTo(0f, (-unit + (1 + sqrt(5.0)) * unit / 2).toFloat())
            resultPath.lineTo(unit, -unit)
        } else {
            resultPath.moveTo(-unit, unit)
            resultPath.lineTo(unit, -unit)
            resultPath.moveTo(-unit, -unit)
            resultPath.lineTo(unit, unit)
        }
        canvas.drawPath(resultPath, resultPaint)
    }
    
    // ----------------------------------------------------------------
    // 动画控制
    // ----------------------------------------------------------------
    
    /**
     * 启动按钮收缩动画，将按钮从矩形（[maxViewWidth]）压缩为圆形（[maxViewHeight]）。
     *
     * 动画期间：宽度等于高度的瞬间切换为描边样式，呈现圆形等待圈轮廓。
     * 动画结束：若已有 [pendingResult] 则直接跳至结果动画，否则进入加载动画。
     */
    private fun startSubmitAnim() {
        buttonState = ButtonState.Submitting
        submitAnim = ValueAnimator.ofInt(maxViewWidth, maxViewHeight).apply {
            duration = 300
            interpolator = AccelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    val pending = pendingResult
                    if (pending != null) {
                        // 收缩动画期间已有结果到达，直接跳过加载阶段
                        pendingResult = null
                        buttonState = pending
                        startResultAnim(pending.succeed)
                    } else {
                        startLoadingAnim()
                    }
                }
            })
            addUpdateListener { animation ->
                viewWidth = animation.animatedValue as Int
                if (viewWidth == viewHeight) {
                    backgroundPaint.color = "#DDDDDD".toColorInt()
                    backgroundPaint.style = Paint.Style.STROKE
                }
                invalidate()
            }
            start()
        }
    }
    
    /**
     * 启动加载动画，进入持续等待状态。
     *
     * [STYLE_LOADING]：启动无限循环动画，通过 animatedFraction 驱动 [loadValue] 变化。
     * [STYLE_PROGRESS]：不启动自动动画，完全由外部调用 [setProgress] 触发重绘。
     */
    private fun startLoadingAnim() {
        buttonState = ButtonState.Loading
        if (progressStyle == STYLE_PROGRESS) return
        loadingAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2000
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { animation ->
                // animatedFraction 等价于 ofFloat(0,1) 的 animatedValue，无需强转
                loadValue = animation.animatedFraction
                invalidate()
            }
            start()
        }
    }
    
    /**
     * 启动结果展开动画，将按钮从圆形（[maxViewHeight]）展开为矩形（[maxViewWidth]）。
     *
     * 动画期间：
     * - [resultPaint] alpha 随展开进度线性从 0 增至 255，结果符号渐显
     * - 宽度等于高度的瞬间切换背景色并恢复填充样式，呈现最终结果色
     *
     * 动画结束后调用 [requestLayout]，触发 [onSizeChanged] 修正因 Loading 阶段跳过的尺寸缓存。
     *
     * @param succeed 决定背景色使用 [succeedColor] 还是 [errorColor]
     */
    private fun startResultAnim(succeed: Boolean) {
        loadingAnim?.cancel()
        resultAnim = ValueAnimator.ofInt(maxViewHeight, maxViewWidth).apply {
            duration = 300
            interpolator = AccelerateInterpolator()
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    requestLayout()
                }
            })
            addUpdateListener { animation ->
                viewWidth = animation.animatedValue as Int
                // alpha 随展开幅度线性增长：宽度从 maxViewHeight 到 maxViewWidth，alpha 从 0 到 255
                resultPaint.alpha =
                    ((viewWidth - maxViewHeight) * 255) / (maxViewWidth - maxViewHeight)
                if (viewWidth == maxViewHeight) {
                    backgroundPaint.color = if (succeed) succeedColor else errorColor
                    backgroundPaint.style = Paint.Style.FILL_AND_STROKE
                }
                invalidate()
            }
            start()
        }
    }
    
    // ----------------------------------------------------------------
    // 点击与生命周期
    // ----------------------------------------------------------------
    
    /**
     * 仅在 [ButtonState.Idle] 下响应点击并启动提交流程；
     * 其他状态下点击无效，防止动画中途被打断或重复触发。
     */
    override fun performClick(): Boolean {
        if (buttonState == ButtonState.Idle) {
            startSubmitAnim()
            return super.performClick()
        }
        return true
    }
    
    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        // View 从窗口移除时取消所有动画和延迟任务，防止持有 View 引用导致内存泄漏
        cancelAllAnimations()
        resetRunnable?.let { removeCallbacks(it) }
        resetRunnable = null
    }
    
    // ----------------------------------------------------------------
    // 公开 API
    // ----------------------------------------------------------------
    
    /**
     * 以编程方式触发加载流程，效果等同于用户点击按钮但不派发 AccessibilityEvent。
     * 仅在 [ButtonState.Idle] 时有效。
     */
    fun showProgress() {
        if (buttonState == ButtonState.Idle) {
            startSubmitAnim()
        }
    }
    
    /** 展示成功结果，显示 ✓ 并将背景切换为 [succeedColor] */
    fun showSucceed() {
        showResult(succeed = true)
    }
    
    /** 展示失败结果，显示 ✗ 并将背景切换为 [errorColor] */
    fun showError() {
        showResult(succeed = false)
    }
    
    /**
     * 展示失败结果，并在 [delayMillis] 毫秒后自动调用 [reset] 恢复至 [ButtonState.Idle]。
     *
     * 若在延迟期间再次调用此方法，旧的延迟任务会被取消并以新的为准。
     * 若 View 在延迟期间被移除，延迟任务会在 [onDetachedFromWindow] 中自动取消。
     *
     * @param delayMillis 自动重置的延迟时间（毫秒）
     */
    fun showError(delayMillis: Long) {
        // 取消上一次尚未执行的重置任务，防止旧 Runnable 泄漏并避免时序冲突
        resetRunnable?.let { removeCallbacks(it) }
        showResult(succeed = false)
        resetRunnable = Runnable { reset() }.also { postDelayed(it, delayMillis) }
    }
    
    /**
     * 设置加载进度（仅 [STYLE_PROGRESS] 模式有效）。
     *
     * @param progress 进度值，范围 [0.0, 1.0]
     */
    fun setProgress(@FloatRange(from = 0.0, to = 1.0) progress: Float) {
        currentProgress = progress
        if (progressStyle == STYLE_PROGRESS && buttonState == ButtonState.Loading) {
            invalidate()
        }
    }
    
    /**
     * 取消所有动画并将按钮恢复至 [ButtonState.Idle] 的初始外观。
     * 可在任意状态下调用。
     */
    fun reset() {
        cancelAllAnimations()
        buttonState = ButtonState.Idle
        pendingResult = null
        viewWidth = maxViewWidth
        viewHeight = maxViewHeight
        currentProgress = 0f
        loadValue = 0f
        initPaints()
        invalidate()
    }
    
    // ----------------------------------------------------------------
    // 私有辅助
    // ----------------------------------------------------------------
    
    /**
     * 取消所有正在执行的动画。
     * 集中管理，避免在多处分散调用三个动画的 cancel()。
     */
    private fun cancelAllAnimations() {
        submitAnim?.cancel()
        loadingAnim?.cancel()
        resultAnim?.cancel()
    }
    
    /**
     * 初始化（或重置）所有画笔至默认样式。
     *
     * 在 [init] 中颜色属性读取完毕后调用一次，在 [reset] 中再次调用以恢复初始状态。
     * 与路径无关，路径在各自的绘制方法内按需 reset()。
     */
    private fun initPaints() {
        backgroundPaint = Paint().apply {
            color = progressColor
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = 5f
            isAntiAlias = true
        }
        loadingPaint = Paint().apply {
            color = progressColor
            style = Paint.Style.STROKE
            strokeWidth = 9f
            isAntiAlias = true
        }
        resultPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 9f
            strokeCap = Paint.Cap.ROUND
            isAntiAlias = true
        }
    }
    
    /**
     * 展示结果的内部通用入口，由 [showSucceed]、[showError]、[showError(Long)] 调用。
     *
     * 忽略调用的情况：
     * - [ButtonState.Idle]：尚未开始提交，此时展示结果无意义
     * - [ButtonState.Result]：已在展示结果，防止重复触发展开动画
     * - [pendingResult] 非 null：结果已标记，等待收缩动画结束后处理
     *
     * 若当前处于 [ButtonState.Submitting]（收缩动画中），将结果暂存于 [pendingResult]，
     * 收缩动画结束后 listener 会读取并直接跳至结果动画。
     *
     * @param succeed true = 成功；false = 失败
     */
    private fun showResult(succeed: Boolean) {
        if (buttonState == ButtonState.Idle
            || buttonState is ButtonState.Result
            || pendingResult != null
        ) return
        
        val result = ButtonState.Result(succeed)
        when (buttonState) {
            ButtonState.Submitting -> {
                // 收缩动画尚未结束，暂存结果，待动画结束后由 startSubmitAnim 的 listener 处理
                pendingResult = result
            }
            ButtonState.Loading -> {
                buttonState = result
                startResultAnim(succeed)
            }
            else -> Unit
        }
    }
    
    /**
     * 读取当前主题的 [R.attr.colorAccent] 作为默认进度色。
     * 若主题中未定义该属性（resolveAttribute 返回 false），回退到 [Color.BLUE] 避免透明色。
     *
     * 注意：colorAccent 是 AppCompat 旧属性，Material3 主题下已弃用。
     * 如使用 Material3，建议改用 com.google.android.material.R.attr.colorSecondary
     * 或通过 MaterialColors.getColor() 获取主题色。
     */
    private fun getAccentColor(): Int {
        val typedValue = TypedValue()
        val resolved = context.theme.resolveAttribute(android.R.attr.colorAccent, typedValue, true)
        return if (resolved) typedValue.data else Color.BLUE
    }
}