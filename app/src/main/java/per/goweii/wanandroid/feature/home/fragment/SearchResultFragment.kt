package per.goweii.wanandroid.feature.home.fragment

import android.os.Bundle
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.FragmentSearchResultBinding
import per.goweii.wanandroid.feature.home.viewmodel.SearchCommand
import per.goweii.wanandroid.feature.home.viewmodel.SearchResultViewModel
import per.goweii.wanandroid.feature.home.viewmodel.SearchViewModel
import per.goweii.wanandroid.ui.list.bindArticleList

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
            // 搜索页专属：保留触底回弹与嵌套滚动，以及输入法/键盘场景下的下拉行为。
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            setEnablePureScrollMode(false)
        }
        viewLifecycleOwner.bindArticleList(binding.rv, binding.srl, binding.msv, viewModel)
    }

    override fun observeState() {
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
