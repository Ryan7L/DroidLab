package com.scwang.smart.refresh.layout.observer

import com.scwang.smart.refresh.layout.constant.RefreshState

/**
 * [com.scwang.smart.refresh.layout.SmartRefreshLayout] 的只读状态快照。
 *
 * 在主状态、副状态（如预约延时 `autoRefresh`/`autoLoadMore`）、“没有更多数据”标记、
 * 动画运行状态及启用开关发生变化时生成并去重分发；无订阅者时不会产生对象分配。
 */
data class RefreshSnapshot(
    /** 主状态机当前状态 */
    val state: RefreshState,
    /** 副状态（含延时预约自动刷新/加载前的待启动状态） */
    val viceState: RefreshState,
    /** 是否已标记为“没有更多数据” */
    val hasNoMoreData: Boolean,
    /** 是否存在已预约但尚未进入打开流程的自动刷新或自动加载任务 */
    val isScheduled: Boolean,
    /** 当前是否存在正在执行的回弹属性动画或惯性任务 */
    val hasRunningAnimation: Boolean,
    /** 当前是否可以发起新一轮下拉刷新 */
    val canStartRefresh: Boolean,
    /** 当前是否可以发起新一轮上拉加载 */
    val canStartLoadMore: Boolean,
) {
    /** 主状态是否处于空闲态（与原有 `RefreshLayout.isIdle` 语义一致） */
    val isIdle: Boolean get() = state === RefreshState.None

    /** 是否处于拖动过程中 */
    val isDragging: Boolean get() = state.isDragging

    /** 是否处于展开运行态（刷新中、加载中或二楼展开） */
    val isOpening: Boolean get() = state.isOpening

    /** 是否处于结束回弹阶段 */
    val isFinishing: Boolean get() = state.isFinishing

    /** 是否正在下拉刷新 */
    val isRefreshing: Boolean get() = state === RefreshState.Refreshing

    /** 是否正在上拉加载 */
    val isLoading: Boolean get() = state === RefreshState.Loading

    /** 是否处于下拉刷新或上拉加载运行中 */
    val isBusy: Boolean get() = isRefreshing || isLoading

    /** 是否完全空闲（主副状态均为 None、无待执行预约且无运行中的回弹/惯性动画） */
    val isFullyIdle: Boolean
        get() = state === RefreshState.None &&
            viceState === RefreshState.None &&
            !isScheduled &&
            !hasRunningAnimation
}
