package per.goweii.wanandroid.feature.knowledge.fragment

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
import per.goweii.wanandroid.databinding.FragmentKnowledgeArticleBinding
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleHostViewModel
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleViewModel
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 知识体系二级分类文章分页列表页（Kotlin + MVVM + BRVAH 4 + 本地刷新库分页）。
 */
class KnowledgeArticleFragment :
    BaseBindingFragment<FragmentKnowledgeArticleBinding>(FragmentKnowledgeArticleBinding::inflate) {

    private val chapterId: Int
        get() = arguments?.getInt(ARG_CHAPTER_ID, -1) ?: -1

    private val tabPosition: Int
        get() = arguments?.getInt(ARG_POSITION, -1) ?: -1

    private val viewModel by viewModels<KnowledgeArticleViewModel> {
        viewModelFactory {
            KnowledgeArticleViewModel(
                chapterId = chapterId,
                knowledgeRepository = appContainer.knowledgeRepository,
                articleRepository = appContainer.articleRepository,
            )
        }
    }

    private val hostViewModel by activityViewModels<KnowledgeArticleHostViewModel> {
        viewModelFactory { KnowledgeArticleHostViewModel(appContainer.knowledgeRepository) }
    }

    override fun initView(savedInstanceState: Bundle?) {
        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = ArticleListAdapter(viewModel::toggleCollect)
        MultiStateUtils.setEmptyAndErrorClick(binding.msv) { viewModel.retry() }
        with(binding.srl) {
            setEnableRefresh(true)
            setEnableLoadMore(false)
            setEnableAutoLoadMore(true)
            setEnableLoadMoreWhenContentNotFull(false)
            setEnableFooterFollowWhenNoMoreData(true)
            bindPageRequests(viewLifecycleOwner) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    viewModel.loadMoreForPageRequest()
                }
            }
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as ArticleListAdapter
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
        collectWhenStarted(hostViewModel.scrollTopEvents) { targetPos ->
            if (targetPos == tabPosition && view != null) {
                RvScrollTopUtils.smoothScrollTop(binding.rv)
            }
        }
    }

    override fun loadData() {
        if (isMenuVisible) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        if (menuVisible && view != null) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }

    companion object {
        private const val ARG_CHAPTER_ID = "chapter_id"
        private const val ARG_POSITION = "position"

        @JvmStatic
        fun create(chapterId: Int, position: Int): KnowledgeArticleFragment =
            KnowledgeArticleFragment().apply {
                arguments = Bundle(2).apply {
                    putInt(ARG_CHAPTER_ID, chapterId)
                    putInt(ARG_POSITION, position)
                }
            }
    }
}
