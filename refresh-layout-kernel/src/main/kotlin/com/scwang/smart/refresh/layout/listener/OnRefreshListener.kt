package com.scwang.smart.refresh.layout.listener

import com.scwang.smart.refresh.layout.api.RefreshLayout

/**
 * 下拉刷新监听器。
 */
fun interface OnRefreshListener {
    /** 触发下拉刷新时回调。 */
    fun onRefresh(refreshLayout: RefreshLayout)
}
