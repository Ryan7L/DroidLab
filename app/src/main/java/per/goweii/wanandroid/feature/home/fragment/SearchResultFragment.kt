package per.goweii.wanandroid.feature.home.fragment

import android.os.Bundle
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.FragmentSearchResultBinding
import per.goweii.wanandroid.feature.home.viewmodel.SearchCommand
import per.goweii.wanandroid.feature.home.viewmodel.SearchResultViewModel
import per.goweii.wanandroid.feature.home.viewmodel.SearchViewModel
import per.goweii.wanandroid.ui.adapter.ArticleAdapter
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.ui.util.observePagedArticleState
import per.goweii.wanandroid.ui.util.setupPagedArticleList

/**
 * 搜索结果文章列表 Fragment（M3 视觉重构版：复用共享 [ArticleAdapter] 与分页刷新配置）。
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
    
    private lateinit var articleAdapter: ArticleAdapter
    
    override fun initView(savedInstanceState: Bundle?) {
        articleAdapter = ArticleAdapter(onCollect = viewModel::toggleCollect)
        setupPagedArticleList(
            recyclerView = binding.rv,
            refreshLayout = binding.srl,
            multiStateView = binding.msv,
            adapter = articleAdapter,
            viewModel = viewModel,
            applyBottomInsets = false,
        )
    }
    
    override fun observeState() {
        observePagedArticleState(
            viewModel = viewModel,
            refreshLayout = binding.srl,
            multiStateView = binding.msv,
            submitArticles = articleAdapter::submitArticles,
            restoreCollection = articleAdapter::restoreCollection,
        )
        collectWhenStarted(searchViewModel.commands) { command ->
            when (command) {
                is SearchCommand.ExecuteSearch -> viewModel.search(command.keyword)
                SearchCommand.ClearResult -> viewModel.clear()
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
