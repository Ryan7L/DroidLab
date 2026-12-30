package per.goweii.wanandroid.ui.util

import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.ktx.PageResult
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.MultiStateView
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.viewmodel.ArticlePageUiEvent
import per.goweii.wanandroid.ui.viewmodel.PagedArticleViewModel

/**
 * M3 列表页公共 UI 配置扩展：收敛重复的 SmartRefreshLayout、RecyclerView、状态页与双击回顶样板代码。
 */
fun SmartRefreshLayout.configurePagedRefresh(
    owner: LifecycleOwner,
    enableNestedScroll: Boolean = true,
    onRefresh: suspend () -> PageResult,
    onLoadMore: suspend () -> PageResult,
) {
    setEnablePureScrollMode(false)
    setEnableRefresh(true)
    setEnableLoadMore(false)
    setEnableAutoLoadMore(true)
    setEnableLoadMoreWhenContentNotFull(false)
    setEnableFooterFollowWhenNoMoreData(true)
    setEnableOverScrollBounce(true)
    setEnableOverScrollDrag(true)
    setEnableNestedScroll(enableNestedScroll)
    bindPageRequests(owner) { request ->
        if (request.isRefresh) onRefresh() else onLoadMore()
    }
}

fun SmartRefreshLayout.configureRefreshOnly(
    owner: LifecycleOwner,
    onRefresh: suspend () -> PageResult,
) {
    setEnablePureScrollMode(false)
    setEnableRefresh(true)
    setEnableLoadMore(false)
    setEnableAutoLoadMore(false)
    setEnableOverScrollBounce(true)
    setEnableOverScrollDrag(true)
    setEnableNestedScroll(true)
    bindPageRequests(owner) { request ->
        if (request.isRefresh) onRefresh() else PageResult.Cancelled
    }
}

fun SmartRefreshLayout.configurePureScroll() {
    setEnableRefresh(false)
    setEnableLoadMore(false)
    setEnablePureScrollMode(true)
    setEnableOverScrollBounce(true)
    setEnableOverScrollDrag(true)
    setEnableNestedScroll(true)
}

fun SmartRefreshLayout.syncLoadMoreState(
    hasItems: Boolean,
    hasMore: Boolean,
    enableLoadMore: Boolean = hasItems,
) {
    setEnableLoadMore(enableLoadMore)
    if (currentSnapshot().isFullyIdle) {
        setNoMoreData(hasItems && !hasMore)
    }
}

fun RecyclerView.setupLinearList(
    listAdapter: RecyclerView.Adapter<*>,
    applyBottomInsets: Boolean = true,
) {
    if (applyBottomInsets) {
        EdgeToEdgeUtils.applyContentInsets(this)
    }
    layoutManager = LinearLayoutManager(context)
    (itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
    adapter = listAdapter
}

/**
 * 为继承 [PagedArticleViewModel] 的 Fragment 统一配置列表、空错态重试与分页刷新（绑定 `viewLifecycleOwner`）。
 */
fun Fragment.setupPagedArticleList(
    recyclerView: RecyclerView,
    refreshLayout: SmartRefreshLayout,
    multiStateView: MultiStateView,
    adapter: RecyclerView.Adapter<*>,
    viewModel: PagedArticleViewModel,
    applyBottomInsets: Boolean = false,
) {
    recyclerView.setupLinearList(adapter, applyBottomInsets = applyBottomInsets)
    MultiStateHelper.setEmptyAndErrorClick(multiStateView) { viewModel.retry() }
    refreshLayout.configurePagedRefresh(
        owner = viewLifecycleOwner,
        onRefresh = viewModel::refreshForPageRequest,
        onLoadMore = viewModel::loadMoreForPageRequest,
    )
}

/**
 * 为继承 [PagedArticleViewModel] 的 Fragment 统一订阅列表状态与收藏失败回滚提示（绑定 `viewLifecycleOwner`）。
 */
fun Fragment.observePagedArticleState(
    viewModel: PagedArticleViewModel,
    refreshLayout: SmartRefreshLayout,
    multiStateView: MultiStateView,
    submitArticles: (items: List<ArticleModel>, collecting: Map<Int, Boolean>) -> Unit,
    restoreCollection: (articleId: Int) -> Unit,
) {
    collectWhenStarted(viewModel.uiState) { state ->
        submitArticles(state.items, state.collecting)
        refreshLayout.syncLoadMoreState(
            hasItems = state.items.isNotEmpty(),
            hasMore = state.hasMore,
        )
        multiStateView.renderPageState(state.viewState)
    }
    collectWhenStarted(viewModel.uiEvents) { event ->
        when (event) {
            is ArticlePageUiEvent.Error -> {
                event.articleId?.let(restoreCollection)
                ToastMaker.showShort(event.message)
            }
        }
    }
}

fun View.setOnDoubleClickListener(
    intervalMs: Long = Config.SCROLL_TOP_DOUBLE_CLICK_DELAY,
    onDoubleClick: () -> Unit,
) {
    var lastClickTime = 0L
    setOnClickListener {
        val now = System.currentTimeMillis()
        if (now - lastClickTime <= intervalMs) {
            lastClickTime = 0L
            onDoubleClick()
        } else {
            lastClickTime = now
        }
    }
}
