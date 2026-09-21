package com.crayon.droidlab.common.base.paging

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.crayon.droidlab.common.base.BaseViewModel
import com.crayon.droidlab.common.base.paging.PagingCursor
import com.crayon.droidlab.common.base.paging.PagingUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 分页列表页 ViewModel 的通用骨架。
 *
 * 只包含所有分页列表页都必然需要的部分：
 * - 刷新/加载更多的状态机（isRefreshing/isLoadingMore 互斥保护）
 * - lastAction 的产生与消费
 * - "下一页怎么请求"委托给 [PagingCursor]，不关心具体是 offset 模式还是页码模式
 *
 * 不包含的部分（按需通过组合挂载，而不是继承获得）：
 * - 删除能力：见 [PagingDeletable]
 * - 任何其他只有部分页面才需要的操作
 *
 * @param T 列表项类型
 * @param cursor 分页游标策略，决定"第一页/下一页怎么查、如何判断还有没有更多"
 */
abstract class PagingListViewModel<T : Any>(
    private val cursor: PagingCursor<T>
) : BaseViewModel() {

    protected val _uiState = MutableStateFlow(PagingUiState<T>())
    val uiState = _uiState.asStateFlow()

    /**
     * 增量刷新的钩子。
     *
     * 默认返回 null，表示"刷新 = 重新拉取第一页并整体替换"——这是大多数页面的
     * 正确行为，尤其是那些"已存在的记录可能因为业务操作被原地更新、
     * 甚至排序位置发生变化"的场景（比如阅读记录会因为重新打开文章而被 touch 到最新，
     * 这种情况下用增量合并会导致同一条记录在列表中出现两次）。
     *
     * 只有像"收藏列表"这种"数据只会在头部新增，已有记录的相对顺序永远不变"的场景，
     * 才适合覆写这个方法，返回"以最新一条数据的某个字段为游标、只查更新数据"的结果，
     * 从而避免刷新时重新拉取整页数据。
     *
     * 重要约束：实现这个方法时只能使用传入的 currentData 参数作为判断依据，
     * 不应该在方法内部再去读取 _uiState.value——因为 refresh() 调用这个方法时
     * 传入的 currentData 已经是当次操作的快照，如果方法内部又反过来读取实时的
     * _uiState.value，在并发场景下容易读到被其他操作（比如同时进行的 loadMore）
     * 修改过的、不属于本次操作的状态，引入难以复现的竞态问题。
     */
    protected open suspend fun loadIncremental(currentData: List<T>): Result<List<T>>? = null

    /**
     * 下拉刷新。
     *
     * 状态更新统一使用 MutableStateFlow.update {}（原子的 compare-and-swap），
     * 而不是"读取 _uiState.value → 计算 → 赋值"的手动模式：后者在 refresh/loadMore/
     * 删除等操作并发执行时，存在"用一份过时快照覆盖另一个操作刚写入的结果"的风险，
     * update {} 能保证每次都是基于最新值计算，天然规避这个问题。
     */
    fun refresh() {
        // 已经在刷新中，忽略这次重复触发
        if (_uiState.value.isRefreshing) return

        if (_uiState.value.isLoadingMore) {
            // 加载更多正在进行时，跳过这次刷新请求，避免两者并发操作同一份列表/游标状态。
            // 但下拉手势已经让 SmartRefreshLayout 进入了"正在刷新"的视觉状态
            // （回调触发在动画开始之后），必须显式给一个"成功"反馈结束这次动画，
            // 否则转圈会一直卡住，没有人会再调用 onRefreshSuccess/onRefreshFailed
            _uiState.update {
                it.copy(lastAction = PagingUiState.LastAction.RefreshResult(success = true))
            }
            return
        }

        // 标记"刷新中"，这个状态会在 Activity 重建后被重新订阅到，从而正确恢复刷新动画
        _uiState.update { it.copy(isRefreshing = true) }

        viewModelScope.launch {
            val current = _uiState.value.data
            // 只有列表已有数据时才尝试增量刷新；列表为空时（首次加载/清空后）
            // 直接走 loadFirstPage，避免 loadIncremental 在空列表前提下的游标计算出现歧义
            val incremental = if (current.isNotEmpty()) loadIncremental(current) else null
            val result = incremental ?: cursor.loadFirstPage()

            result.onSuccess { newData ->
                _uiState.update { s ->
                    // 增量结果追加到头部；否则（首次加载或整体替换模式）直接作为列表整体
                    val merged = if (incremental != null) newData + s.data else newData
                    s.copy(
                        data = merged,
                        isRefreshing = false,
                        lastAction = PagingUiState.LastAction.RefreshResult(success = true)
                    )
                }
            }.onFailure {
                // 失败时不改动 data，保留原有内容展示，只标记这次操作失败
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        lastAction = PagingUiState.LastAction.RefreshResult(success = false)
                    )
                }
            }
        }
    }

    /**
     * 上拉加载更多。
     * 具体"下一页怎么查、是否还有更多"完全委托给 [cursor]，
     * 这个方法只负责状态机层面的互斥保护和结果落地，不关心分页协议细节。
     */
    fun loadMore() {
        Log.e("TAG", "loadMore: ", )
        if (_uiState.value.isLoadingMore) return
        if (_uiState.value.data.isEmpty()) return // 空列表没有"下一页"可言，交给 refresh() 处理首次加载

        _uiState.update { it.copy(isLoadingMore = true) }

        viewModelScope.launch {
            val currentData = _uiState.value.data
            cursor.loadNextPage(currentData)
                .onSuccess { newData ->
                    val hasMore = cursor.hasMore(newData)
                    _uiState.update {
                        it.copy(
                            data = it.data + newData,
                            isLoadingMore = false,
                            lastAction = PagingUiState.LastAction.LoadMoreResult(
                                success = true,
                                hasMore = hasMore
                            )
                        )
                    }
                }
                .onFailure {
                    // 失败时 data 不变，isLoadingMore 复位；
                    // hasMore 保守给 true，避免因为一次失败就让用户之后再也无法重试加载更多
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            lastAction = PagingUiState.LastAction.LoadMoreResult(
                                success = false,
                                hasMore = true
                            )
                        )
                    }
                }
        }
    }

    /**
     * 供子类在需要直接改写 data 时调用（不限于删除场景，
     * 比如未来出现"标记已读"这类需要原地修改某一项内容的操作，也能复用这个方法）。
     */
    protected fun updateData(transform: (List<T>) -> List<T>) {
        _uiState.update { it.copy(data = transform(it.data)) }
    }

    /** 供子类在业务操作失败时上报一个自定义的 lastAction */
    protected fun reportCustomFailure(action: PagingUiState.LastAction.Custom) {
        _uiState.update { it.copy(lastAction = action) }
    }

    /**
     * 清空 lastAction，表示"上一次操作的结果已经被 UI 消费过一次"。
     *
     * 如果不调用这个方法清空它，lastAction 会一直残留在状态里：Activity 因为旋转屏幕
     * 等原因重建后，新的订阅会立刻拿到这份"陈旧"的 lastAction，导致动画反馈在
     * 没有真正发生过的情况下被重放一次。调用时机：UI 层处理完 lastAction 对应的
     * 分支逻辑之后，立即调用一次。
     */
    fun consumeLastAction() {
        _uiState.update { it.copy(lastAction = null) }
    }
}