package com.crayon.droidlab.common.ext.view

import android.annotation.SuppressLint
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.OnMultiListener


fun SmartRefreshLayout.purScrollMode() {
    setEnableRefresh(false)
    setEnableLoadMore(false)
    setEnablePureScrollMode(true)
    setEnableNestedScroll(true)
    setEnableOverScrollDrag(true)
}

fun SmartRefreshLayout.setRefreshListener(listener: (() -> Unit)) {
    setEnableRefresh(true)
    setEnablePureScrollMode(false)
    setOnRefreshListener {
        finishRefresh(5000, false, false)
        listener.invoke()
    }
}

fun SmartRefreshLayout.onRefreshSuccess() {
    finishRefresh(true)
}

fun SmartRefreshLayout.onRefreshFailed() {
    finishRefresh(false)
}

inline fun SmartRefreshLayout.setMultiListener(
    crossinline onHeaderMoving: (header: RefreshHeader?, isDragging: Boolean, percent: Float, offset: Int, headerHeight: Int, maxDragHeight: Int) -> Unit = { _, _, _, _, _, _ -> },
    crossinline onHeaderReleased: (header: RefreshHeader?, headerHeight: Int, maxDragHeight: Int) -> Unit = { _, _, _ -> },
    crossinline onHeaderStartAnimator: (header: RefreshHeader?, headerHeight: Int, maxDragHeight: Int) -> Unit = { _, _, _ -> },
    crossinline onHeaderFinish: (header: RefreshHeader?, success: Boolean) -> Unit = { _, _ -> },
    crossinline onFooterMoving: (footer: RefreshFooter?, isDragging: Boolean, percent: Float, offset: Int, footerHeight: Int, maxDragHeight: Int) -> Unit = { _, _, _, _, _, _ -> },
    crossinline onFooterReleased: (footer: RefreshFooter?, footerHeight: Int, maxDragHeight: Int) -> Unit = { _, _, _ -> },
    crossinline onFooterStartAnimator: (footer: RefreshFooter?, footerHeight: Int, maxDragHeight: Int) -> Unit = { _, _, _ -> },
    crossinline onFooterFinish: (footer: RefreshFooter?, success: Boolean) -> Unit = { _, _ -> },
    crossinline onRefresh: (refreshLayout: RefreshLayout) -> Unit = {},
    crossinline onLoadMore: (refreshLayout: RefreshLayout) -> Unit = {},
    crossinline onStateChanged: (refreshLayout: RefreshLayout, oldState: RefreshState, newState: RefreshState) -> Unit = { _, _, _ -> }
) {
    setOnMultiListener(object : OnMultiListener {
        override fun onHeaderMoving(
            header: RefreshHeader?,
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            headerHeight: Int,
            maxDragHeight: Int
        ) {
            onHeaderMoving.invoke(header, isDragging, percent, offset, headerHeight, maxDragHeight)
        }
        
        override fun onHeaderReleased(
            header: RefreshHeader?,
            headerHeight: Int,
            maxDragHeight: Int
        ) {
            onHeaderReleased.invoke(header, headerHeight, maxDragHeight)
        }
        
        override fun onHeaderStartAnimator(
            header: RefreshHeader?,
            headerHeight: Int,
            maxDragHeight: Int
        ) {
            onHeaderStartAnimator.invoke(header, headerHeight, maxDragHeight)
        }
        
        override fun onHeaderFinish(
            header: RefreshHeader?,
            success: Boolean
        ) {
            onHeaderFinish.invoke(header, success)
        }
        
        override fun onFooterMoving(
            footer: RefreshFooter?,
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            footerHeight: Int,
            maxDragHeight: Int
        ) {
            onFooterMoving.invoke(footer, isDragging, percent, offset, footerHeight, maxDragHeight)
        }
        
        override fun onFooterReleased(
            footer: RefreshFooter?,
            footerHeight: Int,
            maxDragHeight: Int
        ) {
            onFooterReleased.invoke(footer, footerHeight, maxDragHeight)
        }
        
        override fun onFooterStartAnimator(
            footer: RefreshFooter?,
            footerHeight: Int,
            maxDragHeight: Int
        ) {
            onFooterStartAnimator.invoke(footer, footerHeight, maxDragHeight)
        }
        
        override fun onFooterFinish(
            footer: RefreshFooter?,
            success: Boolean
        ) {
            onFooterFinish.invoke(footer, success)
        }
        
        override fun onRefresh(refreshLayout: RefreshLayout) {
            onRefresh.invoke(refreshLayout)
        }
        
        override fun onLoadMore(refreshLayout: RefreshLayout) {
            onLoadMore.invoke(refreshLayout)
        }
        
        @SuppressLint("RestrictedApi")
        override fun onStateChanged(
            refreshLayout: RefreshLayout,
            oldState: RefreshState,
            newState: RefreshState
        ) {
            onStateChanged.invoke(refreshLayout, oldState, newState)
        }
    })
}
