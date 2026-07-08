package com.ryan.devdroid.common.core.pagin

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "修改某一项"这个可选能力的具体实现，设计原则跟 [PagingDeletable] 完全一致：
 * 只有部分页面（比如需要"标记已读"、"编辑备注"）才需要，不做成
 * [PagingListViewModel] 的方法，而是业务 ViewModel 按需组合持有的独立类型。
 *
 * 跟 [PagingDeletable] 一样，只更新 data 这份完整列表，不做精确 index 定位/
 * 手动 notify——UI 侧依然统一走 submitList + DiffUtil 去识别具体哪一项变了
 * 并播放对应动画，Controller 不需要为"修改"这个操作类型做任何特殊处理。
 *
 * 提供两种更新方式：
 * - [updateItem]：以远端返回的最终结果为准，适合"服务端可能校验/补全字段"的场景
 *   （比如提交编辑后，标题被服务端做了敏感词替换）。
 * - [updateItemOptimistic]：先本地立即变更（乐观更新），再异步提交，
 *   失败时自动回滚到变更前的值。适合"改动本身不需要等服务端确认才能展示"的场景
 *   （比如已读状态切换），交互显得更即时。
 *
 * @param T 列表项类型
 * @param state 业务 ViewModel 内部持有的 MutableStateFlow，直接复用同一份状态
 * @param itemMatches 判断某个 item 是否匹配给定的 key（通常是 url/id），
 *                     跟 [PagingDeletable] 保持一致的约定，实际使用时
 *                     通常传同一个 lambda 即可
 */
class PagingUpdatable<T : Any>(
    private val state: MutableStateFlow<PagingUiState<T>>,
    private val itemMatches: (item: T, key: Any) -> Boolean
) {
    
    /**
     * 以服务端/业务逻辑返回的最终结果为准更新某一项。
     *
     * 找不到对应项（可能已被其他操作删除）时静默忽略，不上报错误——
     * 这种情况不属于"修改失败"，只是这次修改已经没有意义了。
     *
     * @param key 定位要修改哪一项
     * @param update 实际执行修改并返回"修改后完整对象"的挂起函数，
     *               返回值必须是替换后的完整 item，而不是局部字段描述，
     *               这样上层不需要理解具体业务模型的字段结构
     * @param scope 发起协程的作用域，通常传 viewModelScope
     */
    fun updateItem(key: Any, update: suspend () -> Result<T>, scope: CoroutineScope) {
        scope.launch {
            update().onSuccess { newItem ->
                state.update { s ->
                    val index = s.data.indexOfFirst { itemMatches(it, key) }
                    if (index < 0) return@update s
                    s.copy(data = s.data.toMutableList().apply { this[index] = newItem })
                }
            }.onFailure {
                state.update { it.copy(lastAction = UpdateAction.Failure) }
            }
        }
    }
    
    /**
     * 乐观更新：先立即用 [transform] 本地变更并反映到 UI，再异步执行 [commit]；
     * 如果 [commit] 失败，自动回滚到变更前的值，并上报 [UpdateAction.Failure]。
     *
     * 回滚依赖的"变更前原始值"是在本地变更发生的那一刻、从同一次 update{} 内部
     * 现取的，而不是外部单独持有的快照——避免变更和取值之间存在时间差，
     * 期间列表如果被其他并发操作改过，回滚时覆盖掉不该覆盖的最新状态。
     *
     * @param key 定位要修改哪一项
     * @param transform 纯函数，描述"如何从旧值算出乐观的新值"，不涉及任何 IO
     * @param commit 实际执行持久化的挂起函数，只关心成功/失败；
     *               如果服务端会改写内容，应该用 [updateItem] 而不是这个方法
     * @param scope 发起协程的作用域，通常传 viewModelScope
     */
    fun updateItemOptimistic(
        key: Any,
        transform: (T) -> T,
        commit: suspend () -> Result<Unit>,
        scope: CoroutineScope
    ) {
        // 先同步完成本地乐观变更，并取出变更前的原始值，供失败时回滚使用
        var original: T? = null
        state.update { s ->
            val index = s.data.indexOfFirst { itemMatches(it, key) }
            if (index < 0) return@update s
            original = s.data[index]
            s.copy(data = s.data.toMutableList().apply { this[index] = transform(this[index]) })
        }
        val originalValue = original ?: return // 没找到对应项，不发起后续提交
        
        scope.launch {
            commit().onFailure {
                // 回滚：必须重新按 key 现查 index，不能复用乐观更新时的旧 index——
                // 这段时间内列表可能已经因为其他并发操作（刷新、删除）发生变化
                state.update { s ->
                    val index = s.data.indexOfFirst { itemMatches(it, key) }
                    if (index < 0) return@update s
                    s.copy(data = s.data.toMutableList().apply { this[index] = originalValue })
                }
                state.update { it.copy(lastAction = UpdateAction.Failure) }
            }
            // 成功时不需要额外动作：本地乐观值已经就是最终展示的值
        }
    }
}

/**
 * 修改相关的专属反馈，实现 [PagingUiState.LastAction.Custom]。
 * 设计跟 [DeleteAction] 一致：单独 sealed interface 收拢，
 * 让业务层 `is UpdateAction ->` 收拢一层后依然享受编译器穷尽检查。
 */
sealed interface UpdateAction : PagingUiState.LastAction.Custom {
    /** 修改（含乐观更新的回滚场景）失败 */
    data object Failure : UpdateAction
}