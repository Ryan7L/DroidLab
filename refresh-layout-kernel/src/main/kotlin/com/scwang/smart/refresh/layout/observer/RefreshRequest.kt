package com.scwang.smart.refresh.layout.observer

import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.ext.finishByPage

/**
 * 绑定单轮业务请求的轮次安全凭证。
 *
 * 由 [SmartRefreshLayout] 在真实业务分发点（进入 `Refreshing`、直接进入 `Loading` 或自动加载延时到期）
 * 统一创建，仅在非 `animationOnly` 场景下派发。内部捕获当次挂载代数、方向与业务轮次序号：
 * - 仅允许有效收尾一次，重复调用 [finish] 或 [cancel] 直接返回 `false`；
 * - 若网络结果晚于新一轮请求到达、布局已脱离窗口或本轮已提前结束，调用 [finish] / [cancel]
 *   会被安全忽略，不会误关新一轮业务或污染 `noMoreData` 状态。
 */
class RefreshRequest internal constructor(
    /** 关联的刷新布局实例 */
    val layout: SmartRefreshLayout,
    /** 本次业务请求方向（刷新或加载更多） */
    val direction: RefreshDirection,
    /** 创建请求时捕获的窗口挂载代数，脱离重挂载后自动使旧请求失效 */
    internal val detachGeneration: Long,
    /** 创建请求时捕获的单方向递增业务轮次 ID，用于拦截跨轮次迟到回调 */
    internal val roundId: Long,
) {
    /** 本凭证是否已执行过收尾，保证同一凭证至多生效一次 */
    private var completed: Boolean = false

    /** 是否为下拉刷新请求 */
    val isRefresh: Boolean get() = direction === RefreshDirection.REFRESH

    /** 是否为上拉加载更多请求 */
    val isLoadMore: Boolean get() = direction === RefreshDirection.LOAD_MORE

    /** 本次请求对应的轮次当前是否仍有效且尚未收尾 */
    val isValid: Boolean
        get() = !completed && layout.isRequestRoundValid(direction, detachGeneration, roundId)

    /**
     * 结束本次业务请求并驱动对应方向的收尾动画。
     *
     * 仅在 [isValid] 为 `true` 时生效；失败（[success] 为 `false`）时不会错误写入“没有更多数据”。
     *
     * @param success 本次业务请求是否成功
     * @param hasMore 是否还有下一页数据（仅在 [success] 为 `true` 时生效）
     * @param delayed 可选自定义收尾延时（ms）；传 `null` 沿用默认最短展示时长策略
     * @return `true` 表示已收尾当前有效轮次，`false` 表示请求已过期或已收尾
     */
    fun finish(
        success: Boolean = true,
        hasMore: Boolean = true,
        delayed: Int? = null,
    ): Boolean {
        if (!isValid) {
            return false
        }
        // 在触发布局收尾回调之前先置位，防止重入回调导致同一轮次重复收尾
        completed = true
        layout.finishByPage(
            isRefresh = isRefresh,
            success = success,
            // 失败时不写入 noMoreData，避免临时网络异常误锁后续分页加载
            hasMore = if (success) hasMore else true,
            delayed = delayed,
        )
        return true
    }

    /**
     * 在协程取消等异常中止场景下安全收尾本次仍有效的请求。
     *
     * 仅影响当前有效轮次，不写入 `noMoreData`，也不干扰后续新一轮业务。
     *
     * @return `true` 表示已收尾当前有效轮次，`false` 表示请求已过期或已收尾
     */
    fun cancel(): Boolean {
        if (!isValid) {
            return false
        }
        // 先置位再调用 finish，确保重入安全
        completed = true
        if (isRefresh) {
            layout.finishRefresh(false)
        } else {
            layout.finishLoadMore(false)
        }
        return true
    }
}
