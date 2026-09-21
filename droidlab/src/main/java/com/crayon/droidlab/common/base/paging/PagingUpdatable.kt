package com.crayon.droidlab.common.base.paging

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
     * 如果 [commit] 失败，回滚到变更前的值，并上报 [UpdateAction.Failure]。
     *
     * 回滚采用"比对后再写"（compare-and-swap）的方式，而不是无条件覆盖：
     * 失败时会先检查"这一项现在的值，是否还是本次乐观更新当初写入的那个值"，
     * 只有两者一致才真正执行回滚。这是为了解决一种竞态场景——
     * 如果乐观更新发起之后、commit 还没返回之前，列表发生了一次独立的整体替换
     * （比如用户几乎同时触发了下拉刷新，从服务端/数据库拿到了这一项的最新真实状态），
     * 此时"这一项现在的值"已经不再是本次乐观更新写入的值，而是刷新后的新值。
     * 如果不做这层比对、直接无条件把 originalValue（乐观更新之前的旧值）写回去，
     * 相当于用一份过时数据覆盖了刚刚拿到的最新数据，引入错误信息且难以察觉
     * （不会报错，只是这一项展示的内容悄悄变得不对）。
     * 加上这层比对后：如果值确实没有被别处动过，正常回滚；如果已经被动过
     * （被刷新覆盖，或者被另一次并发的修改覆盖），则放弃回滚，保留当前更"新"的值。
     *
     * 局限：这个比对依赖 T 有正确的 equals() 语义（data class 天然满足）；
     * 并且如果两次内容恰好完全相同（小概率的巧合撞值），比对会误判为"没人动过"
     * 从而依然执行一次回滚，这是可接受的边界情况——要做到完全精确的并发控制，
     * 需要引入版本号/时间戳等专门机制，对这个场景而言复杂度不成比例，故未采用。
     *
     * @param key 定位要修改哪一项
     * @param transform 纯函数，描述"如何从旧值算出乐观的新值"，不涉及任何 IO
     * @param commit 实际执行持久化的挂起函数，只关心成功/失败；
     *               如果服务端会改写内容（而不是原样接受本地传入的值），
     *               应该用 [updateItem] 而不是这个方法
     * @param scope 发起协程的作用域，通常传 viewModelScope
     */
    fun updateItemOptimistic(
        key: Any,
        transform: (T) -> T,
        commit: suspend () -> Result<Unit>,
        scope: CoroutineScope
    ) {
        // original：变更前的原始值，回滚时的目标值
        // optimistic：这次乐观更新实际写入列表的值，回滚前用来比对"有没有被别处动过"
        // 两者都在下面 state.update {} 内部、和本地变更同一时刻、同步取出，
        // 避免变更和取值之间存在时间差——如果先 update 再单独读取，
        // 中间可能被其他并发操作插入修改，取到的就不是这次操作真正对应的值了
        var original: T? = null
        var optimistic: T? = null
        
        // 第一步：同步完成本地乐观变更，让 UI 立即反映新值，不等待 commit 结果
        state.update { s ->
            val index = s.data.indexOfFirst { itemMatches(it, key) }
            // 找不到对应项：可能已经被删除或者压根不存在，不做任何变更，
            // 保持状态原样返回（Kotlin update{} 要求 lambda 必须返回一个新状态，
            // 这里直接返回 s 本身表示"无变化"）
            if (index < 0) return@update s
            
            original = s.data[index]
            val newItem = transform(s.data[index])
            optimistic = newItem
            
            s.copy(data = s.data.toMutableList().apply { this[index] = newItem })
        }
        
        // 如果上面没有找到对应项，original/optimistic 仍是 null，
        // 说明这次修改从一开始就没有意义（本地都没有这条数据），
        // 直接放弃，不发起后续的 commit 请求——避免对着一个本地已经不存在的
        // 目标发起无意义的远端提交
        val originalValue = original ?: return
        val optimisticValue = optimistic ?: return
        
        // 第二步：异步提交，只关心失败时怎么处理；成功时不需要额外动作，
        // 因为本地乐观值已经就是最终展示的值，不需要用 commit 的返回结果再更新一次
        scope.launch {
            commit().onFailure {
                state.update { s ->
                    val index = s.data.indexOfFirst { itemMatches(it, key) }
                    // 提交失败时才发现这一项已经不存在了（比如提交期间被删除），
                    // 不需要回滚，直接放弃
                    if (index < 0) return@update s
                    
                    val currentValue = s.data[index]
                    if (currentValue != optimisticValue) {
                        // 关键判断：这一项现在的值，已经不是本次乐观更新写入的那个值了，
                        // 说明期间发生了别的独立变化（整体刷新覆盖了它，或者又有一次
                        // 别的修改覆盖了它）。当前这份值理应比我们手里过时的
                        // originalValue 更可信，放弃回滚，保留现状，不做任何改动
                        return@update s
                    }
                    
                    // 值确实没有被别处动过，可以安全回滚到修改前的状态
                    s.copy(data = s.data.toMutableList().apply { this[index] = originalValue })
                }
                // 无论上面是否真的执行了回滚，只要 commit 失败，都要上报失败反馈，
                // 让 UI 层能提示用户（比如弹 Toast），这个反馈和"回滚有没有生效"是两件独立的事
                state.update { it.copy(lastAction = UpdateAction.Failure) }
            }
            // 成功分支不做任何处理：本地乐观值已经是最终值，不需要用 commit 的
            // 返回结果再更新一次（因为 commit 的签名是 Result<Unit>，本身也不返回新数据）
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