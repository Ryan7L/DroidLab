package per.goweii.wanandroid.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.core.view.children
import androidx.core.view.isNotEmpty
import androidx.viewpager2.widget.ViewPager2
import com.youth.banner.Banner
import kotlin.math.abs
import kotlin.math.sign

/**
 * AndroidX 官方 `ViewPager2` 嵌套滑动解决方案（源自官方 `views-widgets-samples` 的 `NestedScrollableHost`），
 * 并在目标解析上兼容了内部包裹子视图的容器：
 * - [ViewPager2]：检查其内部 `RecyclerView`（`getChildAt(0)`）；
 * - [Banner]：检查其内部 `ViewPager2`；
 * - [WebContainer]：检查其内部 [WebView]；
 * - 其余标准可滚动控件（`RecyclerView`、`HorizontalScrollView`、`NestedSwipeLayout` 等）：直接检查自身。
 *
 * 使用方式：将位于外层 [ViewPager2] 内部、且与外层同向滚动的子容器直接包裹在本容器中。
 */
class NestedScrollableHost @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {
    
    private var touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var initialX = 0f
    private var initialY = 0f
    
    private val parentViewPager: ViewPager2?
        get() {
            var v: View? = parent as? View
            while (v != null && v !is ViewPager2) {
                v = v.parent as? View
            }
            return v
        }
    
    private val child: View?
        get() = if (isNotEmpty()) getChildAt(0) else null
    
    private fun canChildScroll(orientation: Int, delta: Float): Boolean {
        val direction = -delta.sign.toInt()
        if (direction == 0) return false
        val target = child?.let(::resolveScrollableTarget) ?: return false
        return when (orientation) {
            ViewPager2.ORIENTATION_HORIZONTAL -> target.canScrollHorizontally(direction)
            ViewPager2.ORIENTATION_VERTICAL -> target.canScrollVertically(direction)
            else -> throw IllegalArgumentException("Unsupported orientation: $orientation")
        }
    }
    
    private fun resolveScrollableTarget(view: View): View = when (view) {
        is ViewPager2 -> view.getChildAt(0) ?: view
        is Banner<*, *> -> view.viewPager2.getChildAt(0) ?: view.viewPager2
        is WebContainer -> findFirstWebView(view) ?: view
        else -> view
    }
    
    private fun findFirstWebView(group: ViewGroup): WebView? {
        for (c in group.children) {
            if (c is WebView) return c
            if (c is ViewGroup) {
                findFirstWebView(c)?.let { return it }
            }
        }
        return null
    }
    
    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        handleInterceptTouchEvent(e)
        return super.onInterceptTouchEvent(e)
    }
    
    private fun handleInterceptTouchEvent(e: MotionEvent) {
        val orientation = parentViewPager?.orientation ?: return
        
        // 子控件双向都不可滚动时，直接交给外层 ViewPager2 处理
        if (!canChildScroll(orientation, -1f) && !canChildScroll(orientation, 1f)) {
            return
        }
        
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                initialX = e.x
                initialY = e.y
                parent.requestDisallowInterceptTouchEvent(true)
            }
            
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - initialX
                val dy = e.y - initialY
                val isVpHorizontal = orientation == ViewPager2.ORIENTATION_HORIZONTAL
                
                // 与官方示例一致：对与外层方向平行的分量加权 0.5，提高方向判定抗误触能力
                val scaledDx = abs(dx) * if (isVpHorizontal) 0.5f else 1f
                val scaledDy = abs(dy) * if (isVpHorizontal) 1f else 0.5f
                
                if (scaledDx > touchSlop || scaledDy > touchSlop) {
                    if (isVpHorizontal == (scaledDy > scaledDx)) {
                        // 手势与外层 ViewPager2 方向垂直（例如水平翻页中上下滑列表），允许父级拦截
                        parent.requestDisallowInterceptTouchEvent(false)
                    } else {
                        // 手势与外层方向一致：子控件还能滚则拦截，已到边界则交还外层 ViewPager2
                        val canScroll = canChildScroll(orientation, if (isVpHorizontal) dx else dy)
                        parent.requestDisallowInterceptTouchEvent(canScroll)
                    }
                }
            }
        }
    }
}
