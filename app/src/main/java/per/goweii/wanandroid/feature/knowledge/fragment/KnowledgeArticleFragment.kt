package per.goweii.wanandroid.feature.knowledge.fragment

import android.os.Bundle
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.PageRefreshListBinding
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleHostViewModel
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleViewModel
import per.goweii.wanandroid.ui.adapter.ArticleAdapter
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.observePagedArticleState
import per.goweii.wanandroid.ui.util.setupPagedArticleList

/**
 * 知识体系二级分类文章分页列表页（M3 卡片列表 + BRVAH 4 + 本地刷新库分页）。
 */
class KnowledgeArticleFragment :
    BaseBindingFragment<PageRefreshListBinding>(PageRefreshListBinding::inflate) {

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

    private lateinit var articleAdapter: ArticleAdapter

    override fun initView(savedInstanceState: Bundle?) {
        articleAdapter = ArticleAdapter(
            enableCategoryClick = false,
            onCollect = viewModel::toggleCollect,
        )
        setupPagedArticleList(
            recyclerView = binding.rv,
            refreshLayout = binding.srl,
            multiStateView = binding.msv,
            adapter = articleAdapter,
            viewModel = viewModel,
            applyBottomInsets = true,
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
        collectWhenStarted(hostViewModel.scrollTopEvents) { targetPos ->
            if (targetPos == tabPosition && view != null) {
                ScrollTopHelper.smoothScrollTop(binding.rv)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadInitialIfNeeded()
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
