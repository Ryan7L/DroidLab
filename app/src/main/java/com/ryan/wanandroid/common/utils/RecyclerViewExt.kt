package com.ryan.wanandroid.common.utils


import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * RecyclerView 平滑滚动到顶部
 *
 * 当当前显示位置距离顶部过远时，先“跳转”到一个较近的位置，
 * 再执行 smoothScroll，避免长列表平滑滚动耗时过长
 */
fun RecyclerView.smoothScrollTop() {
    val layoutManager = layoutManager
    if (layoutManager is LinearLayoutManager) {
        val first = layoutManager.findFirstVisibleItemPosition()
        val last = layoutManager.findLastVisibleItemPosition()
        val visibleCount = last - first + 1
        val scrollIndex = visibleCount * 2 - 1
        if (first > scrollIndex) {
            scrollToPosition(scrollIndex)
        }
    }
    smoothScrollToPosition(0)
}

/**
 * 滚动到顶部的回调接口
 */
interface ScrollTop {
    fun scrollTop()
}