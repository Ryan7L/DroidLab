package com.crayon.droidlab.common.base.paging

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "删除单条 / 删除全部"这个可选能力的具体实现。
 *
 * 之所以不是 [PagingListViewModel] 的方法而是一个独立的、需要显式创建并持有的类：
 * 删除功能只有少数分页列表页才需要（比如书签、阅读记录），如果把它做成基类方法，
 * 会导致所有不需要删除功能的子类（比如只读的文章列表）也被迫携带这部分逻辑，
 * 并且 PagingUiState.LastAction 里也要塞入删除专属的语义（Cleared/DeleteFailure），
 * 让通用状态类背负只有少数页面用得到的负担。
 * 用组合（业务 ViewModel 按需 new 一个实例）替代继承，需要删除功能的页面才会
 * 感知到这个类型的存在，不需要的页面完全不受影响。
 *
 * @param T 列表项类型
 * @param state 业务 ViewModel 内部持有的 MutableStateFlow，直接复用同一份状态，
 *              不需要额外做状态同步
 * @param itemMatches 判断某个 item 是否匹配给定的删除 key（通常是 url/id 之类的唯一标识），
 *                     由调用方提供，因为不同业务模型的"唯一标识"字段名不同，无法统一约定
 */
class PagingDeletable<T : Any>(
    private val state: MutableStateFlow<PagingUiState<T>>,
    private val itemMatches: (item: T, key: Any) -> Boolean
) {
    /**
     * 删除单条数据。
     *
     * 成功后直接从内存里的 data 摘掉对应项，不重新查询数据库——
     * 删除本身是确定性操作，结果是明确的，没必要为此再做一次往返；
     * submitList 内部的 DiffUtil 会自动识别出这一项被移除，播放对应的删除动画。
     * 失败时不改动 data，只更新 lastAction 为 [DeleteAction.Failure]，
     * 由业务层的 Custom 分支处理（比如弹 Toast）。
     *
     * @param key 用于定位要删除哪一项的唯一标识
     * @param remove 实际执行删除的挂起函数，通常是对 Repository 方法的引用
     * @param scope 发起删除协程所使用的作用域，通常传 viewModelScope
     */
    fun removeItem(key: Any, remove: suspend () -> Result<Unit>, scope: CoroutineScope) {
        scope.launch {
            remove().onSuccess {
                state.update { s -> s.copy(data = s.data.filterNot { itemMatches(it, key) }) }
            }.onFailure {
                state.update { it.copy(lastAction = DeleteAction.Failure) }
            }
        }
    }

    /**
     * 清空全部数据。
     * 成功后把 data 置空，并汇报 [DeleteAction.Cleared]——
     * 这个信号主要用于业务层重置末尾"加载更多"相关的状态（trailingLoadState），
     * 避免残留清空前的"还有更多/没有更多"状态。
     */
    fun removeAll(remove: suspend () -> Result<Unit>, scope: CoroutineScope) {
        scope.launch {
            remove().onSuccess {
                state.update { it.copy(data = emptyList(), lastAction = DeleteAction.Cleared) }
            }.onFailure {
                state.update { it.copy(lastAction = DeleteAction.Failure) }
            }
        }
    }
}

/**
 * 删除相关的专属反馈，实现 [PagingUiState.LastAction.Custom]。
 *
 * 单独定义为 sealed interface（而不是散落的两个 data object 各自实现 Custom），
 * 是为了让业务层在自己的 when 分支里，只要先 `is DeleteAction ->` 收拢一层，
 * 内部再对 Failure/Cleared 做 when 判断时，依然能享受到编译器的穷尽检查，
 * 弥补 Custom 本身因为是开放接口而丢失的这部分安全性。
 */
sealed interface DeleteAction : PagingUiState.LastAction.Custom {
    /** 删除单条或全部失败 */
    data object Failure : DeleteAction

    /** 全部清空成功 */
    data object Cleared : DeleteAction
}