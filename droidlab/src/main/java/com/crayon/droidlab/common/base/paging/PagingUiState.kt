package com.crayon.droidlab.common.base.paging

/**
 * 通用分页列表页的 UI 状态。
 *
 * 只包含所有分页列表页都必然需要的公共字段——不管是 offset 模式还是页码模式，
 * 不管有没有删除功能，data/isRefreshing/isLoadingMore/lastAction 都是必需的。
 * 任何"只有部分页面才需要"的状态（比如删除相关的反馈），不放在这里，
 * 而是通过 [LastAction.Custom] 这个逃生舱由业务层自己扩展，
 * 避免这个通用状态类随着某个页面的特殊需求而持续膨胀。
 *
 * @param T 列表项的数据类型
 */
data class PagingUiState<T>(
    val data: List<T> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val lastAction: LastAction? = null
) {
    /**
     * 最近一次操作的结果，供 UI 层驱动动画结束/错误提示。
     * 处理完之后需要清空（见 [PagingListViewModel.consumeLastAction]），避免被重放
     * ——lastAction 存在于 StateFlow 中，Activity 重建后重新订阅会拿到"陈旧"的值，
     * 如果不清空，动画反馈会在没有真正发生过的情况下被重复触发。
     */
    sealed interface LastAction {
        /** 下拉刷新的结果：success 为 true 表示成功（含"没有新增数据"这种情况） */
        data class RefreshResult(val success: Boolean) : LastAction

        /**
         * 加载更多的结果。
         * @param hasMore 数据源里是否还有更多；失败时建议传 true 兜底，
         *                避免一次失败就让用户之后再也无法触发加载更多
         */
        data class LoadMoreResult(val success: Boolean, val hasMore: Boolean) : LastAction

        /**
         * 业务专属反馈的逃生舱。
         *
         * 这是一个开放的 interface 而非 sealed，因为它的具体实现由各业务模块自行定义
         * （比如删除相关的 [DeleteAction]，或者未来可能出现的其他专属操作），
         * PagingListController 只负责把它原样透传出去，不理解、不处理它的具体含义。
         *
         * 注意：因为不是 sealed，业务层处理 Custom 分支时编译器无法做穷尽检查，
         * 需要业务层自己保证处理完整；如果单个页面的 Custom 子类型较多，
         * 建议业务层自己再包一层 sealed interface 收拢，保留内部的穷尽检查能力。
         */
        interface Custom : LastAction
    }
}