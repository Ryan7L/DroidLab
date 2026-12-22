package com.scwang.smart.refresh.layout.listener

/**
 * `CoordinatorLayout` / `AppBarLayout` 折叠偏移状态回调，
 * 用于通知刷新布局当前是否允许触发下拉刷新或上拉加载。
 */
fun interface CoordinatorLayoutListener {
    /**
     * 当 `AppBarLayout` 垂直偏移发生变化时回调。
     *
     * @param enableRefresh 是否已完全展开（允许下拉刷新）
     * @param enableLoadMore 是否已完全折叠（允许上拉加载）
     */
    fun onCoordinatorUpdate(enableRefresh: Boolean, enableLoadMore: Boolean)
}
