package com.scwang.smart.refresh.layout.listener

import android.view.View

/**
 * 滚动边界判断器，用于自定义内容视图何时到达顶部或底部边界。
 */
interface ScrollBoundaryDecider {
    /**
     * 根据内容视图状态判断是否处于顶部边界、允许触发下拉刷新。
     */
    fun canRefresh(content: View): Boolean

    /**
     * 根据内容视图状态判断是否处于底部边界、允许触发上拉加载。
     */
    fun canLoadMore(content: View): Boolean
}
