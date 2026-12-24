package per.goweii.wanandroid.ui.list

import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.adapter.ArticleListAdapter
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.ui.state.MultiStateView
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.viewmodel.ArticlePageUiEvent
import per.goweii.wanandroid.ui.viewmodel.PagedArticleViewModel

/** 只用于无头部的标准文章列表。页面负责首次加载、回顶和 onDestroyView 解绑。 */
internal fun LifecycleOwner.bindArticleList(
    list: RecyclerView,
    refresh: SmartRefreshLayout,
    states: MultiStateView,
    viewModel: PagedArticleViewModel,
) {
    val adapter = ArticleListAdapter(viewModel::toggleCollect)
    list.layoutManager = LinearLayoutManager(list.context)
    (list.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
    list.adapter = adapter
    MultiStateUtils.setEmptyAndErrorClick(states) { viewModel.retry() }
    refresh.setEnableRefresh(true)
    refresh.setEnableLoadMore(false)
    refresh.setEnableAutoLoadMore(true)
    refresh.setEnableLoadMoreWhenContentNotFull(false)
    refresh.setEnableFooterFollowWhenNoMoreData(true)
    refresh.bindPageRequests(this) { request ->
        if (request.isRefresh) viewModel.refreshForPageRequest() else viewModel.loadMoreForPageRequest()
    }

    collectWhenStarted(viewModel.uiState) { state ->
        adapter.submitArticles(state.items, state.collecting)
        val hasItems = state.items.isNotEmpty()
        refresh.setEnableLoadMore(hasItems)
        if (refresh.currentSnapshot().isFullyIdle) {
            refresh.setNoMoreData(hasItems && !state.hasMore)
        }
        states.renderPageState(state.viewState)
    }
    collectWhenStarted(viewModel.uiEvents) { event ->
        when (event) {
            is ArticlePageUiEvent.Error -> {
                event.articleId?.let(adapter::restoreCollection)
                ToastMaker.showShort(event.message)
            }
        }
    }
}
