package com.scwang.smart.refresh.layout.ktx

/**
 * 分页刷新或加载请求的统一结果模型，配合 [bindPageRequests] 自动完成收尾与状态更新。
 *
 * 约定由业务层或服务端明确返回 [Success.hasMore]，控件不会根据列表长度猜测页码或最后一页。
 */
sealed interface PageResult {

    /**
     * 请求成功。
     *
     * @param hasMore 是否还有下一页数据（刷新成功且为 `true` 时会重置 `noMoreData`；为 `false` 时标记没有更多数据）
     * @param delayed 可选自定义收尾延时（ms）；传 `null` 沿用默认最短展示时长策略
     */
    data class Success(
        val hasMore: Boolean = true,
        val delayed: Int? = null,
    ) : PageResult

    /**
     * 请求失败（自动收起动画，保留原有分页状态，不会误标“没有更多数据”）。
     *
     * @param cause 可选失败原因
     * @param delayed 可选自定义收尾延时（ms）
     */
    data class Failure(
        val cause: Throwable? = null,
        val delayed: Int? = null,
    ) : PageResult

    /**
     * 请求被取消（仅当本轮仍有效时安全收起，不写入“没有更多数据”）。
     */
    data object Cancelled : PageResult
}
