package com.ryan.wanandroid.common.core.pagin

import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.QuickAdapterHelper
import com.chad.library.adapter4.loadState.LoadState
import com.chad.library.adapter4.loadState.trailing.TrailingLoadStateAdapter
import com.kennyc.view.MultiStateView
import com.ryan.wanandroid.common.ext.onRefreshFailed
import com.ryan.wanandroid.common.ext.onRefreshSuccess
import com.ryan.wanandroid.common.ext.setErrorAndEmptyClickListener
import com.ryan.wanandroid.common.ext.setRefreshListener
import com.ryan.wanandroid.common.ext.toContent
import com.ryan.wanandroid.common.ext.toEmpty
import com.ryan.wanandroid.common.ext.toError
import com.ryan.wanandroid.common.ext.toLoading
import com.scwang.smart.refresh.layout.SmartRefreshLayout

/**
 * 「MultiStateView + SmartRefreshLayout + RecyclerView + BRVAH4」这套组合的通用行为封装。
 *
 * 只持有三个组件各自的引用，不对它们在 XML 里的嵌套顺序做硬性假设——
 * 项目中这三者的层级关系存在两种：MultiStateView 在外层包裹 SmartRefreshLayout，
 * 或者反过来。这个 Controller 通过 [isRefreshLayoutVisibleInErrorState] 在运行时
 * 自动探测实际层级关系，而不是要求调用方手动声明（手动声明容易在新增页面时被遗忘
 * 或者传错，且不会有任何编译期/运行期报错提示这个错误）。
 *
 * 使用方式：
 * 1. Activity/Fragment 按自己的 XML 结构随意布局，viewBinding 拿到三个控件的引用
 * 2. 构造一个 PagingListController，调用 [setup] 完成一次性接线
 * 3. 每次 uiState 变化时调用 [bindState]，把整套状态"喂"给它，
 *    它会自己驱动 MultiStateView 切态、SmartRefreshLayout 的动画、
 *    BRVAH4 的 trailingLoadState，并把 lastAction 原样返回，
 *    由调用方处理跟具体业务相关的部分（比如某个 Custom 失败要弹什么 Toast）
 */
class PagingListController<T : Any>(
    private val msv: MultiStateView,
    private val refreshLayout: SmartRefreshLayout,
    private val rv: RecyclerView
) {
     var adapterHelper: QuickAdapterHelper? = null
         private set
    private var pendingCommit = false // 当前 lastSubmittedData 对应的 submitList 是否还没走完 commitCallback

    /**
     * 探测"当 MultiStateView 处于错误态时，SmartRefreshLayout 是否依然可见"。
     *
     * 判断依据：如果 refreshLayout 是 msv 的（直接或间接）子孙 View，说明 msv 在外层，
     * 错误态时 msv 会把 mContentView（也就是 refreshLayout 所在的整个内容区域）隐藏，
     * 此时 refreshLayout 不可见，下拉手势自然无效。
     * 反之，如果 refreshLayout 不是 msv 的子孙（即 refreshLayout 在外层包裹 msv），
     * 那么无论 msv 内部切成什么状态，refreshLayout 这个"外壳"始终可见，
     * 下拉手势在错误态下依然应该有效。
     *
     * 只在 setup() 时判断一次并缓存结果——两者的层级关系在页面生命周期内不会变化，
     * 不需要每次 bindState 都重新计算。
     */
    private val isRefreshLayoutVisibleInErrorState: Boolean by lazy {
        !isDescendantOf(refreshLayout, msv)
    }

    private fun isDescendantOf(child: View, ancestor: ViewGroup): Boolean {
        var parent = child.parent
        while (parent != null) {
            if (parent == ancestor) return true
            parent = parent.parent
        }
        return false
    }

    /** 一次性完成 layoutManager / adapter / 下拉刷新 / 上拉加载更多 / 重试点击 的接线 */
    fun setup(
        adapter: BaseQuickAdapter<T, *>,
        onRefresh: () -> Unit,
        onLoadMore: () -> Unit,
        onRetryClick: () -> Unit
    ) {
        rv.layoutManager = LinearLayoutManager(rv.context)
        refreshLayout.setRefreshListener { onRefresh() }
        adapterHelper = QuickAdapterHelper.Builder(adapter)
            .setTrailingLoadStateAdapter(object : TrailingLoadStateAdapter.OnTrailingListener {
                override fun onLoad() {
                    // 加载更多开始时禁用下拉刷新手势：SmartRefreshLayout 是"手指松开下拉手势
                    // 就先进入视觉上的刷新状态，再回调 listener"，如果不提前禁用，
                    // 用户在加载更多期间下拉会触发一次被互斥拦截、进而需要额外处理
                    // "转圈动画卡死"的刷新请求——直接禁用手势能从源头避免这个问题
                    refreshLayout.setEnableRefresh(false)
                    onLoadMore()
                }

                override fun onFailRetry() {
                    refreshLayout.setEnableRefresh(false)
                    onLoadMore()
                }

                override fun isAllowLoading(): Boolean {
                    // 反过来的互斥保护：刷新进行中时不允许触发加载更多，
                    // 避免两个操作并发读写同一份分页游标/列表状态
                    return !refreshLayout.isRefreshing
                }
            }).build()

        rv.adapter = adapterHelper?.adapter

        // 首次进入还没有数据前，不允许下拉；数据到达后由 bindState 打开
        refreshLayout.setEnableRefresh(false)
        // 明确初始状态为"没有更多"（NotLoading(true)），避免空列表时
        // footer 因为立即可见而被误判为"可以自动加载"，对着空列表发起
        // 没有意义的首次 loadMore
        adapterHelper?.trailingLoadState = LoadState.None
        msv.setErrorAndEmptyClickListener {
            msv.toLoading()
            onRetryClick()
        }
    }
    /**
     * 记录上一次真正提交过的数据引用，用于跳过因为 lastAction 被清空
     * 而触发的、data 实际没有变化的重复 bindState 调用——把这个去重逻辑
     * 收在 Controller 内部，调用方不需要各自维护一份同样的判断逻辑。
     */
    private var lastSubmittedData: List<T>? = null
    /**
     * 把最新的 [PagingUiState] 应用到这套 UI 组件上。
     *
     * 每次 ViewModel 的 uiState 发生任何变化（包括仅仅是 lastAction 被清空这种
     * 不影响 data 本身的变化）都会调用这个方法，所以内部需要自己甄别哪些操作
     * 需要跟着重新执行、哪些应该被跳过：
     * - submitList（DiffUtil 计算+动画）只应该在 data 真的变化时才执行一次；
     * - MultiStateView 的状态切换（toContent/toEmpty/toError）则不能被这个去重逻辑
     *   连带跳过，因为"数据没变"和"当前该展示哪个状态"是两件独立的事——
     *   即便 data 引用没变，也可能是这次调用才第一次真正需要切到 content 态
     *   （比如从 loading 态切过来时，第一次调用 bindState 时 data 已经是最终值了）。
     *
     * @param submitList 交给调用方执行真正的 `adapter.submitList(data, onCommit)`，
     *                    Controller 本身不持有 adapter 引用，避免和 [setup] 传入的类型耦合。
     *                    只有在 data 真的发生变化时才会被调用；data 未变化时不会调用它，
     *                    但内部依然会立即执行等价于"已提交完成"的收尾动作，保证状态切换
     *                    不会因为跳过 submitList 而被卡住。
     * @return 这次的 lastAction，原样透传给调用方处理业务专属部分（比如 Custom 分支）；
     *         调用方处理完后，记得调用 ViewModel 的 consumeLastAction() 清空，避免被重放
     */
    fun bindState(
        state: PagingUiState<T>,
        submitList: (data: List<T>, onCommit: () -> Unit) -> Unit
    ): PagingUiState.LastAction? {
        // 是否需要展示整页错误态：数据为空 且 最近一次刷新明确失败了。
        // 把这个判断提到最前面、一次性决定 content/empty/error 三态中的哪一个，
        // 而不是先按 data.isEmpty() 切一次 toEmpty()，再在下面处理 lastAction 时
        // 又被 toError() 覆盖一次——避免这种"必须依赖代码顺序才能得到正确结果"的隐式依赖
        val isErrorState = state.data.isEmpty() &&
                (state.lastAction as? PagingUiState.LastAction.RefreshResult)?.success == false
        
        // 引用比较（===）而非内容比较：data class 的 copy() 在没有显式修改 data 字段时，
        // 会直接复用原来的 List 引用，不会重新创建一份新列表，所以可以用简单高效的
        // 引用比较判断"这次的 data 是否和上次完全相同"。这个去重收在 Controller 内部，
        // 而不是要求每个调用方各自维护一份 lastSubmittedData——避免每个接入这套骨架的
        // 页面都要重复写同样的模板代码
        val dataChanged = state.data !== lastSubmittedData
        if (dataChanged) {
            lastSubmittedData = state.data
            pendingCommit = true
        }
        //当数据为空时，不允许加载更多，只能通过刷新获取新数据
        if (state.data.isEmpty()){
            adapterHelper?.trailingLoadState = LoadState.None
        }else{
            //当数据不为空时，不管是否还有数据，因为下方会正确重新设置，此时设置只是为了让他能执行loadMore，避免异常bug导致不能执行loadmore
            adapterHelper?.trailingLoadState = LoadState.NotLoading(false)
        }
        when {
            isErrorState -> {
                msv.toError()
                // 错误态下列表内容通常没有意义展示，但仍然按 dataChanged 决定要不要
                // 真的调用 submitList，避免无意义的重复提交
                if (dataChanged) {
                    submitList(state.data)  { pendingCommit = false }
                }
            }
            
            state.data.isEmpty() -> {
                msv.toEmpty(true)
                if (dataChanged) {
                    submitList(state.data)  { pendingCommit = false }
                }
            }
            
            else -> {
                refreshLayout.setEnableRefresh(true)
                
                if (dataChanged) {
                    // commitCallback 会在 AsyncListDiffer 后台 diff 计算完成、
                    // notifyItemRangeInserted 等回调真正执行完毕之后，在主线程被调用。
                    // 只有到了这一刻，RecyclerView 的 adapter 才真正持有完整的最新数据，
                    // 这时候再让 MultiStateView 切到 content 态、RecyclerView 变为可见，
                    // 才会是"一次性按最终数据布局"，不会经历"先以旧数据布局一次，
                    // 再插入/更新差异"这个会导致滚动位置调整的中间状态。
                    //
                    // 这个时序约束是硬性的：toContent() 绝不能在 dataChanged 分支里
                    // 被立即调用，必须等待 submitList 的 commitCallback 真正触发
                    submitList(state.data) {
                        pendingCommit = false
                        msv.toContent()
                    }
                } else if (!pendingCommit && msv.viewState != MultiStateView.VIEW_STATE_CONTENT) {
                    // 只有在“确实已经 commit 完成”的前提下，才允许这个快速路径直接切态，
                    // 否则必须老老实实等在飞行中的那次 submitList 的 commitCallback
                    msv.toContent()
                }
                // 数据没变 且 已经是 content 态：什么都不用做，
                // 避免每次仅仅因为 lastAction 被清空就重复调用一次 toContent()
            }
        }
        
        // isRefreshing 为 true：说明刷新请求仍在进行中——可能是用户刚触发的，
        // 也可能是 Activity 在请求完成前被重建、现在需要把动画状态恢复出来
        // （viewModelScope 不会因重建而取消，请求本身仍在正常进行）。
        // autoRefresh() 是不经过手势下拉、用代码方式让布局进入"正在刷新"视觉状态的方法，
        // 不会重复触发 setRefreshListener
        if (state.isRefreshing) {
            refreshLayout.autoRefresh()
        }
        
        // isLoadingMore 同理：让加载更多的转圈动画在 Activity 重建后能重新显示出来
        if (state.isLoadingMore) {
            adapterHelper?.trailingLoadState = LoadState.Loading
        }
        
        // 只有当"确实进入了错误态"，才需要考虑要不要在错误态下依然允许下拉——
        // 这个值最终取决于 setup() 时探测到的实际视图层级关系
        var errorButAllowPull = false
        
        // lastAction 记录的是"最近一次操作刚完成时"的结果，只应该在这里驱动一次通用反馈
        // （结束动画/切换状态），处理完之后要由调用方调用 consumeLastAction() 清空，
        // 避免重建后被同一个结果重放一遍
        when (val action = state.lastAction) {
            is PagingUiState.LastAction.RefreshResult -> {
                if (action.success) {
                    refreshLayout.onRefreshSuccess()
                } else {
                    errorButAllowPull = isErrorState && isRefreshLayoutVisibleInErrorState
                    refreshLayout.onRefreshFailed()
                }
            }
            
            is PagingUiState.LastAction.LoadMoreResult -> {
                adapterHelper?.trailingLoadState = if (action.success) {
                    // hasMore 语义"是否还有更多"与 NotLoading(Boolean) 语义
                    // "是否已到达分页末尾"刚好相反，这里取反
                    LoadState.NotLoading(!action.hasMore)
                } else {
                    LoadState.Error(Exception("加载更多失败"))
                }
            }
            
            else -> Unit // Custom 类型（包括业务层的 DeleteAction）和 null 都不在这里处理，原样透传给调用方
        }
        
        // 加载更多期间禁用下拉刷新；一旦不再处于加载更多状态（无论成功、失败，
        // 还是因为跟刷新互斥而被跳过），立刻恢复；错误态下如果探测到 refreshLayout
        // 依然可见，也要允许下拉手势生效（errorButAllowPull）
        refreshLayout.setEnableRefresh(!state.isLoadingMore || errorButAllowPull)
        
        return state.lastAction
    }
}