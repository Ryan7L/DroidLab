package com.scwang.smart.refresh.layout.listener

import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.api.RefreshHeader

/**
 * 多功能监听器，聚合刷新、加载、状态切换及 Header/Footer 拖动与动画生命周期回调。
 */
interface OnMultiListener : OnRefreshLoadMoreListener, OnStateChangedListener {

    /**
     * Header 正在移动（下拉拖动或回弹动画期间持续回调）。
     *
     * @param isDragging `true` 表示手指拖动中，`false` 表示回弹动画中
     * @param percent 下拉比例（`offset / triggerHeight`）
     * @param offset 当前下拉偏移像素值
     * @param headerHeight Header 标准高度（px）
     * @param maxDragHeight Header 允许的最大拖动高度（px）
     */
    fun onHeaderMoving(
        header: RefreshHeader,
        isDragging: Boolean,
        percent: Float,
        offset: Int,
        headerHeight: Int,
        maxDragHeight: Int,
    )

    /**
     * Header 释放触发刷新时回调（高度参数单位均为 px）。
     */
    fun onHeaderReleased(header: RefreshHeader, headerHeight: Int, maxDragHeight: Int)

    /**
     * Header 开始刷新动画时回调（高度参数单位均为 px）。
     */
    fun onHeaderStartAnimator(header: RefreshHeader, headerHeight: Int, maxDragHeight: Int)

    /**
     * Header 结束刷新时回调，[success] 表示本次刷新是否成功。
     */
    fun onHeaderFinish(header: RefreshHeader, success: Boolean)

    /**
     * Footer 正在移动（上拉拖动或回弹动画期间持续回调）。
     *
     * @param isDragging `true` 表示手指拖动中，`false` 表示回弹动画中
     * @param percent 上拉比例（`offset / triggerHeight`）
     * @param offset 当前上拉偏移像素值
     * @param footerHeight Footer 标准高度（px）
     * @param maxDragHeight Footer 允许的最大拖动高度（px）
     */
    fun onFooterMoving(
        footer: RefreshFooter,
        isDragging: Boolean,
        percent: Float,
        offset: Int,
        footerHeight: Int,
        maxDragHeight: Int,
    )

    /**
     * Footer 释放触发加载时回调（高度参数单位均为 px）。
     */
    fun onFooterReleased(footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int)

    /**
     * Footer 开始加载动画时回调（高度参数单位均为 px）。
     */
    fun onFooterStartAnimator(footer: RefreshFooter, footerHeight: Int, maxDragHeight: Int)

    /**
     * Footer 结束加载时回调，[success] 表示本次加载是否成功。
     */
    fun onFooterFinish(footer: RefreshFooter, success: Boolean)
}
