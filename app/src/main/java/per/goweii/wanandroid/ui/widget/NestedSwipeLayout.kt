package per.goweii.wanandroid.ui.widget

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ScrollingView
import androidx.customview.widget.ViewDragHelper
import per.goweii.wanandroid.ui.motion.UiMotion
import kotlin.math.abs
import kotlin.math.max

/**
 * 轻量双子视图侧滑菜单容器（替代 `com.daimajia.swipelayout`）。
 *
 * 子视图约定（与原 XML 顺序保持一致）：
 * - Child 0：底层操作区（`lay_down` 固定在右侧/左侧，高度自动对齐前景内容高度）
 * - Child 1：前景内容区（可水平拖拽露出底层操作区）
 *
 * 关键特性：
 * - 先测量前景内容再按前景实测高度 `EXACTLY` 测量操作区，保留前景 `layout_margin` 且不覆盖行间距；
 * - 严格按方向过滤水平手势，关闭状态下向右滑绝不拦截 `ViewPager` / `SwipeBack`；
 * - 展开状态下点击前景内容区自动拦截并收起菜单，不误触前景点击事件；
 * - 正确实现 [ScrollingView] 与标准 `canScrollHorizontally` 方向符号约定；
 * - 支持 [SwipeGroup] 在拖拽开始瞬间自动关闭其余已打开行，复用时 `close(smooth = false)` 安全中断残留动画。
 */
class NestedSwipeLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : ViewGroup(context, attrs, defStyleAttr), ScrollingView {

    enum class RevealEdge { LEFT, RIGHT }

    enum class State { CLOSED, DRAGGING, OPEN }

    fun interface OnStateChangedListener {
        fun onStateChanged(layout: NestedSwipeLayout, state: State)
    }

    var revealEdge: RevealEdge = RevealEdge.RIGHT
        set(value) {
            if (field != value) {
                field = value
                close(smooth = false)
                requestLayout()
            }
        }

    var isSwipeEnabled: Boolean = true

    /** 露出比例超过该阈值后松手自动完全展开。 */
    var openThreshold: Float = 0.4f
        set(value) {
            field = value.coerceIn(0f, 1f)
        }

    var onStateChangedListener: OnStateChangedListener? = null

    var swipeGroup: SwipeGroup? = null
        set(value) {
            if (field === value) return
            field?.unregister(this)
            field = value
            if (isAttachedToWindow) {
                field?.register(this)
            }
        }

    val state: State
        get() = currentState

    val isOpen: Boolean
        get() = currentState == State.OPEN

    private var currentState: State = State.CLOSED
    private var actionView: View? = null
    private var contentView: View? = null
    private var actionWidth: Int = 0
    private var contentLeft: Int = 0
    private var initialDownX: Float = 0f
    private var initialDownY: Float = 0f
    private var draggingHorizontally: Boolean = false
    private var tapOnContentWhileOpen: Boolean = false

    private val minFlingVelocity: Float = context.resources.displayMetrics.density * 400f

    private val dragCallback = object : ViewDragHelper.Callback() {
        override fun tryCaptureView(child: View, pointerId: Int): Boolean {
            return isSwipeEnabled && child === contentView && actionWidth > 0
        }

        override fun getViewHorizontalDragRange(child: View): Int {
            return if (child === contentView) actionWidth else 0
        }

        override fun clampViewPositionHorizontal(child: View, left: Int, dx: Int): Int {
            val closed = closedLeft()
            return if (revealEdge == RevealEdge.RIGHT) {
                left.coerceIn(closed - actionWidth, closed)
            } else {
                left.coerceIn(closed, closed + actionWidth)
            }
        }

        override fun clampViewPositionVertical(child: View, top: Int, dy: Int): Int = child.top

        override fun onViewCaptured(capturedChild: View, activePointerId: Int) {
            parent?.requestDisallowInterceptTouchEvent(true)
            swipeGroup?.onOpening(this@NestedSwipeLayout)
            updateState(State.DRAGGING)
        }

        override fun onViewPositionChanged(
            changedView: View,
            left: Int,
            top: Int,
            dx: Int,
            dy: Int,
        ) {
            contentLeft = left
            invalidate()
        }

        override fun onViewReleased(releasedChild: View, xvel: Float, yvel: Float) {
            val shouldOpen = if (abs(xvel) > minFlingVelocity) {
                if (revealEdge == RevealEdge.RIGHT) xvel < 0f else xvel > 0f
            } else {
                exposedWidth() >= actionWidth * openThreshold
            }
            settleTo(if (shouldOpen) openLeft() else closedLeft())
        }

        override fun onViewDragStateChanged(state: Int) {
            when (state) {
                ViewDragHelper.STATE_IDLE -> {
                    val open = contentLeft == openLeft() && actionWidth > 0
                    updateState(if (open) State.OPEN else State.CLOSED)
                }

                ViewDragHelper.STATE_DRAGGING -> {
                    swipeGroup?.onOpening(this@NestedSwipeLayout)
                    updateState(State.DRAGGING)
                }
            }
        }
    }

    private val motion by lazy { UiMotion(context) }
    private val dragHelper: ViewDragHelper = ViewDragHelper.create(this, 1f, dragCallback)

    init {
        clipChildren = true
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        require(childCount == 2) {
            "NestedSwipeLayout requires exactly 2 children: action view first, content view second."
        }
        actionView = getChildAt(0)
        contentView = getChildAt(1)
    }

    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        check(childCount <= 2) {
            "NestedSwipeLayout supports exactly 2 children: action view first, content view second."
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        check(childCount == 2) {
            "NestedSwipeLayout requires exactly 2 children: action view first, content view second."
        }
        val action = getChildAt(0)
        val content = getChildAt(1)
        actionView = action
        contentView = content

        // 1. 先测量前景内容，确保父容器高度与前景 margin 准确计算
        measureChildWithMargins(content, widthMeasureSpec, 0, heightMeasureSpec, 0)
        val contentLp = content.layoutParams as MarginLayoutParams
        val contentFullWidth = content.measuredWidth + contentLp.leftMargin + contentLp.rightMargin
        val contentFullHeight = content.measuredHeight + contentLp.topMargin + contentLp.bottomMargin

        val desiredWidth = max(suggestedMinimumWidth, contentFullWidth + paddingLeft + paddingRight)
        val desiredHeight = max(suggestedMinimumHeight, contentFullHeight + paddingTop + paddingBottom)
        val finalWidth = resolveSize(desiredWidth, widthMeasureSpec)
        val finalHeight = resolveSize(desiredHeight, heightMeasureSpec)
        setMeasuredDimension(finalWidth, finalHeight)

        // 2. 按前景实测高度 EXACTLY 测量底层操作区，使操作按钮高度与前景卡片对齐且不侵占行间距 margin
        val availableWidth = (finalWidth - paddingLeft - paddingRight).coerceAtLeast(0)
        val actionLp = action.layoutParams as MarginLayoutParams
        val actionWidthSpec = getChildMeasureSpec(
            MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST),
            actionLp.leftMargin + actionLp.rightMargin,
            actionLp.width,
        )
        val actionTargetHeight = (content.measuredHeight - actionLp.topMargin - actionLp.bottomMargin)
            .coerceAtLeast(0)
        val actionHeightSpec = MeasureSpec.makeMeasureSpec(actionTargetHeight, MeasureSpec.EXACTLY)
        action.measure(actionWidthSpec, actionHeightSpec)

        actionWidth = action.measuredWidth.coerceIn(0, availableWidth)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val action = getChildAt(0)
        val content = getChildAt(1)
        val actionLp = action.layoutParams as MarginLayoutParams
        val contentLp = content.layoutParams as MarginLayoutParams

        val contentTop = paddingTop + contentLp.topMargin
        val contentWidth = content.measuredWidth
        val contentHeight = content.measuredHeight
        val closed = closedLeft()

        val actionTop = contentTop + actionLp.topMargin
        val actionLeft = if (revealEdge == RevealEdge.RIGHT) {
            closed + contentWidth - actionWidth - actionLp.rightMargin
        } else {
            closed + actionLp.leftMargin
        }
        action.layout(
            actionLeft,
            actionTop,
            actionLeft + actionWidth,
            actionTop + action.measuredHeight,
        )

        val targetLeft = when {
            currentState == State.OPEN -> openLeft()
            dragHelper.viewDragState != ViewDragHelper.STATE_IDLE -> {
                if (revealEdge == RevealEdge.RIGHT) {
                    contentLeft.coerceIn(closed - actionWidth, closed)
                } else {
                    contentLeft.coerceIn(closed, closed + actionWidth)
                }
            }

            else -> closed
        }
        contentLeft = targetLeft
        content.layout(
            targetLeft,
            contentTop,
            targetLeft + contentWidth,
            contentTop + contentHeight,
        )
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (!isSwipeEnabled || actionWidth <= 0) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                initialDownX = event.x
                initialDownY = event.y
                draggingHorizontally = false
                tapOnContentWhileOpen = isOpen && isPointInsideContent(event.x, event.y)
                dragHelper.shouldInterceptTouchEvent(event)
                // 展开状态下点击前景内容区：直接拦截，松手时收起菜单而不触发前景点击事件
                return tapOnContentWhileOpen
            }

            MotionEvent.ACTION_MOVE -> {
                val signedDx = event.x - initialDownX
                val absDx = abs(signedDx)
                val absDy = abs(event.y - initialDownY)
                if (absDx > dragHelper.touchSlop && absDx > absDy) {
                    if (canStartHorizontalDrag(signedDx)) {
                        draggingHorizontally = true
                        tapOnContentWhileOpen = false
                        parent?.requestDisallowInterceptTouchEvent(true)
                        swipeGroup?.onOpening(this)
                        val helperIntercepts = dragHelper.shouldInterceptTouchEvent(event)
                        if (!helperIntercepts) {
                            contentView?.let { content ->
                                val pointerId = event.getPointerId(0)
                                dragHelper.captureChildView(content, pointerId)
                            }
                        }
                        return true
                    } else {
                        // 关闭态下反向滑动（如右滑返回/ViewPager 切 Tab）：放行给父容器
                        return false
                    }
                }
                if (absDy > dragHelper.touchSlop && absDy > absDx) {
                    return false
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                draggingHorizontally = false
                tapOnContentWhileOpen = false
                dragHelper.cancel()
                return false
            }
        }

        return dragHelper.shouldInterceptTouchEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isSwipeEnabled || actionWidth <= 0) return super.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val signedDx = event.x - initialDownX
                val absDx = abs(signedDx)
                val absDy = abs(event.y - initialDownY)
                if (absDx > dragHelper.touchSlop && absDx > absDy) {
                    tapOnContentWhileOpen = false
                    draggingHorizontally = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }

            MotionEvent.ACTION_UP -> {
                if (tapOnContentWhileOpen && !draggingHorizontally) {
                    tapOnContentWhileOpen = false
                    dragHelper.cancel()
                    close(smooth = true)
                    return true
                }
                tapOnContentWhileOpen = false
                draggingHorizontally = false
            }

            MotionEvent.ACTION_CANCEL -> {
                tapOnContentWhileOpen = false
                draggingHorizontally = false
            }
        }

        dragHelper.processTouchEvent(event)
        return true
    }

    override fun computeScroll() {
        if (dragHelper.continueSettling(true)) {
            postInvalidateOnAnimation()
        }
    }

    /**
     * 遵循 Android 标准方向约定：
     * - `direction > 0` 表示手指左滑（内容向左滚、露出右侧）
     * - `direction < 0` 表示手指右滑（内容向右滚、露出左侧）
     */
    override fun canScrollHorizontally(direction: Int): Boolean {
        return canScrollHorizontally(
            revealEdge = revealEdge,
            isSwipeEnabled = isSwipeEnabled,
            actionWidth = actionWidth,
            exposedWidth = exposedWidth(),
            direction = direction,
        )
    }

    override fun canScrollVertically(direction: Int): Boolean = false

    override fun computeHorizontalScrollRange(): Int = width + actionWidth

    override fun computeHorizontalScrollOffset(): Int {
        val exposed = exposedWidth()
        return if (revealEdge == RevealEdge.RIGHT) exposed else -exposed
    }

    override fun computeHorizontalScrollExtent(): Int = width

    override fun computeVerticalScrollRange(): Int = height

    override fun computeVerticalScrollOffset(): Int = 0

    override fun computeVerticalScrollExtent(): Int = height

    fun open(smooth: Boolean = true) {
        if (!isSwipeEnabled || actionWidth <= 0) return
        swipeGroup?.onOpening(this)
        moveTo(openLeft(), smooth)
    }

    fun close(smooth: Boolean = true) {
        moveTo(closedLeft(), smooth)
    }

    fun toggle(smooth: Boolean = true) {
        if (isOpen) close(smooth) else open(smooth)
    }

    private fun moveTo(targetLeft: Int, smooth: Boolean) {
        val content = contentView ?: run {
            currentState = State.CLOSED
            return
        }
        if (smooth && isAttachedToWindow && motion.enabled && dragHelper.smoothSlideViewTo(content, targetLeft, content.top)) {
            updateState(State.DRAGGING)
            postInvalidateOnAnimation()
        } else {
            // 强制无动画定位前必须中止残留 settling 动画，防止 RecyclerView 复用时被拉回旧位置
            dragHelper.abort()
            val dx = targetLeft - content.left
            if (dx != 0) {
                content.offsetLeftAndRight(dx)
            }
            contentLeft = targetLeft
            val isNowOpen = targetLeft == openLeft() && actionWidth > 0
            updateState(if (isNowOpen) State.OPEN else State.CLOSED)
            invalidate()
        }
    }

    private fun settleTo(targetLeft: Int) {
        val content = contentView ?: return
        if (!motion.enabled) {
            moveTo(targetLeft, smooth = false)
            return
        }
        if (dragHelper.settleCapturedViewAt(targetLeft, content.top)) {
            postInvalidateOnAnimation()
        } else {
            contentLeft = targetLeft
            val isNowOpen = targetLeft == openLeft() && actionWidth > 0
            updateState(if (isNowOpen) State.OPEN else State.CLOSED)
        }
    }

    internal fun canStartHorizontalDrag(signedDx: Float): Boolean {
        return canStartHorizontalDrag(
            revealEdge = revealEdge,
            actionWidth = actionWidth,
            exposedWidth = exposedWidth(),
            signedDx = signedDx,
        )
    }

    private fun isPointInsideContent(x: Float, y: Float): Boolean {
        val content = contentView ?: return false
        return x >= content.left && x <= content.right && y >= content.top && y <= content.bottom
    }

    private fun closedLeft(): Int {
        val contentLp = contentView?.layoutParams as? MarginLayoutParams
        return paddingLeft + (contentLp?.leftMargin ?: 0)
    }

    private fun openLeft(): Int {
        val closed = closedLeft()
        return if (revealEdge == RevealEdge.RIGHT) {
            closed - actionWidth
        } else {
            closed + actionWidth
        }
    }

    private fun exposedWidth(): Int {
        return abs(contentLeft - closedLeft()).coerceAtMost(actionWidth)
    }

    private fun updateState(newState: State) {
        if (currentState == newState) return
        currentState = newState
        if (newState == State.OPEN) {
            swipeGroup?.onOpening(this)
        }
        onStateChangedListener?.onStateChanged(this, newState)
    }

    override fun generateDefaultLayoutParams(): LayoutParams {
        return MarginLayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
    }

    override fun generateLayoutParams(attrs: AttributeSet): LayoutParams {
        return MarginLayoutParams(context, attrs)
    }

    override fun generateLayoutParams(p: LayoutParams): LayoutParams {
        return MarginLayoutParams(p)
    }

    override fun checkLayoutParams(p: LayoutParams): Boolean = p is MarginLayoutParams

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        swipeGroup?.register(this)
    }

    override fun onDetachedFromWindow() {
        dragHelper.abort()
        swipeGroup?.unregister(this)
        super.onDetachedFromWindow()
    }

    companion object {
        internal fun canScrollHorizontally(
            revealEdge: RevealEdge,
            isSwipeEnabled: Boolean,
            actionWidth: Int,
            exposedWidth: Int,
            direction: Int,
        ): Boolean {
            if (!isSwipeEnabled || actionWidth <= 0 || direction == 0) return false
            return if (revealEdge == RevealEdge.RIGHT) {
                if (direction > 0) exposedWidth < actionWidth else exposedWidth > 0
            } else {
                if (direction < 0) exposedWidth < actionWidth else exposedWidth > 0
            }
        }

        internal fun canStartHorizontalDrag(
            revealEdge: RevealEdge,
            actionWidth: Int,
            exposedWidth: Int,
            signedDx: Float,
        ): Boolean {
            if (signedDx == 0f || actionWidth <= 0) return false
            return if (revealEdge == RevealEdge.RIGHT) {
                if (signedDx < 0f) exposedWidth < actionWidth else exposedWidth > 0
            } else {
                if (signedDx > 0f) exposedWidth < actionWidth else exposedWidth > 0
            }
        }
    }
}
