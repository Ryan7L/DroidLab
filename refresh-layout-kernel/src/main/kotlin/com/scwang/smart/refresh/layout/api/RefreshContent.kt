package com.scwang.smart.refresh.layout.api

import android.animation.ValueAnimator.AnimatorUpdateListener
import android.view.MotionEvent
import android.view.View
import com.scwang.smart.refresh.layout.listener.ScrollBoundaryDecider

/**
 * 刷新内容视图包装接口，负责内容偏移、滚动边界检测及列表联动滚动。
 */
interface RefreshContent {

    /**
     * 获取内容根视图。
     */
    fun getView(): View

    /**
     * 获取实际可滚动的子视图（如 `RecyclerView`、`NestedScrollView`、`AbsListView` 等）。
     */
    fun getScrollableView(): View

    /**
     * 记录手指按下时的触摸事件，用于后续嵌套子视图的命中测试与边界判断。
     */
    fun onActionDown(e: MotionEvent)

    /**
     * 关联刷新核心与可选的固定头部/底部视图，并检测内部可滚动组件及 `AppBarLayout`。
     *
     * @param fixedHeader 在 Footer 滚动时保持不移动的固定头部视图，可为 `null`
     * @param fixedFooter 在 Header 滚动时保持不移动的固定底部视图，可为 `null`
     */
    fun setUpComponent(kernel: RefreshKernel, fixedHeader: View?, fixedFooter: View?)

    /**
     * 设置自定义滚动边界判断器；传 `null` 恢复默认判断逻辑。
     */
    fun setScrollBoundaryDecider(boundary: ScrollBoundaryDecider?)

    /**
     * 设置内容不满一页时是否允许触发上拉加载更多。
     */
    fun setEnableLoadMoreWhenContentNotFull(enable: Boolean)

    /**
     * 按偏移量平移内容视图（或指定的局部平移目标视图）。
     *
     * @param spinner 垂直偏移像素（正值向下，负值向上）
     * @param headerTranslationViewId 下拉时指定跟随平移的视图 ID，[View.NO_ID] 表示平移整个内容
     * @param footerTranslationViewId 上拉时指定跟随平移的视图 ID，[View.NO_ID] 表示平移整个内容
     */
    fun moveSpinner(spinner: Int, headerTranslationViewId: Int, footerTranslationViewId: Int)

    /**
     * 判断当前内容是否位于顶部边界、可以触发下拉刷新。
     */
    fun canRefresh(): Boolean

    /**
     * 判断当前内容是否位于底部边界、可以触发上拉加载更多。
     */
    fun canLoadMore(): Boolean

    /**
     * 刷新或加载结束时生成内容同步滚动的动画监听器，用于平滑展示新加载的数据。
     *
     * @param spinner 当前偏移量（px）
     * @return 若需要同步滚动则返回 [AnimatorUpdateListener]，否则返回 `null`
     */
    fun scrollContentWhenFinished(spinner: Int): AnimatorUpdateListener?
}
