package com.scwang.smart.refresh.layout.constant

/**
 * 刷新布局的生命周期状态枚举。
 *
 * 枚举项的相邻顺序具有语义约定：非二楼的 Header 状态与对应的 Footer 状态成对紧邻排列，
 * 以便 [toFooter] 和 [toHeader] 通过 `ordinal ± 1` 完成对称状态映射。
 */
@Suppress("unused")
enum class RefreshState(
    role: Int,
    dragging: Boolean,
    opening: Boolean,
    finishing: Boolean,
    twoLevel: Boolean,
    releaseToOpening: Boolean,
) {
    /** 初始空闲状态 */
    None(0, false, false, false, false, false),

    /** 下拉开始刷新（未达到触发阈值） */
    PullDownToRefresh(1, true, false, false, false, false),

    /** 上拉开始加载（未达到触发阈值） */
    PullUpToLoad(2, true, false, false, false, false),

    /** 下拉取消（未触发刷新即松手回弹） */
    PullDownCanceled(1, false, false, false, false, false),

    /** 上拉取消（未触发加载即松手回弹） */
    PullUpCanceled(2, false, false, false, false, false),

    /** 释放立即刷新（下拉已超过触发阈值） */
    ReleaseToRefresh(1, true, false, false, false, true),

    /** 释放立即加载（上拉已超过触发阈值） */
    ReleaseToLoad(2, true, false, false, false, true),

    /** 释放进入二楼 */
    ReleaseToTwoLevel(1, true, false, false, true, true),

    /** 二楼已释放，正在展开 */
    TwoLevelReleased(1, false, false, false, true, false),

    /** 刷新已释放，正在回弹至刷新高度 */
    RefreshReleased(1, false, false, false, false, false),

    /** 加载已释放，正在回弹至加载高度 */
    LoadReleased(2, false, false, false, false, false),

    /** 正在刷新中 */
    Refreshing(1, false, true, false, false, false),

    /** 正在加载更多中 */
    Loading(2, false, true, false, false, false),

    /** 二楼已打开 */
    TwoLevel(1, false, true, false, true, false),

    /** 刷新已完成，等待收起动画结束 */
    RefreshFinish(1, false, false, true, false, false),

    /** 加载已完成，等待收起动画结束 */
    LoadFinish(2, false, false, true, false, false),

    /** 二楼正在关闭 */
    TwoLevelFinish(1, false, false, true, true, false);

    /** 是否属于 Header（头部）相关状态 */
    @JvmField val isHeader: Boolean = role == 1

    /** 是否属于 Footer（尾部）相关状态 */
    @JvmField val isFooter: Boolean = role == 2

    /** 是否属于二级刷新（二楼）相关状态：[ReleaseToTwoLevel]、[TwoLevelReleased]、[TwoLevel]、[TwoLevelFinish] */
    @JvmField val isTwoLevel: Boolean = twoLevel

    /** 是否处于拖动过程中：[PullDownToRefresh]、[PullUpToLoad]、[ReleaseToRefresh]、[ReleaseToLoad]、[ReleaseToTwoLevel] */
    @JvmField val isDragging: Boolean = dragging

    /** 是否处于展开运行态：[Refreshing]、[Loading]、[TwoLevel] */
    @JvmField val isOpening: Boolean = opening

    /** 是否处于结束收起态：[RefreshFinish]、[LoadFinish]、[TwoLevelFinish] */
    @JvmField val isFinishing: Boolean = finishing

    /** 松手后是否会立即触发打开：[ReleaseToRefresh]、[ReleaseToLoad]、[ReleaseToTwoLevel] */
    @JvmField val isReleaseToOpening: Boolean = releaseToOpening

    /**
     * 将 Header 状态映射为对应的 Footer 状态（用于 Header 包装为 Footer 时的状态转发）。
     */
    fun toFooter(): RefreshState =
        if (isHeader && !isTwoLevel) entries[ordinal + 1] else this

    /**
     * 将 Footer 状态映射为对应的 Header 状态（用于 Footer 包装为 Header 时的状态转发）。
     */
    fun toHeader(): RefreshState =
        if (isFooter && !isTwoLevel) entries[ordinal - 1] else this
}
