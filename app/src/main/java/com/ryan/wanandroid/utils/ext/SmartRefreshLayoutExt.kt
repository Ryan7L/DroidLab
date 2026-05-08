package com.ryan.wanandroid.utils.ext

import com.ryan.wanandroid.widget.refresh.LoadMoreFooter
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

fun RefreshLayout.setRefreshListener(onRefresh:()-> Unit){
    setEnableRefresh(true)
    setOnRefreshListener {
        it.finishRefresh(5000,false,false)
        onRefresh.invoke()
    }
}
fun RefreshLayout.setLoadMoreListener(onLoadMore:()-> Unit){
    setEnableLoadMore(true)
    setOnLoadMoreListener {
        it.finishLoadMore(5000,false,false)
        onLoadMore.invoke()
    }
}
fun RefreshLayout.refreshCompleted(success: Boolean) {
    finishRefresh(success)
}

fun RefreshLayout.loadMoreCompleted(success: Boolean,noMoreData: Boolean = false){
    if (success && noMoreData){
       finishLoadMoreWithNoMoreData()
    }else{
        finishLoadMore(success)
    }
}