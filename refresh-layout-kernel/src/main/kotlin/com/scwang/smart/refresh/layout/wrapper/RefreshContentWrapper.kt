package com.scwang.smart.refresh.layout.wrapper

import android.animation.ValueAnimator
import android.animation.ValueAnimator.AnimatorUpdateListener
import android.graphics.PointF
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.AbsListView
import android.widget.FrameLayout
import android.widget.Space
import androidx.core.view.NestedScrollingChild
import androidx.core.view.NestedScrollingParent
import androidx.viewpager.widget.ViewPager
import androidx.viewpager2.widget.ViewPager2
import com.scwang.smart.refresh.layout.api.RefreshContent
import com.scwang.smart.refresh.layout.api.RefreshKernel
import com.scwang.smart.refresh.layout.kernel.R
import com.scwang.smart.refresh.layout.listener.CoordinatorLayoutListener
import com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider
import com.scwang.smart.refresh.layout.simple.SimpleBoundaryDecider
import com.scwang.smart.refresh.layout.util.DesignUtil
import com.scwang.smart.refresh.layout.util.SmartUtil.Companion.isContentView
import com.scwang.smart.refresh.layout.util.SmartUtil.Companion.isTransformedTouchPointInView
import com.scwang.smart.refresh.layout.util.SmartUtil.Companion.measureViewHeight
import com.scwang.smart.refresh.layout.util.SmartUtil.Companion.scrollListBy
import java.util.LinkedList
import kotlin.math.max
import kotlin.math.min

/**
 * 刷新内容视图的默认包装实现。
 *
 * 职责包括：
 * 1. 自动查找嵌套布局中实际可滚动的子视图，并兼容 `CoordinatorLayout` / `AppBarLayout`；
 * 2. 管理固定头部（`fixedHeader`）、固定底部（`fixedFooter`）及指定局部平移目标的位移；
 * 3. 代理滚动边界判断并在刷新/加载结束后同步滚动列表展示新数据。
 */
@Suppress("WeakerAccess")
open class RefreshContentWrapper(view: View) :
    RefreshContent,
    CoordinatorLayoutListener,
    AnimatorUpdateListener {

    /** 直接挂载在刷新布局下的内容根视图（启用固定头尾时会变为包裹用的 `FrameLayout`） */
    @JvmField protected var mContentView: View = view

    /** 被包裹的原始业务内容视图 */
    @JvmField protected var mOriginalContentView: View = view

    /** 当前命中或查找到的实际可滚动子视图 */
    @JvmField protected var mScrollableView: View = view

    /** 固定在 Header 下方、不随 Footer 上拉而偏移的视图 */
    @JvmField protected var mFixedHeader: View? = null

    /** 固定在 Footer 上方、不随 Header 下拉而偏移的视图 */
    @JvmField protected var mFixedFooter: View? = null

    /** 结束联动滚动动画中上一次的 spinner 数值 */
    @JvmField protected var mLastSpinner: Int = 0

    /** `AppBarLayout` 联动状态：当前是否允许下拉刷新 */
    @JvmField protected var mEnableRefresh: Boolean = true

    /** `AppBarLayout` 联动状态：当前是否允许上拉加载 */
    @JvmField protected var mEnableLoadMore: Boolean = true

    /** 默认滚动边界判断适配器 */
    @JvmField protected var mBoundaryAdapter: SimpleBoundaryDecider = SimpleBoundaryDecider()

    //<editor-fold desc="查找可滚动视图 findScrollableView">

    /**
     * 逐层向下查找真正可滚动的内容子视图，并同步检查是否存在 `CoordinatorLayout`。
     */
    protected open fun findScrollableView(contentParam: View, kernel: RefreshKernel) {
        var content = contentParam
        var scrollableView: View? = null
        val isInEditMode = mContentView.isInEditMode
        // 若找到的是仅作为 NestedScrollingParent 的容器（如 CoordinatorLayout），继续向下挖掘内部真正的可滚动列表
        while (scrollableView == null ||
            (scrollableView is NestedScrollingParent && scrollableView !is NestedScrollingChild)
        ) {
            content = findScrollableViewInternal(content, scrollableView == null)
            if (content === scrollableView) {
                break
            }
            if (!isInEditMode) {
                DesignUtil.checkCoordinatorLayout(content, kernel, this)
            }
            scrollableView = content
        }
        if (scrollableView != null) {
            mScrollableView = scrollableView
        }
    }

    override fun onCoordinatorUpdate(enableRefresh: Boolean, enableLoadMore: Boolean) {
        mEnableRefresh = enableRefresh
        mEnableLoadMore = enableLoadMore
    }

    /**
     * 使用广度优先遍历在视图树中查找首个符合 [isContentView] 的子视图。
     *
     * @param content 搜索起始根节点
     * @param selfAble 是否允许直接返回 [content] 自身
     */
    protected open fun findScrollableViewInternal(content: View, selfAble: Boolean): View {
        var scrollableView: View? = null
        val queue = LinkedList<View>()
        queue.add(content)
        while (queue.isNotEmpty() && scrollableView == null) {
            val candidate = queue.poll()
            if (candidate != null) {
                if ((selfAble || candidate !== content) && isContentView(candidate)) {
                    scrollableView = candidate
                } else if (candidate is ViewGroup) {
                    for (childIndex in 0 until candidate.childCount) {
                        queue.add(candidate.getChildAt(childIndex))
                    }
                }
            }
        }
        return scrollableView ?: content
    }

    /**
     * 按触摸点坐标自顶向下递归查找命中的可滚动子视图（适配 `ViewPager` / `ViewPager2` 等多页容器）。
     */
    protected open fun findScrollableViewByPoint(
        content: View,
        event: PointF?,
        orgScrollableView: View,
    ): View {
        if (content is ViewGroup && event != null) {
            val childOffset = PointF()
            for (childIndex in content.childCount - 1 downTo 0) {
                var child = content.getChildAt(childIndex)
                if (isTransformedTouchPointInView(content, child!!, event.x, event.y, childOffset)) {
                    // ViewPager/ViewPager2 或普通容器需继续深入，定位当前可见页下实际承接滚动的子视图
                    if (child is ViewPager || child is ViewPager2 || !isContentView(child)) {
                        event.offset(childOffset.x, childOffset.y)
                        child = findScrollableViewByPoint(child, event, orgScrollableView)
                        event.offset(-childOffset.x, -childOffset.y)
                    }
                    return child
                }
            }
        }
        return orgScrollableView
    }
    //</editor-fold>

    //<editor-fold desc="RefreshContent 实现">

    override fun getView(): View = mContentView

    override fun getScrollableView(): View = mScrollableView

    override fun moveSpinner(
        spinner: Int,
        headerTranslationViewId: Int,
        footerTranslationViewId: Int,
    ) {
        var translated = false
        if (headerTranslationViewId != View.NO_ID) {
            val headerTranslationView = mOriginalContentView.findViewById<View>(headerTranslationViewId)
            if (headerTranslationView != null) {
                if (spinner > 0) {
                    translated = true
                    headerTranslationView.translationY = spinner.toFloat()
                } else if (headerTranslationView.translationY > 0) {
                    headerTranslationView.translationY = 0f
                }
            }
        }
        if (footerTranslationViewId != View.NO_ID) {
            val footerTranslationView = mOriginalContentView.findViewById<View>(footerTranslationViewId)
            if (footerTranslationView != null) {
                if (spinner < 0) {
                    translated = true
                    footerTranslationView.translationY = spinner.toFloat()
                } else if (footerTranslationView.translationY < 0) {
                    footerTranslationView.translationY = 0f
                }
            }
        }
        // 若已由指定局部视图承接偏移，则原始内容根保持静止；否则平移整个原始内容视图
        mOriginalContentView.translationY = if (!translated) spinner.toFloat() else 0f
        // fixedHeader 仅随下拉（spinner > 0）下移，上拉时固定不动；fixedFooter 反之
        mFixedHeader?.translationY = max(0, spinner).toFloat()
        mFixedFooter?.translationY = min(0, spinner).toFloat()
    }

    override fun canRefresh(): Boolean =
        mEnableRefresh && mBoundaryAdapter.canRefresh(mContentView)

    override fun canLoadMore(): Boolean =
        mEnableLoadMore && mBoundaryAdapter.canLoadMore(mContentView)

    override fun onActionDown(e: MotionEvent) {
        val contentTouchPoint = PointF(e.x, e.y)
        contentTouchPoint.offset(-mContentView.left.toFloat(), -mContentView.top.toFloat())
        if (mScrollableView !== mContentView) {
            // 内容根视图与可滚动视图不同，说明存在多层布局嵌套，按触摸点动态定位当前可滚动子视图
            mScrollableView = findScrollableViewByPoint(mContentView, contentTouchPoint, mScrollableView)
        }
        // 内容根视图本身即为主滚动视图时无需递归命中搜索，置空坐标以节省开销
        mBoundaryAdapter.mActionEvent = if (mScrollableView === mContentView) null else contentTouchPoint
    }

    override fun setUpComponent(kernel: RefreshKernel, fixedHeader: View?, fixedFooter: View?) {
        val contentView = mContentView
        findScrollableView(contentView, kernel)

        if (fixedHeader != null || fixedFooter != null) {
            // 已包裹过相同固定头尾（例如视图 detach 后再次 attach），避免重复嵌套 FrameLayout
            if (mContentView !== mOriginalContentView &&
                mFixedHeader === fixedHeader &&
                mFixedFooter === fixedFooter
            ) {
                return
            }
            mFixedHeader = fixedHeader
            mFixedFooter = fixedFooter
            val frameLayout = FrameLayout(contentView.context)
            val refreshLayout = kernel.getRefreshLayout().getLayout()
            val contentIndex = refreshLayout.indexOfChild(contentView)
            // 在 frameLayout.addView 覆盖 layoutParams 之前先保留原始布局参数
            val originalLayoutParams = contentView.layoutParams
            refreshLayout.removeView(contentView)
            frameLayout.addView(contentView, 0, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            if (originalLayoutParams != null) {
                refreshLayout.addView(frameLayout, contentIndex, originalLayoutParams)
            } else {
                refreshLayout.addView(frameLayout, contentIndex)
            }
            mContentView = frameLayout

            // 将固定头/尾提升至外层 FrameLayout，原位置用等高 Space 占位以保持内容排版不变
            if (fixedHeader != null) {
                fixedHeader.setTag(R.id.srl_tag, "fixed-top")
                val originalParent = fixedHeader.parent as? ViewGroup
                val fixedHeaderLayoutParams = fixedHeader.layoutParams
                if (originalParent != null && fixedHeaderLayoutParams != null) {
                    val headerIndex = originalParent.indexOfChild(fixedHeader)
                    originalParent.removeView(fixedHeader)
                    fixedHeaderLayoutParams.height = measureViewHeight(fixedHeader)
                    originalParent.addView(Space(frameLayout.context), headerIndex, fixedHeaderLayoutParams)
                    // 使用独立的 FrameLayout.LayoutParams，避免与 Space 共用同一实例导致布局参数污染
                    val frameLayoutParams = FrameLayout.LayoutParams(fixedHeaderLayoutParams)
                    frameLayout.addView(fixedHeader, 1, frameLayoutParams)
                }
            }
            if (fixedFooter != null) {
                fixedFooter.setTag(R.id.srl_tag, "fixed-bottom")
                val originalParent = fixedFooter.parent as? ViewGroup
                val fixedFooterLayoutParams = fixedFooter.layoutParams
                if (originalParent != null && fixedFooterLayoutParams != null) {
                    val footerIndex = originalParent.indexOfChild(fixedFooter)
                    originalParent.removeView(fixedFooter)
                    fixedFooterLayoutParams.height = measureViewHeight(fixedFooter)
                    val frameLayoutParams = FrameLayout.LayoutParams(fixedFooterLayoutParams).apply {
                        gravity = Gravity.BOTTOM
                    }
                    originalParent.addView(Space(frameLayout.context), footerIndex, fixedFooterLayoutParams)
                    frameLayout.addView(fixedFooter, 1, frameLayoutParams)
                }
            }
        }
    }

    override fun setScrollBoundaryDecider(boundary: ScrollBoundaryDecider?) {
        if (boundary is SimpleBoundaryDecider) {
            mBoundaryAdapter = boundary
        } else {
            // 若此前通过 SimpleBoundaryDecider 子类（如扩展函数 setScrollBoundary）替换过适配器，
            // 在清空（null）或切换为普通 ScrollBoundaryDecider 时恢复基础适配器，同时保留触点与内容不满一页配置
            if (mBoundaryAdapter.javaClass != SimpleBoundaryDecider::class.java) {
                val previous = mBoundaryAdapter
                mBoundaryAdapter = SimpleBoundaryDecider().apply {
                    mActionEvent = previous.mActionEvent
                    mEnableLoadMoreWhenContentNotFull = previous.mEnableLoadMoreWhenContentNotFull
                }
            }
            mBoundaryAdapter.boundary = boundary
        }
    }

    override fun setEnableLoadMoreWhenContentNotFull(enable: Boolean) {
        mBoundaryAdapter.mEnableLoadMoreWhenContentNotFull = enable
    }

    override fun scrollContentWhenFinished(spinner: Int): AnimatorUpdateListener? {
        if (spinner != 0) {
            // 上拉收起（spinner < 0）且下方有新内容，或下拉收起（spinner > 0）且上方可滚动时，联动滚动展示新数据
            if ((spinner < 0 && mScrollableView.canScrollVertically(1)) ||
                (spinner > 0 && mScrollableView.canScrollVertically(-1))
            ) {
                mLastSpinner = spinner
                return this
            }
        }
        return null
    }

    override fun onAnimationUpdate(animation: ValueAnimator) {
        val currentSpinner = animation.animatedValue as Int
        try {
            val scrollable = mScrollableView
            // 乘以 scaleY 以兼容垂直镜像翻转的列表（如 scaleY = -1 的倒序聊天列表）
            val deltaY = (currentSpinner - mLastSpinner) * scrollable.scaleY
            if (scrollable is AbsListView) {
                scrollListBy(scrollable, deltaY.toInt())
            } else {
                scrollable.scrollBy(0, deltaY.toInt())
            }
        } catch (throwable: Throwable) {
            // 保留异常捕获以兼容部分自定义滚动视图在动画期间的内部状态异常
            Log.w(TAG, "onAnimationUpdate scroll failed", throwable)
        }
        mLastSpinner = currentSpinner
    }
    //</editor-fold>

    private companion object {
        private const val TAG = "RefreshContentWrapper"
    }
}
