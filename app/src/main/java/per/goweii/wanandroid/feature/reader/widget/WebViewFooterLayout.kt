package per.goweii.wanandroid.feature.reader.widget

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.OverScroller
import androidx.core.view.children
import androidx.core.view.isEmpty
import androidx.core.view.isGone
import kotlin.math.abs

/**
 * 轻量级 WebView + 底部内容（广告 / 推荐 Banner）联动滚动容器：
 * - 第 0 个子 View 为正文容器（占满视口高度，内部包含 WebView），尺寸固定不因底部显隐而重排；
 * - 其余子 View 依次排列在正文下方，初始位于视口之外；
 * - 上滑时优先滚动 WebView，滑到底部后平滑带出底部区域；下滑时优先收回底部区域再交还 WebView 滚动；
 * - 零反射、零第三方依赖，且不拦截横向滑动（代码块横向滚动）与点击/双击手势。
 */
class WebViewFooterLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : ViewGroup(context, attrs, defStyleAttr) {
    
    private val touchSlop: Int
    private val minFlingVelocity: Int
    private val maxFlingVelocity: Int
    private val scroller = OverScroller(context)
    
    private var velocityTracker: VelocityTracker? = null
    private var activePointerId: Int = MotionEvent.INVALID_POINTER_ID
    private var lastTouchX: Float = 0f
    private var lastTouchY: Float = 0f
    private var isDragging: Boolean = false
    private var maxScrollY: Int = 0
    
    init {
        val vc = ViewConfiguration.get(context)
        touchSlop = vc.scaledTouchSlop
        minFlingVelocity = vc.scaledMinimumFlingVelocity
        maxFlingVelocity = vc.scaledMaximumFlingVelocity
    }
    
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val widthSize = MeasureSpec.getSize(widthMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)
        val contentWidth = (widthSize - paddingLeft - paddingRight).coerceAtLeast(0)
        val viewportHeight = (heightSize - paddingTop - paddingBottom).coerceAtLeast(0)
        
        val childWidthSpec = MeasureSpec.makeMeasureSpec(contentWidth, MeasureSpec.EXACTLY)
        val webHeightSpec = MeasureSpec.makeMeasureSpec(viewportHeight, MeasureSpec.EXACTLY)
        val footerHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        
        var footerHeightSum = 0
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            if (child.isGone) continue
            if (index == 0) {
                child.measure(childWidthSpec, webHeightSpec)
            } else {
                child.measure(childWidthSpec, footerHeightSpec)
                footerHeightSum += child.measuredHeight
            }
        }
        maxScrollY = footerHeightSum.coerceAtLeast(0)
        setMeasuredDimension(widthSize, heightSize)
    }
    
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val childLeft = paddingLeft
        val childRight = (right - left - paddingRight).coerceAtLeast(childLeft)
        var currentTop = paddingTop
        
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            if (child.isGone) continue
            val childBottom = currentTop + child.measuredHeight
            child.layout(childLeft, currentTop, childRight, childBottom)
            currentTop = childBottom
        }
        
        if (scrollY > maxScrollY) {
            scrollTo(0, maxScrollY)
        }
    }
    
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (maxScrollY <= 0 || childCount <= 1) return false
        
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!scroller.isFinished) {
                    scroller.abortAnimation()
                }
                activePointerId = event.getPointerId(0)
                lastTouchX = event.x
                lastTouchY = event.y
                isDragging = false
                initOrResetVelocityTracker(event)
            }
            
            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(activePointerId)
                if (pointerIndex < 0) return false
                val x = event.getX(pointerIndex)
                val y = event.getY(pointerIndex)
                val dx = x - lastTouchX
                val dy = y - lastTouchY
                
                if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                    val pullingUp = dy < 0f
                    val pullingDown = dy > 0f
                    val shouldIntercept = when {
                        scrollY > 0 && (pullingDown || (pullingUp && scrollY < maxScrollY)) -> true
                        scrollY == 0 && pullingUp && isWebAtBottom() -> true
                        else -> false
                    }
                    if (shouldIntercept) {
                        isDragging = true
                        lastTouchX = x
                        lastTouchY = y
                        velocityTracker?.addMovement(event)
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    }
                }
            }
            
            MotionEvent.ACTION_POINTER_UP -> {
                onSecondaryPointerUp(event)
            }
            
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                activePointerId = MotionEvent.INVALID_POINTER_ID
                recycleVelocityTracker()
            }
        }
        return false
    }
    
    override fun performClick(): Boolean = super.performClick()
    
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (maxScrollY <= 0 || childCount <= 1) return false
        
        ensureVelocityTracker().addMovement(event)
        
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!scroller.isFinished) {
                    scroller.abortAnimation()
                }
                activePointerId = event.getPointerId(0)
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
            
            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(activePointerId)
                if (pointerIndex < 0) return true
                val y = event.getY(pointerIndex)
                val deltaY = (lastTouchY - y).toInt()
                lastTouchX = event.getX(pointerIndex)
                lastTouchY = y
                
                if (!isDragging && abs(deltaY) > touchSlop) {
                    isDragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                
                if (isDragging && deltaY != 0) {
                    scrollContainerOrWeb(deltaY)
                }
            }
            
            MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                activePointerId = event.getPointerId(index)
                lastTouchX = event.getX(index)
                lastTouchY = event.getY(index)
            }
            
            MotionEvent.ACTION_POINTER_UP -> {
                onSecondaryPointerUp(event)
            }
            
            MotionEvent.ACTION_UP -> {
                if (isDragging) {
                    velocityTracker?.computeCurrentVelocity(1000, maxFlingVelocity.toFloat())
                    val velocityY = velocityTracker?.getYVelocity(activePointerId)?.toInt() ?: 0
                    if (abs(velocityY) >= minFlingVelocity && scrollY in 1 until maxScrollY) {
                        scroller.fling(0, scrollY, 0, -velocityY, 0, 0, 0, maxScrollY)
                        postInvalidateOnAnimation()
                    }
                } else {
                    performClick()
                }
                endDrag()
            }
            
            MotionEvent.ACTION_CANCEL -> {
                endDrag()
            }
        }
        return true
    }
    
    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(0, scroller.currY.coerceIn(0, maxScrollY))
            postInvalidateOnAnimation()
        }
    }
    
    override fun scrollTo(x: Int, y: Int) {
        super.scrollTo(0, y.coerceIn(0, maxScrollY))
    }
    
    override fun canScrollVertically(direction: Int): Boolean {
        if (direction > 0) {
            return scrollY < maxScrollY || !isWebAtBottom()
        }
        if (direction < 0) {
            return scrollY > 0 || (findWebView()?.canScrollVertically(-1) == true)
        }
        return super.canScrollVertically(direction)
    }
    
    override fun onDetachedFromWindow() {
        if (!scroller.isFinished) {
            scroller.abortAnimation()
        }
        recycleVelocityTracker()
        super.onDetachedFromWindow()
    }
    
    private fun scrollContainerOrWeb(deltaY: Int) {
        val currentY = scrollY
        if (deltaY > 0) {
            // 手指上滑：先滚到最大可露出的底部高度
            val targetY = (currentY + deltaY).coerceAtMost(maxScrollY)
            if (targetY != currentY) {
                scrollTo(0, targetY)
            }
        } else {
            // 手指下滑：先收回底部区域；收回到 0 后把剩余位移平滑交还给 WebView 向上滚动
            val consumedByContainer = (-deltaY).coerceAtMost(currentY)
            if (consumedByContainer > 0) {
                scrollTo(0, currentY - consumedByContainer)
            }
            val remainingForWeb = deltaY + consumedByContainer
            if (remainingForWeb < 0) {
                findWebView()?.let { webView ->
                    val targetWebY = (webView.scrollY + remainingForWeb).coerceAtLeast(0)
                    webView.scrollTo(webView.scrollX, targetWebY)
                }
            }
        }
    }
    
    private fun isWebAtBottom(): Boolean {
        val webView = findWebView() ?: return true
        return !webView.canScrollVertically(1)
    }
    
    private fun findWebView(): WebView? {
        if (isEmpty()) return null
        return findWebViewInTree(getChildAt(0))
    }
    
    private fun findWebViewInTree(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) {
            for (child in view.children) {
                findWebViewInTree(child)?.let { return it }
            }
        }
        return null
    }
    
    private fun onSecondaryPointerUp(event: MotionEvent) {
        val pointerIndex = event.actionIndex
        if (event.getPointerId(pointerIndex) == activePointerId) {
            val newIndex = if (pointerIndex == 0) 1 else 0
            if (newIndex < event.pointerCount) {
                activePointerId = event.getPointerId(newIndex)
                lastTouchX = event.getX(newIndex)
                lastTouchY = event.getY(newIndex)
            }
        }
    }
    
    private fun initOrResetVelocityTracker(event: MotionEvent) {
        val tracker = velocityTracker
        if (tracker == null) {
            velocityTracker = VelocityTracker.obtain()
        } else {
            tracker.clear()
        }
        velocityTracker?.addMovement(event)
    }
    
    private fun ensureVelocityTracker(): VelocityTracker =
        velocityTracker ?: VelocityTracker.obtain().also { velocityTracker = it }
    
    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }
    
    private fun endDrag() {
        isDragging = false
        activePointerId = MotionEvent.INVALID_POINTER_ID
        recycleVelocityTracker()
        parent?.requestDisallowInterceptTouchEvent(false)
    }
}
