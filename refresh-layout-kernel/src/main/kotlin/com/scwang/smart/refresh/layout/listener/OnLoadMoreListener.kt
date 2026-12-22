package com.scwang.smart.refresh.layout.listener

import com.scwang.smart.refresh.layout.api.RefreshLayout

/**
 * 上拉加载更多监听器。
 */
fun interface OnLoadMoreListener {
    /** 触发加载更多时回调。 */
    fun onLoadMore(refreshLayout: RefreshLayout)
}
