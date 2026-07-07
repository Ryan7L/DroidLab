package com.ryan.devdroid.ui.mine.vm

import androidx.lifecycle.viewModelScope
import com.ryan.devdroid.data.repository.BookmarkRepository
import com.ryan.devdroid.domain.model.BookmarkModel
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * 收藏列表页的完整 UI 状态。
 *
 * data：当前应该展示的完整列表，需要在 Activity 旋转重建后依然能恢复，
 * 属于"配置态"，用 StateFlow 承载（而不是每次刷新/加载更多都发一个只包含增量的事件）。
 *
 * isRefreshing / isLoadingMore：分别标记"刷新请求"和"加载更多请求"是否仍在进行中。
 * 这两个标记同样需要在 Activity 重建后恢复——viewModelScope 不会因为 Activity
 * 重建而被取消，请求本身仍在正常进行，只是负责展示动画的 View 层被重新创建了，
 * 如果不把"正在进行中"这件事存进可恢复的状态里，新的 Activity 实例无从得知
 * 当前应该显示刷新/加载动画，动画就会凭空消失，即使请求最终仍会正常完成。
 *
 * lastAction：记录最近一次操作的结果，用于驱动"操作完成"那一刻该做的事
 * （结束动画、提示错误等）。跟 data/isRefreshing 等放在同一个状态对象里、
 * 通过同一次赋值一起更新，避免拆成独立 SharedFlow 后出现的时序竞争问题——
 * 如果数据更新和"操作完成"反馈是两个独立的 Flow，各自被独立的 collect 协程消费，
 * 谁先被调度不确定，而 submitList 内部走异步 diff 计算，
 * 不能保证 emit 完成时新内容已经真正渲染到屏幕上，可能出现
 * "动画已经停了，但列表还没刷出来"的视觉不同步。
 */
data class BookmarkListUiState(
    val data: List<BookmarkModel> = emptyList(),
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val lastAction: LastAction? = null
) {
    /**
     * 最近一次操作的结果，供 UI 层驱动动画结束/错误提示，
     * 处理完之后需要调用 [BookmarkViewModel.consumeLastAction] 清空，避免被重放。
     */
    sealed interface LastAction {
        /** 下拉刷新的结果：success 为 true 表示成功（含"没有新增数据"这种情况），false 表示请求失败 */
        data class RefreshResult(val success: Boolean) : LastAction
        
        /**
         * 加载更多的结果：
         * @param hasMore 数据源里是否还有更多可以继续翻页；失败时给 true 作为保守兜底，
         *                避免因为一次失败就误判成"已经到底了"，导致用户之后再也无法触发加载更多
         */
        data class LoadMoreResult(val success: Boolean, val hasMore: Boolean) : LastAction
        
        /**
         * 删除操作（单条或全部）失败时的反馈。
         * 成功时不需要单独的反馈项——data 变化本身就是最直接的反馈
         * （对应项从列表消失，或者列表整体清空），UI 靠 DiffUtil 自动播放删除动画即可。
         */
        data object DeleteFailure : LastAction
        /**
         * 全部删除成功后的通知：列表已清空，末尾"加载更多"相关的状态
         * （trailingLoadState）也需要一并重置，避免残留着删除前的"还有更多/没有更多"状态。
         */
        data object AllCleared : LastAction
    }
}

class BookmarkViewModel(private val bookmarkRepo: BookmarkRepository) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(BookmarkListUiState())
    val uiState = _uiState.asStateFlow()
    
    /**
     * 下拉刷新入口，对外暴露的行为分两种情况处理，调用方（Activity）不需要关心区别：
     *
     * - 列表为空（真正意义上的"首次进入页面"，或者删除后清空）：
     *   这不是"刷新"该覆盖的场景，而是"首次加载"，走跟 [loadMore] 一样的分页查询，
     *   只取第一页。这里必须特殊处理，否则下面 sinceTime 兜底成 0 后，
     *   getNewerThan(0) 这条不限制数量的查询会退化成"查询全表"
     *   （time > 0 几乎会匹配数据库里的所有记录，且这条查询本身没有 LIMIT）。
     * - 列表已有数据：才是真正的"下拉刷新"场景，以当前列表最新一条的 time 作为游标，
     *   查询所有比它更新的记录追加到头部。这里不限制数量是合理的取舍——
     *   "自上次看到的内容以来新增了多少条"通常不会很多，不像"首次加载"那样
     *   有退化成全表扫描的风险。
     *
     * "刷新"这个动作本身没有"是否还有更多"的概念——它关心的是"有没有比现在更新的"，
     * 而不是"数据源里总共还剩多少"，hasMore 是 loadMore 分页链路才需要的概念，
     * 所以 RefreshResult 不携带 hasMore 字段。
     *
     * 状态更新统一使用 MutableStateFlow.update { }（原子的 compare-and-swap），
     * 而不是"读取 _uiState.value → 计算 → 赋值"这种手动模式：后者在 refresh/loadMore/
     * delete 并发执行时，存在"用一份过时快照覆盖另一个操作刚写入的结果"的竞争风险，
     * update { } 能保证每次都是基于最新值计算，天然规避这个问题。
     */
    fun refresh() {
        // 已经在刷新中，忽略这次重复触发（比如用户快速多次下拉）
        if (_uiState.value.isRefreshing) return
        
        if (_uiState.value.isLoadingMore) {
            // 加载更多正在进行时，跳过这次刷新请求，避免两者并发操作
            // 同一份列表/游标状态导致的数据错乱。
            // 但下拉手势已经让 SmartRefreshLayout 进入了"正在刷新"的视觉状态
            // （回调触发在动画开始之后），必须显式给一个"成功"的反馈来结束这次动画，
            // 否则转圈会一直卡住，没有人会再调用 onRefreshSuccess/onRefreshFailed
            _uiState.update {
                it.copy(lastAction = BookmarkListUiState.LastAction.RefreshResult(success = true))
            }
            return
        }
        
        // 标记"刷新中"，这个状态会在 Activity 重建后被重新订阅到，
        // 从而正确恢复刷新动画的显示
        _uiState.update { it.copy(isRefreshing = true) }
        
        viewModelScope.launch {
            val currentData = _uiState.value.data
            
            val result = if (currentData.isEmpty()) {
                // 首次加载：跟 loadMore 一样走分页查询，只取第一页，
                // 避免下面 getNewerThan(0) 退化成全表查询
                bookmarkRepo.getPageList(offset = 0, count = PER_PAGE_COUNT)
            } else {
                // 真正的刷新：只拿比当前最新一条记录更新的增量数据
                val sinceTime = currentData.first().time
                bookmarkRepo.getNewerThan(sinceTime)
            }
            
            result.onSuccess { newData ->
                _uiState.update { state ->
                    val mergedData = if (state.data.isEmpty()) {
                        // 首次加载场景下，newData 本身就是完整的第一页内容，
                        // 直接作为列表整体，不需要和空列表做拼接
                        newData
                    } else {
                        // 刷新场景下，newData 是这次查到的增量，追加到已有内容的头部
                        newData + state.data
                    }
                    
                    state.copy(
                        data = mergedData,
                        isRefreshing = false,
                        lastAction = BookmarkListUiState.LastAction.RefreshResult(success = true)
                    )
                }
            }.onFailure {
                // 失败时不改动 data，保留原有内容展示，只是标记这次操作失败
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        lastAction = BookmarkListUiState.LastAction.RefreshResult(success = false)
                    )
                }
            }
        }
    }
    
    /**
     * 上拉加载更多：基于"当前列表长度"作为分页游标向后翻页，把结果追加到列表尾部。
     *
     * 游标直接用 `_uiState.value.data.size` 现算，而不是单独维护一个 offset 变量——
     * 因为 refresh() 也会往列表头部插入数据、改变列表长度，如果额外维护一份 offset，
     * refresh() 那边也需要同步更新它，容易出现两份状态不一致的问题；
     * 直接从 data.size 现算，只要 data 本身是唯一可信来源，就不会有额外的同步负担。
     *
     * hasMore 依据"这一页实际返回的数据量是否达到 PER_PAGE_COUNT"判断：
     * 如果不足一页，说明这已经是最后一批数据；如果刚好满一页，大概率后面还有更多
     * （前提是分页查询语义是"有多少返回多少，不会不足一页却还有下一页"）。
     */
    fun loadMore() {
        // 已经在加载中，忽略这次重复触发（比如用户滑动到底部又立刻往回滑再滑到底）
        if (_uiState.value.isLoadingMore) return
        
        // 标记"加载更多中"，供 Activity 重建后恢复末尾加载动画
        _uiState.update { it.copy(isLoadingMore = true) }
        
        viewModelScope.launch {
            // 人为增加的延迟，用于开发调试阶段观察加载动画效果；
            // 正式版本应移除，避免每次加载更多都有一秒不必要的等待
            delay(1000.milliseconds)
            
            val offset = _uiState.value.data.size
            val result = bookmarkRepo.getPageList(offset, PER_PAGE_COUNT)
            
            result.onSuccess { newData ->
                val hasMore = newData.size >= PER_PAGE_COUNT
                _uiState.update { state ->
                    state.copy(
                        data = state.data + newData,
                        isLoadingMore = false,
                        lastAction = BookmarkListUiState.LastAction.LoadMoreResult(
                            success = true,
                            hasMore = hasMore
                        )
                    )
                }
            }.onFailure {
                // 失败时 data 不变，isLoadingMore 复位，
                // hasMore 保守给 true，避免因为一次失败就让用户之后再也无法重新尝试加载更多
                _uiState.update {
                    it.copy(
                        isLoadingMore = false,
                        lastAction = BookmarkListUiState.LastAction.LoadMoreResult(
                            success = false,
                            hasMore = true
                        )
                    )
                }
            }
        }
    }
    
    /**
     * 按 url 删除单条收藏。
     *
     * 成功后直接从内存里的 data 摘掉这一项，不需要重新查询数据库——
     * 删除本身是确定性操作，结果是明确的（少了这一条），没必要为此再做一次网络/DB 往返；
     * submitList 内部的 DiffUtil 会自动识别出这一项被移除，播放对应的删除动画。
     *
     * 失败时不改动 data，通过 lastAction 通知 UI 展示错误提示（比如 Toast）。
     */
    fun deleteByUrl(url: String) {
        viewModelScope.launch {
            val result = bookmarkRepo.deleteBookmarkByUrl(url)
            
            result.onSuccess {
                _uiState.update { state ->
                    state.copy(data = state.data.filterNot { it.url == url })
                }
            }.onFailure {
                _uiState.update {
                    it.copy(lastAction = BookmarkListUiState.LastAction.DeleteFailure)
                }
            }
        }
    }
    
    /**
     * 清空全部收藏。
     * 成功后直接把 data 置空，UI 会依据 data.isEmpty() 自动展示空态，不需要在这里单独处理。
     * 失败时同样只更新 lastAction，data 保持不变。
     */
    fun deleteAll() {
        viewModelScope.launch {
            val result = bookmarkRepo.deleteAll()
            
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        data = emptyList(),
                        lastAction = BookmarkListUiState.LastAction.AllCleared
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(lastAction = BookmarkListUiState.LastAction.DeleteFailure)
                }
            }
        }
    }
    
    private companion object {
        /** 每页拉取的数量，刷新的首次加载分支和加载更多共用同一个分页大小 */
        const val PER_PAGE_COUNT = 20
    }
    
    /**
     * 清空 lastAction，表示"上一次操作的结果已经被 UI 消费过一次"。
     *
     * lastAction 存在于 StateFlow 中，本质上是被迫和 data/isRefreshing 等长期状态
     * 放在同一个对象里（为了避免拆成独立 SharedFlow 后出现的时序竞争问题，见类注释），
     * 但它的语义其实更接近"一次性事件"——只应该在真正发生的那一刻被处理一次
     * （结束一次刷新动画、提示一次错误），而不是每次 Activity 重新订阅 uiState 时
     * 都被重复执行一遍。
     *
     * 如果不调用这个方法清空它，lastAction 会一直残留在状态里：
     * Activity 因为旋转屏幕等原因重建后，新的 collectIn 订阅会立刻拿到这份"陈旧"的
     * lastAction，导致刷新成功/加载更多/删除失败的反馈在没有真正发生过的情况下被重放一次，
     * 严重时还会跟"根据 isRefreshing/isLoadingMore 恢复进行中动画"的逻辑相互打架
     * （比如新请求明明还没做完，却被残留的旧 lastAction 提前结束了动画）。
     *
     * 调用时机：UI 层处理完 lastAction 对应的分支逻辑之后，立即调用一次，
     * 把这次"事件"标记为已消费，避免被下一次订阅重放。
     */
    fun consumeLastAction() {
        _uiState.update { it.copy(lastAction = null) }
    }
}