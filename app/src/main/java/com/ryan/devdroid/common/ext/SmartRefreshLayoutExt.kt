package com.ryan.devdroid.common.ext

import com.ryan.wanandroid.common.Config
import com.scwang.smart.refresh.layout.SmartRefreshLayout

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
        finishRefresh(Config.HTTP_TIMEOUT.toInt(), false, false)
        listener.invoke()
    }
}

fun SmartRefreshLayout.onRefreshSuccess() {
    finishRefresh(true)
}

fun SmartRefreshLayout.onRefreshFailed() {
    finishRefresh(false)
}