package com.ryan.wanandroid.utils.ext

import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.api.RefreshLayout
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.listener.OnMultiListener


inline fun SmartRefreshLayout.setMultiListener(
    crossinline onHeaderMoving: (
        header: RefreshHeader, isDragging: Boolean, percent: Float, offset: Int, headerHeight: Int, maxDragHeight: Int
    ) -> Unit = { _, _, _, _, _, _ -> },
    
    crossinline onHeaderReleased: (
        header: RefreshHeader, headerHeight: Int, maxDragHeight: Int
    ) -> Unit = { _, _, _ -> },
    
    crossinline onHeaderStartAnimator: (
        header: RefreshHeader, headerHeight: Int, maxDragHeight: Int
    ) -> Unit = { _, _, _ -> },
    
    crossinline onHeaderFinish: (
        header: RefreshHeader, success: Boolean
    ) -> Unit = { _, _ -> },
    
    crossinline onFooterMoving: (
        footer: RefreshFooter, isDragging: Boolean, percent: Float, offset: Int, footerHeight: Int, maxDragHeight: Int
    ) -> Unit = { _, _, _, _, _, _ -> },
    
    crossinline onFooterReleased: (
        footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int
    ) -> Unit = { _, _, _ -> },
    
    crossinline onFooterStartAnimator: (
        footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int
    ) -> Unit = { _, _, _ -> },
    
    crossinline onFooterFinish: (
        footer: RefreshFooter, success: Boolean
    ) -> Unit = { _, _ -> },
    crossinline onRefresh: (refreshLayout: RefreshLayout) -> Unit = {},
    crossinline onLoadMore: (refreshLayout: RefreshLayout) -> Unit = {},
    
    ) {
    
    setOnMultiListener(object : OnMultiListener {
        
        override fun onHeaderMoving(
            header: RefreshHeader,
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            headerHeight: Int,
            maxDragHeight: Int
        ) {
            onHeaderMoving(header, isDragging, percent, offset, headerHeight, maxDragHeight)
        }
        
        override fun onHeaderReleased(
            header: RefreshHeader, headerHeight: Int, maxDragHeight: Int
        ) {
            onHeaderReleased(header, headerHeight, maxDragHeight)
        }
        
        override fun onHeaderStartAnimator(
            header: RefreshHeader, headerHeight: Int, maxDragHeight: Int
        ) {
            onHeaderStartAnimator(header, headerHeight, maxDragHeight)
        }
        
        override fun onHeaderFinish(header: RefreshHeader, success: Boolean) {
            onHeaderFinish(header, success)
        }
        
        override fun onFooterMoving(
            footer: RefreshFooter,
            isDragging: Boolean,
            percent: Float,
            offset: Int,
            footerHeight: Int,
            maxDragHeight: Int
        ) {
            onFooterMoving(footer, isDragging, percent, offset, footerHeight, maxDragHeight)
        }
        
        override fun onFooterReleased(
            footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int
        ) {
            onFooterReleased(footer, footerHeight, maxDragHeight)
        }
        
        override fun onFooterStartAnimator(
            footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int
        ) {
            onFooterStartAnimator(footer, footerHeight, maxDragHeight)
        }
        
        override fun onFooterFinish(footer: RefreshFooter, success: Boolean) {
            onFooterFinish(footer, success)
        }
        
        override fun onRefresh(p0: RefreshLayout) {
            onRefresh(p0)
        }
        
        override fun onLoadMore(p0: RefreshLayout) {
            onLoadMore(p0)
        }
        
        override fun onStateChanged(
            p0: RefreshLayout, p1: RefreshState, p2: RefreshState
        ) {
        
        }
        
    })
}

/**
 * 设置为纯滚动模式，不触发刷新和加载逻辑，同时开始 嵌套滚动和回弹效果
 *
 */
fun SmartRefreshLayout.pureScrollMode() {
    setEnablePureScrollMode(true)
    setEnableNestedScroll(true)
    setEnableOverScrollDrag(true)
}

fun SmartRefreshLayout.setRefreshListener(onRefresh: () -> Unit) {
    setEnableAutoLoadMore(false)//设置是否监听列表在滚动到底部时触发加载事件（默认true）
    setEnableOverScrollBounce(true)//设置是否启用越界回弹
    setEnableRefresh(true)//是否启用下拉刷新（默认启用）
    setEnableLoadMore(false)//设置是否启用上拉加载更多（默认启用）
    setEnablePureScrollMode(false)//设置是否开启纯滚动模式
    setEnableNestedScroll(true)//设置是会否启用嵌套滚动功能（默认关闭+智能开启）
    setEnableOverScrollDrag(false)//设置是否启用越界拖动（仿苹果效果）
    setOnRefreshListener {
        //当超时5000时，完成刷新，但结果为刷新失败
        it.finishRefresh(5000, false, false)
        onRefresh.invoke()
    }
}

fun SmartRefreshLayout.refreshCompleted(success: Boolean){
    finishRefresh(success)
}