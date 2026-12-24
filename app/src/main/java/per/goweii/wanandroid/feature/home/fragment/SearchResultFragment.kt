package per.goweii.wanandroid.feature.home.fragment

import android.os.Bundle
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.adapter.ArticleListAdapter
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.ui.viewmodel.ArticlePageUiEvent
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentSearchResultBinding
import per.goweii.wanandroid.feature.home.viewmodel.SearchCommand
import per.goweii.wanandroid.feature.home.viewmodel.SearchResultViewModel
import per.goweii.wanandroid.feature.home.viewmodel.SearchViewModel
import per.goweii.wanandroid.ui.state.MultiStateUtils

/**
 * 搜索结果文章列表 Fragment（Kotlin + MVVM + BRVAH 4 `ArticleListAdapter` + 本地刷新分页）。
 */
class SearchResultFragment :
    BaseBindingFragment<FragmentSearchResultBinding>(FragmentSearchResultBinding::inflate) {

    private val searchViewModel by activityViewModels<SearchViewModel>()
    private val viewModel by viewModels<SearchResultViewModel> {
        viewModelFactory {
            SearchResultViewModel(
                searchRepository = appContainer.searchRepository,
                articleRepository = appContainer.articleRepository,
            )
        }
    }

    override fun initView(savedInstanceState: Bundle?) {
        with(binding.srl) {
            setEnableAutoLoadMore(true)
            setEnableLoadMoreWhenContentNotFull(false)
            setEnableFooterFollowWhenNoMoreData(true)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            setEnablePureScrollMode(false)
            setEnableRefresh(true)
            setEnableLoadMore(false)
            bindPageRequests(viewLifecycleOwner) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    viewModel.loadMoreForPageRequest()
                }
            }
        }

        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = ArticleListAdapter(
            onCollect = { article, collect -> viewModel.toggleCollect(article, collect) },
        )

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as ArticleListAdapter

        collectWhenStarted(searchViewModel.commands) { command ->
            when (command) {
                is SearchCommand.ExecuteSearch -> viewModel.search(command.keyword)
                SearchCommand.ClearResult -> viewModel.clear()
            }
        }

        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitArticles(state.items, state.collecting)
            val hasItems = state.items.isNotEmpty()
            binding.srl.setEnableLoadMore(hasItems)
            if (binding.srl.currentSnapshot().isFullyIdle) {
                binding.srl.setNoMoreData(hasItems && !state.hasMore)
            }
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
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

    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }

    companion object {
        @JvmStatic
        fun create(): SearchResultFragment = SearchResultFragment()
    }
}
