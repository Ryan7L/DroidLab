package per.goweii.wanandroid.ui.widget

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.customview.widget.ViewDragHelper
import kotlin.math.abs

/**
 * 上下双屏联动推拉容器（用于「关于作者」信息页 ↔ 赞赏码页切换，
 * 复刻原 `SwipeLayout(drag_edge="bottom", show_mode="pull_out")` 效果）。
 *
 * 子视图约定（与 `activity_about_author.xml` 现有顺序一致）：
 * - Child 0：底部二屏（赞赏页），默认位于主屏正下方；
 * - Child 1：默认主屏（作者信息页），上拉时与二屏同步向上平移。
 *
 * 水平滑动手势不做拦截，完整保留 `SwipeBack` 右滑返回体验。
 */
class VerticalTwoPageLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : ViewGroup(context, attrs, defStyleAttr) {

    enum class Page { PRIMARY, SECONDARY }

    var currentPage: Page = Page.PRIMARY
        private set

    val isSecondPageOpen: Boolean
        get() = currentPage == Page.SECONDARY

    private var secondaryView: View? = null
    private var primaryView: View? = null
    private var primaryTop: Int = 0
    private var initialDownX: Float = 0f
    private var initialDownY: Float = 0f

    private val minFlingVelocity: Float = context.resources.displayMetrics.density * 400f

    private val dragCallback = object : ViewDragHelper.Callback() {
        override fun tryCaptureView(child: View, pointerId: Int): Boolean {
            return (height > 0) && (child === primaryView || child === secondaryView)
        }

        override fun getViewVerticalDragRange(child: View): Int = height

        override fun clampViewPositionHorizontal(child: View, left: Int, dx: Int): Int = child.left

        override fun clampViewPositionVertical(child: View, top: Int, dy: Int): Int {
            return if (child === primaryView) {
                top.coerceIn(-height, 0)
            } else {
                top.coerceIn(0, height)
            }
        }

        override fun onViewPositionChanged(
            changedView: View,
            left: Int,
            top: Int,
            dx: Int,
            dy: Int,
        ) {
            val primary = primaryView ?: return
            val secondary = secondaryView ?: return
            if (changedView === primary) {
                primaryTop = top
                val targetSecondaryTop = top + height
                val delta = targetSecondaryTop - secondary.top
                if (delta != 0) secondary.offsetTopAndBottom(delta)
            } else {
                val targetPrimaryTop = top - height
                primaryTop = targetPrimaryTop
                val delta = targetPrimaryTop - primary.top
                if (delta != 0) primary.offsetTopAndBottom(delta)
            }
            invalidate()
        }

        override fun onViewReleased(releasedChild: View, xvel: Float, yvel: Float) {
            val openSecondary = if (abs(yvel) > minFlingVelocity) {
                yvel < 0f
            } else {
                abs(primaryTop) >= height * 0.35f
            }
            val targetTop = if (releasedChild === primaryView) {
                if (openSecondary) -height else 0
            } else {
                if (openSecondary) 0 else height
            }
            if (dragHelper.settleCapturedViewAt(releasedChild.left, targetTop)) {
                postInvalidateOnAnimation()
            } else {
                currentPage = if (openSecondary) Page.SECONDARY else Page.PRIMARY
            }
        }

        override fun onViewDragStateChanged(state: Int) {
            if (state == ViewDragHelper.STATE_IDLE && height > 0) {
                currentPage = if (abs(primaryTop) >= height / 2) Page.SECONDARY else Page.PRIMARY
            }
        }
    }

    private val dragHelper: ViewDragHelper = ViewDragHelper.create(this, 1f, dragCallback)

    override fun onFinishInflate() {
        super.onFinishInflate()
        require(childCount == 2) {
            "VerticalTwoPageLayout requires exactly 2 children: secondary page first, primary page second."
        }
        secondaryView = getChildAt(0)
        primaryView = getChildAt(1)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        check(childCount == 2) {
            "VerticalTwoPageLayout requires exactly 2 children."
        }
        secondaryView = getChildAt(0)
        primaryView = getChildAt(1)

        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)

        val childW = MeasureSpec.makeMeasureSpec(
            (width - paddingLeft - paddingRight).coerceAtLeast(0),
            MeasureSpec.EXACTLY,
        )
        val childH = MeasureSpec.makeMeasureSpec(
            (height - paddingTop - paddingBottom).coerceAtLeast(0),
            MeasureSpec.EXACTLY,
        )
        secondaryView?.measure(childW, childH)
        primaryView?.measure(childW, childH)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val primary = primaryView ?: return
        val secondary = secondaryView ?: return
        val pageHeight = (height - paddingTop - paddingBottom).coerceAtLeast(0)
        val pageWidth = (width - paddingLeft - paddingRight).coerceAtLeast(0)

        val targetPrimaryTop = when {
            dragHelper.viewDragState != ViewDragHelper.STATE_IDLE -> primaryTop.coerceIn(-pageHeight, 0)
            currentPage == Page.SECONDARY -> -pageHeight
            else -> 0
        }
        primaryTop = targetPrimaryTop
        val contentLeft = paddingLeft
        val baseTop = paddingTop + targetPrimaryTop

        primary.layout(contentLeft, baseTop, contentLeft + pageWidth, baseTop + pageHeight)
        secondary.layout(
            contentLeft,
            baseTop + pageHeight,
            contentLeft + pageWidth,
            baseTop + pageHeight * 2,
        )
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (height <= 0) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                initialDownX = event.x
                initialDownY = event.y
                dragHelper.shouldInterceptTouchEvent(event)
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                val signedDy = event.y - initialDownY
                val absDx = abs(event.x - initialDownX)
                val absDy = abs(signedDy)
                if (absDx > dragHelper.touchSlop && absDx > absDy) {
                    // 水平滑动放行给外层 SwipeBack
                    return false
                }
                if (absDy > dragHelper.touchSlop && absDy > absDx) {
                    val canDrag = if (currentPage == Page.PRIMARY) signedDy < 0f else signedDy > 0f
                    if (canDrag) {
                        parent?.requestDisallowInterceptTouchEvent(true)
                        val helperIntercepts = dragHelper.shouldInterceptTouchEvent(event)
                        if (!helperIntercepts) {
                            val target = if (currentPage == Page.PRIMARY) primaryView else secondaryView
                            target?.let { dragHelper.captureChildView(it, event.getPointerId(0)) }
                        }
                        return true
                    }
                    return false
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragHelper.cancel()
                return false
            }
        }
        return dragHelper.shouldInterceptTouchEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (height <= 0) return super.onTouchEvent(event)
        dragHelper.processTouchEvent(event)
        return true
    }

    override fun computeScroll() {
        if (dragHelper.continueSettling(true)) {
            postInvalidateOnAnimation()
        }
    }

    override fun canScrollVertically(direction: Int): Boolean {
        if (height <= 0 || direction == 0) return false
        return if (direction > 0) {
            abs(primaryTop) < height
        } else {
            primaryTop < 0
        }
    }

    fun openSecondPage(smooth: Boolean = true) {
        moveToPage(Page.SECONDARY, smooth)
    }

    fun closeSecondPage(smooth: Boolean = true) {
        moveToPage(Page.PRIMARY, smooth)
    }

    private fun moveToPage(page: Page, smooth: Boolean) {
        currentPage = page
        val primary = primaryView ?: return
        val secondary = secondaryView ?: return
        val pageHeight = (height - paddingTop - paddingBottom).coerceAtLeast(0)
        if (pageHeight <= 0) {
            requestLayout()
            return
        }
        val targetTop = if (page == Page.SECONDARY) -pageHeight else 0
        if (smooth && isAttachedToWindow && dragHelper.smoothSlideViewTo(primary, primary.left, paddingTop + targetTop)) {
            postInvalidateOnAnimation()
        } else {
            dragHelper.abort()
            primaryTop = targetTop
            val baseTop = paddingTop + targetTop
            primary.offsetTopAndBottom(baseTop - primary.top)
            secondary.offsetTopAndBottom((baseTop + pageHeight) - secondary.top)
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        dragHelper.abort()
        super.onDetachedFromWindow()
    }
}
