package com.crayon.droidlab.common.ui.secondfloor

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Outline
import android.os.Build
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.crayon.droidlab.R
import com.crayon.droidlab.common.ext.dimension.dp
import com.crayon.droidlab.common.ext.view.setMultiListener
import com.crayon.droidlab.common.ui.refreshheader.PoetryRefreshHeader
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import per.goweii.cropimageview.CropImageView

/**
 * 二楼组件
 *
 * 封装"下拉进入二级页面"的完整交互，包括：
 * - 通过 [SmartRefreshLayout] 的 header 拖拽触发
 * - 主内容缩放、遮罩渐显、背景视差等联动动画
 * - ActionBar 隐藏/显示
 * - 底部导航栏联动
 * - 返回键拦截
 * - 圆角裁剪
 *
 * ## 层级结构
 * ```
 * SecondFloorView (FrameLayout)
 * ├── CropImageView (ivBackground)     — 二楼背景图，支持视差自动移动
 * ├── FrameLayout (flSfContent)        — 二楼内容容器，放 Fragment
 * ├── FrameLayout (flMainWrapper)      — 主内容容器，XML 子 View 自动重定向到这里
 * ├── View (vMask)                     — 半透明遮罩
 * └── FrameLayout (flHandle)           — 底部拖拽手柄
 * ```
 *
 * ## XML 使用
 * ```xml
 * <com.crayon.droidlab.common.ui.secondfloor.SecondFloorView
 *     android:id="@+id/second_floor"
 *     android:layout_width="match_parent"
 *     android:layout_height="match_parent"
 *     app:sf_pullThreshold="1.5"
 *     app:sf_animDuration="300"
 *     app:sf_cornerRadius="24dp">
 *
 *     <!-- 主内容（SmartRefreshLayout + RecyclerView 等）放这里 -->
 *     <include layout="@layout/layout_home_content" />
 *
 * </com.crayon.droidlab.common.ui.secondfloor.SecondFloorView>
 * ```
 *
 * ## 代码使用
 * ```kotlin
 * // Fragment 中
 * secondFloor.bindActionBar(vb.abc)
 * secondFloor.bindBottomBar(activity.findViewById(R.id.bottom_bar))
 * secondFloor.attachToRefreshLayout(vb.srl)
 * secondFloor.setupBackPressHandling(activity)
 * secondFloor.setSecondFloorBackgroundColor(primaryColor)
 *
 * childFragmentManager.beginTransaction()
 *     .add(secondFloor.secondFloorContainerId, BookFragment())
 *     .commit()
 *
 * secondFloor.setOnStateChangedListener { state ->
 *     when (state) {
 *         SecondFloorView.State.OPEN -> banner.stop()
 *         SecondFloorView.State.CLOSED -> banner.start()
 *     }
 * }
 * ```
 */
class SecondFloorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    // ════════════════════════════════════════════════════════════════════
    // 配置
    // ════════════════════════════════════════════════════════════════════

    /** 二楼组件配置，可通过代码修改或通过 XML 属性初始化 */
    var config = SecondFloorConfig()
        private set

    // ════════════════════════════════════════════════════════════════════
    // 内部 View
    // ════════════════════════════════════════════════════════════════════

    private val ivBackground: CropImageView
    private val flSfContent: FrameLayout
    private val flMainWrapper: FrameLayout
    private val vMask: View
    private val flHandle: FrameLayout

    // ════════════════════════════════════════════════════════════════════
    // 外部绑定
    // ════════════════════════════════════════════════════════════════════

    private var actionBar: View? = null
    private var bottomBar: View? = null

    // ════════════════════════════════════════════════════════════════════
    // 状态
    // ════════════════════════════════════════════════════════════════════

    /** 二楼状态枚举 */
    enum class State {
        /** 二楼关闭，显示首页 */
        CLOSED,
        /** 二楼打开，显示二级页面 */
        OPEN,
        /** 正在执行开/关动画 */
        ANIMATING
    }

    private var state = State.CLOSED
    private var onStateChangedListener: ((State) -> Unit)? = null
    private var onProgressListener: ((Float) -> Unit)? = null
    private var backPressedCallback: OnBackPressedCallback? = null

    /** 当前动画进度（0f = 关闭, 1f = 完全打开） */
    var progress: Float = 0f
        private set

    // ════════════════════════════════════════════════════════════════════
    // 动画
    // ════════════════════════════════════════════════════════════════════

    private var openAnimator: ValueAnimator? = null
    private var closeAnimator: ValueAnimator? = null

    // ════════════════════════════════════════════════════════════════════
    // 拖拽触发状态
    // ════════════════════════════════════════════════════════════════════

    private var isPullTriggered = false

    /** 标记 inflate 是否完成，防止 addView 重定向误伤内部 View */
    private var isInflated = false

    // ════════════════════════════════════════════════════════════════════
    // 初始化
    // ════════════════════════════════════════════════════════════════════

    init {
        inflate(context, R.layout.layout_second_floor_view, this)
        ivBackground = findViewById(R.id.iv_sf_background)
        flSfContent = findViewById(R.id.fl_sf_content)
        flMainWrapper = findViewById(R.id.fl_main_wrapper)
        vMask = findViewById(R.id.v_sf_mask)
        flHandle = findViewById(R.id.fl_sf_handle)

        // 读取 XML 自定义属性
        attrs?.let { initFromAttrs(it) }

        // 遮罩和手柄点击 → 关闭二楼
        vMask.setOnClickListener { if (state == State.OPEN) close() }
        flHandle.setOnClickListener { if (state == State.OPEN) close() }

        // CropImageView 初始化：启用自动缓慢移动视差效果
        ivBackground.apply {
            cropType = CropImageView.CropType.CENTER
            cropScale = config.bgScale
            autoMoveDuration = 20_000
            smoothMoveAnimDuration = 0
        }

        isInflated = true
    }

    /**
     * 从 XML 自定义属性读取配置，覆盖 [SecondFloorConfig] 的默认值。
     */
    private fun initFromAttrs(attrs: AttributeSet) {
        val ta = context.obtainStyledAttributes(attrs, R.styleable.SecondFloorView)
        try {
            config = config.copy(
                pullThreshold = ta.getFloat(R.styleable.SecondFloorView_sf_pullThreshold, config.pullThreshold),
                maskStartFraction = ta.getFloat(R.styleable.SecondFloorView_sf_maskStartFraction, config.maskStartFraction),
                minContentScale = ta.getFloat(R.styleable.SecondFloorView_sf_minContentScale, config.minContentScale),
                animDuration = ta.getInteger(R.styleable.SecondFloorView_sf_animDuration, config.animDuration.toInt()).toLong(),
                bgScale = ta.getFloat(R.styleable.SecondFloorView_sf_bgScale, config.bgScale),
                cornerRadius = ta.getDimension(R.styleable.SecondFloorView_sf_cornerRadius, config.cornerRadius.dp),
                hapticEnabled = ta.getBoolean(R.styleable.SecondFloorView_sf_hapticEnabled, config.hapticEnabled),
                maskColor = ta.getColor(R.styleable.SecondFloorView_sf_maskColor, config.maskColor)
            )
            // 应用遮罩颜色
            if (config.maskColor != 0) {
                vMask.setBackgroundColor(config.maskColor)
            }
        } finally {
            ta.recycle()
        }
    }

    /**
     * 拦截 XML 中直接添加的子 View，将它们放入主内容容器 [flMainWrapper]，
     * 而不是直接放在 SecondFloorView 下（否则会被内部的背景/遮罩层遮挡）。
     *
     * 仅在 [isInflated] 为 true 时才重定向，避免 init 阶段 inflate 内部 View 时被误拦截。
     */
    override fun addView(child: View, index: Int, params: ViewGroup.LayoutParams) {
        if (isInflated && child !== flMainWrapper && child !== ivBackground
            && child !== flSfContent && child !== vMask && child !== flHandle
        ) {
            flMainWrapper.addView(child, index, params)
        } else {
            super.addView(child, index, params)
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // 对外 API —— 绑定
    // ════════════════════════════════════════════════════════════════════

    /**
     * 绑定 ActionBar（标题栏），二楼开/关时自动隐藏/显示。
     *
     * @param actionBar ActionBar 的根 View
     */
    fun bindActionBar(actionBar: View) {
        this.actionBar = actionBar
    }

    /**
     * 绑定底部导航栏，二楼开/关时自动下移/恢复。
     *
     * 底部栏通常在 Activity 的 DecorView 中，不属于 Fragment 的 View 树，
     * 所以需要从外部传入。
     *
     * @param bottomBar 底部导航栏 View
     */
    fun bindBottomBar(bottomBar: View) {
        this.bottomBar = bottomBar
    }

    /**
     * 设置二楼背景图
     *
     * @param resId 图片资源 ID
     */
    fun setSecondFloorBackground(resId: Int) {
        ivBackground.setImageResource(resId)
        ivBackground.visibility = VISIBLE
        ivBackground.setAutoMove(true)
    }

    /**
     * 设置二楼背景色（当不需要图片时使用）
     *
     * @param color 颜色值
     */
    fun setSecondFloorBackgroundColor(color: Int) {
        ivBackground.setBackgroundColor(color)
        ivBackground.visibility = VISIBLE
    }

    /**
     * 设置二楼内容的底部间距
     *
     * 用于为底部导航栏留出空间，避免二楼内容被底部栏遮挡。
     * 对应 app 模块中的 `fl_dl_second_floor.setPadding(0, 0, 0, closeHeight)`。
     *
     * @param bottomPx 底部间距（px），通常传入底部栏高度
     */
    fun setSecondFloorBottomPadding(bottomPx: Int) {
        flSfContent.setPadding(0, 0, 0, bottomPx)
    }

    /**
     * 获取二楼内容容器的 ID，用于添加 Fragment。
     *
     * ```kotlin
     * childFragmentManager.beginTransaction()
     *     .add(secondFloor.secondFloorContainerId, BookFragment())
     *     .commit()
     * ```
     */
    val secondFloorContainerId: Int get() = R.id.fl_sf_content

    /**
     * 动态更新配置
     *
     * @param block 在 lambda 中修改配置，返回新的 [SecondFloorConfig]
     */
    fun updateConfig(block: SecondFloorConfig.() -> SecondFloorConfig) {
        config = config.block()
        // 遮罩颜色可能改变
        if (config.maskColor != 0) {
            vMask.setBackgroundColor(config.maskColor)
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // 对外 API —— 手势绑定
    // ════════════════════════════════════════════════════════════════════

    /**
     * 绑定 SmartRefreshLayout，监听 header 拖拽事件来触发二楼。
     *
     * 当下拉距离超过 [SecondFloorConfig.pullThreshold] 倍 header 高度时，
     * 松手后进入二楼；否则恢复正常下拉刷新。
     *
     * @param refreshLayout 要绑定的 SmartRefreshLayout
     * @param poetryRefreshHeader 可选的诗词刷新头，触发二楼时改变文案
     * @param secondFloorText 二楼触发时显示的文案
     */
    fun attachToRefreshLayout(
        refreshLayout: SmartRefreshLayout,
        poetryRefreshHeader: PoetryRefreshHeader? = null,
        secondFloorText: String? = null
    ) {
        refreshLayout.setMultiListener(
            onHeaderMoving = { _, isDragging, percent, _, _, _ ->
                if (!isDragging) return@setMultiListener

                if (percent > config.pullThreshold) {
                    if (!isPullTriggered) {
                        isPullTriggered = true
                        if (config.hapticEnabled) {
                            performDragHaptic()
                        }
                        // 隐藏 ActionBar
                        animateActionBar(hide = true, duration = 200)
                        // 更新刷新头文案
                        if (secondFloorText != null) {
                            poetryRefreshHeader?.setTextAndHideIcon(secondFloorText)
                        }
                    }
                } else {
                    if (isPullTriggered) {
                        isPullTriggered = false
                        // 恢复 ActionBar
                        animateActionBar(hide = false, duration = 200)
                        // 恢复刷新头状态
                        poetryRefreshHeader?.restoreToCurrState()
                    }
                }
            },
            onHeaderReleased = { _, _, _ ->
                if (isPullTriggered) {
                    isPullTriggered = false
                    // 关闭 SmartRefreshLayout header
                    refreshLayout.closeHeaderOrFooter()
                    refreshLayout.finishRefresh()
                    // 打开二楼
                    open()
                }
            }
        )
    }

    // ════════════════════════════════════════════════════════════════════
    // 对外 API —— 状态控制
    // ════════════════════════════════════════════════════════════════════

    /** 当前是否处于二楼打开状态 */
    fun isOpen(): Boolean = state == State.OPEN

    /** 当前是否正在执行动画 */
    fun isAnimating(): Boolean = state == State.ANIMATING

    /**
     * 打开二楼（展开二级页面）
     *
     * @param animate 是否使用动画，默认 true
     */
    fun open(animate: Boolean = true) {
        if (state == State.OPEN || state == State.ANIMATING) return
        closeAnimator?.cancel()

        // 显示二楼背景和内容
        ivBackground.visibility = VISIBLE
        flSfContent.visibility = VISIBLE
        vMask.visibility = VISIBLE

        if (animate) {
            setState(State.ANIMATING)
            openAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = config.animDuration
                interpolator = DecelerateInterpolator()
                addUpdateListener { applyProgress(it.animatedValue as Float) }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        ivBackground.setAutoMove(true)
                        setState(State.OPEN)
                    }
                })
                start()
            }
        } else {
            applyProgress(1f)
            ivBackground.setAutoMove(true)
            setState(State.OPEN)
        }
    }

    /**
     * 关闭二楼（回到首页）
     *
     * @param animate 是否使用动画，默认 true
     */
    fun close(animate: Boolean = true) {
        if (state == State.CLOSED) return
        openAnimator?.cancel()
        ivBackground.setAutoMove(false)

        if (animate) {
            setState(State.ANIMATING)
            closeAnimator = ValueAnimator.ofFloat(1f, 0f).apply {
                duration = config.animDuration
                interpolator = DecelerateInterpolator()
                addUpdateListener { applyProgress(it.animatedValue as Float) }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        flSfContent.visibility = INVISIBLE
                        ivBackground.visibility = INVISIBLE
                        vMask.visibility = INVISIBLE
                        setState(State.CLOSED)
                    }
                })
                start()
            }
        } else {
            applyProgress(0f)
            flSfContent.visibility = INVISIBLE
            ivBackground.visibility = INVISIBLE
            vMask.visibility = INVISIBLE
            setState(State.CLOSED)
        }
    }

    /**
     * 设置状态变化监听器
     *
     * @param listener 状态变化回调，参数为新的 [State]
     */
    fun setOnStateChangedListener(listener: (State) -> Unit) {
        onStateChangedListener = listener
    }

    /**
     * 由外部驱动连续拖拽进度（0f = 关闭, 1f = 完全打开）
     *
     * 当外部使用 ViewDragHelper 等实现连续拖拽时，通过此方法实时驱动二楼动画。
     * 典型场景：二楼打开后，用户从底部向上拖拽主内容来关闭二楼。
     *
     * 与 [open] / [close] 不同，此方法不会启动 ValueAnimator，
     * 而是直接设置动画进度，适合高频调用（每帧调用一次）。
     *
     * 调用方需要在拖拽开始时调用 [onDragStart]，拖拽结束时调用 [onDragEnd]。
     *
     * @param fraction 当前拖拽比例，0f = 完全关闭, 1f = 完全打开
     *
     * ```kotlin
     * // 在 ViewDragHelper.Callback.onViewPositionChanged 中
     * val fraction = 1f - (currentTop - minTop).toFloat() / (maxTop - minTop)
     * secondFloor.dragTo(fraction)
     * ```
     */
    fun dragTo(fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        // 确保二楼可见
        if (f > 0f) {
            ivBackground.visibility = VISIBLE
            flSfContent.visibility = VISIBLE
            vMask.visibility = VISIBLE
        }
        applyProgress(f)
    }

    /**
     * 外部连续拖拽开始时调用
     *
     * 会暂停背景自动移动，通知状态变化。
     */
    fun onDragStart() {
        ivBackground.setAutoMove(false)
        setState(State.ANIMATING)
    }

    /**
     * 外部连续拖拽结束时调用
     *
     * 根据当前进度决定打开或关闭二楼，并播放收尾动画。
     *
     * @param fraction 松手时的进度值
     * @param velocityY 竖直方向速度（可选，正 = 向下, 负 = 向上），用于判断甩动方向
     * @param dismissThreshold 判定关闭的进度阈值，默认 0.5f
     */
    fun onDragEnd(fraction: Float, velocityY: Float = 0f, dismissThreshold: Float = 0.5f) {
        // 根据速度或位置决定打开/关闭
        val shouldOpen = when {
            velocityY < -500f -> true   // 快速向上甩 → 打开
            velocityY > 500f -> false  // 快速向下甩 → 关闭
            else -> fraction > dismissThreshold  // 根据位置判断
        }

        if (shouldOpen) {
            // 从当前位置动画到完全打开
            animateToProgress(from = fraction, to = 1f) {
                ivBackground.setAutoMove(true)
                setState(State.OPEN)
            }
        } else {
            // 从当前位置动画到完全关闭
            animateToProgress(from = fraction, to = 0f) {
                flSfContent.visibility = INVISIBLE
                ivBackground.visibility = INVISIBLE
                vMask.visibility = INVISIBLE
                setState(State.CLOSED)
            }
        }
    }

    /**
     * 从当前进度动画到目标进度
     */
    private fun animateToProgress(from: Float, to: Float, onEnd: () -> Unit) {
        openAnimator?.cancel()
        closeAnimator?.cancel()
        setState(State.ANIMATING)

        val anim = ValueAnimator.ofFloat(from, to).apply {
            duration = config.animDuration
            interpolator = DecelerateInterpolator()
            addUpdateListener { applyProgress(it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    onEnd()
                }
            })
        }
        if (to > from) openAnimator = anim else closeAnimator = anim
        anim.start()
    }

    /**
     * 设置开/关进度监听器
     *
     * 在开/关动画过程中持续回调，参数为当前进度（0f = 关闭, 1f = 完全打开）。
     * 可用于联动外部自定义动画。
     *
     * @param listener 进度回调
     */
    fun setOnProgressListener(listener: (Float) -> Unit) {
        onProgressListener = listener
    }

    // ════════════════════════════════════════════════════════════════════
    // 对外 API —— 返回键
    // ════════════════════════════════════════════════════════════════════

    /**
     * 绑定返回键处理：二楼打开时按返回键关闭二楼，而非退出 Activity。
     *
     * @param activity 当前 Activity（需要 [ComponentActivity] 以使用 OnBackPressedDispatcher）
     */
    fun setupBackPressHandling(activity: ComponentActivity) {
        backPressedCallback?.remove()
        backPressedCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                close()
            }
        }
        activity.onBackPressedDispatcher.addCallback(activity, backPressedCallback!!)
    }

    // ════════════════════════════════════════════════════════════════════
    // 内部实现 —— 动画进度
    // ════════════════════════════════════════════════════════════════════

    /**
     * 应用动画进度（0f = 关闭, 1f = 完全打开）
     *
     * 所有联动动画集中在此方法，由 open/close 的 ValueAnimator 驱动。
     * 包含：主内容缩放、遮罩渐显、背景视差、ActionBar 隐藏、底部栏下滑、圆角变化。
     */
    private fun applyProgress(f: Float) {
        progress = f
        val minScale = config.minContentScale
        val scale = minScale + f * (1f - minScale)

        // 主内容：缩放（以顶部中心为锚点，模拟向下推开的效果）
        flMainWrapper.pivotX = flMainWrapper.width * 0.5f
        flMainWrapper.pivotY = 0f
        flMainWrapper.scaleX = scale
        flMainWrapper.scaleY = scale

        // 主内容：圆角裁剪
        val cornerRadiusPx = config.cornerRadius
        flMainWrapper.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx * f)
            }
        }
        flMainWrapper.clipToOutline = f > 0f

        // 遮罩：在 maskStartFraction 之后渐显
        vMask.alpha = if (f < config.maskStartFraction) {
            0f
        } else {
            (f - config.maskStartFraction) / (1f - config.maskStartFraction)
        }

        // 二楼内容：淡入
        flSfContent.alpha = f

        // 背景：通过 CropImageView 的 cropScale 实现视差缩放
        // 二楼关闭时 bgScale（裁剪放大），完全展开时 1f（原始大小）
        ivBackground.cropScale = config.bgScale + (1f - config.bgScale) * f

        // 底部栏：跟随下移
        bottomBar?.let {
            it.translationY = it.height * f
        }

        // ActionBar：跟随隐藏
        actionBar?.let {
            it.translationY = -it.height * f
        }

        // 拖拽手柄：二楼完全展开后淡入
        flHandle.alpha = if (f > 0.95f) (f - 0.95f) / 0.05f else 0f

        // 通知外部进度监听器
        onProgressListener?.invoke(f)
    }

    // ════════════════════════════════════════════════════════════════════
    // 内部实现 —— 状态管理
    // ════════════════════════════════════════════════════════════════════

    private fun setState(newState: State) {
        if (state == newState) return
        state = newState

        // 更新返回键拦截状态
        backPressedCallback?.isEnabled = (state == State.OPEN)

        // 遮罩可点击性：只有 OPEN 状态才能点击遮罩关闭
        vMask.isClickable = (state == State.OPEN)
        flHandle.isClickable = (state == State.OPEN)

        onStateChangedListener?.invoke(state)
    }

    // ════════════════════════════════════════════════════════════════════
    // 内部实现 —— ActionBar 动画
    // ════════════════════════════════════════════════════════════════════

    /**
     * ActionBar 隐藏/显示动画
     *
     * 使用 [View.animate]（ViewPropertyAnimator），同一个 View 的连续动画
     * 会自动取消前一个，不会出现动画叠加问题。
     */
    private fun animateActionBar(hide: Boolean, duration: Long = 300) {
        actionBar?.let {
            val targetY = if (hide) -it.height.toFloat() else 0f
            it.animate()
                .translationY(targetY)
                .setDuration(duration)
                .start()
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // 内部实现 —— 触觉反馈
    // ════════════════════════════════════════════════════════════════════

    private fun performDragHaptic() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        performHapticFeedback(type)
    }

    // ════════════════════════════════════════════════════════════════════
    // 内部实现 —— 触摸拦截
    // ════════════════════════════════════════════════════════════════════

    /**
     * 二楼打开或正在动画时，拦截所有触摸事件，防止主内容接收点击。
     *
     * 遮罩（vMask）和手柄（flHandle）自身的点击由各自的 OnClickListener 处理，
     * 此处只拦截穿透到底层主内容的触摸。
     */
    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean {
        // 二楼打开或动画中：拦截所有触摸，让遮罩/手柄处理
        if (state == State.OPEN || state == State.ANIMATING) {
            return true
        }
        return super.onInterceptTouchEvent(ev)
    }

    // ════════════════════════════════════════════════════════════════════
    // 生命周期
    // ════════════════════════════════════════════════════════════════════

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        openAnimator?.cancel()
        closeAnimator?.cancel()
        backPressedCallback?.remove()
        backPressedCallback = null
    }
}
