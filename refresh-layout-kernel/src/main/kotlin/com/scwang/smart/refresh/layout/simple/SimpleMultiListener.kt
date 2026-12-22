package com.scwang.smart.refresh.layout.simple

import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.OnMultiListener

/**
 * [OnMultiListener] 的空实现适配器，子类按需覆写关心的回调即可。
 */
open class SimpleMultiListener : OnMultiListener {

    override fun onHeaderMoving(
        header: RefreshHeader,
        isDragging: Boolean,
        percent: Float,
        offset: Int,
        headerHeight: Int,
        maxDragHeight: Int,
    ) {}

    override fun onHeaderReleased(header: RefreshHeader, headerHeight: Int, maxDragHeight: Int) {}

    override fun onHeaderStartAnimator(header: RefreshHeader, headerHeight: Int, maxDragHeight: Int) {}

    override fun onHeaderFinish(header: RefreshHeader, success: Boolean) {}

    override fun onFooterMoving(
        footer: RefreshFooter,
        isDragging: Boolean,
        percent: Float,
        offset: Int,
        footerHeight: Int,
        maxDragHeight: Int,
    ) {}

    override fun onFooterReleased(footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int) {}

    override fun onFooterStartAnimator(footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int) {}

    override fun onFooterFinish(footer: RefreshFooter, success: Boolean) {}

    override fun onRefresh(refreshLayout: RefreshLayout) {}

    override fun onLoadMore(refreshLayout: RefreshLayout) {}

    override fun onStateChanged(
        refreshLayout: RefreshLayout,
        oldState: RefreshState,
        newState: RefreshState,
    ) {}
}
