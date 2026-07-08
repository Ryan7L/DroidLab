package com.ryan.devdroid.common.core.pagin

import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.chad.library.adapter4.QuickAdapterHelper
import com.chad.library.adapter4.loadState.LoadState
import com.chad.library.adapter4.loadState.trailing.TrailingLoadStateAdapter
import com.kennyc.view.MultiStateView
import com.ryan.devdroid.common.ext.onRefreshFailed
import com.ryan.devdroid.common.ext.onRefreshSuccess
import com.ryan.devdroid.common.ext.setErrorAndEmptyClickListener
import com.ryan.devdroid.common.ext.setRefreshListener
import com.ryan.devdroid.common.ext.toContent
import com.ryan.devdroid.common.ext.toEmpty
import com.ryan.devdroid.common.ext.toError
import com.ryan.devdroid.common.ext.toLoading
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
    private var adapterHelper: QuickAdapterHelper? = null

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
        // 明确初始状态为"没有更多"，避免空列表时末尾出现多余的加载态占位视图
        adapterHelper?.trailingLoadState = LoadState.NotLoading(false)

        msv.setErrorAndEmptyClickListener {
            msv.toLoading()
            onRetryClick()
        }
    }

    /**
     * 把最新的 [PagingUiState] 应用到这套 UI 组件上。
     *
     * @param submitList 交给调用方执行真正的 `adapter.submitList(data, onCommit)`，
     *                    Controller 本身不持有 adapter 引用，避免和 [setup] 传入的类型耦合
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

        when {
            isErrorState -> {
                msv.toError()
                submitList(state.data) {}
            }

            state.data.isEmpty() -> {
                msv.toEmpty()
                submitList(state.data) {}
            }

            else -> {
                refreshLayout.setEnableRefresh(true)
                submitList(state.data) {
                    // 等 DiffUtil 异步计算 + 真正 notify 完成后，再切到 content 态，
                    // 避免"先按 0 条布局一次，再插入 N 条"导致的滚动位置抖动
                    msv.toContent()
                }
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
        // 这个值最终取决于实际探测到的视图层级关系
        var errorButAllowPull = false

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

            else -> Unit // Custom 类型（包括 DeleteAction）和 null 都不在这里处理，原样透传给调用方
        }

        refreshLayout.setEnableRefresh(!state.isLoadingMore || errorButAllowPull)

        return state.lastAction
    }
}