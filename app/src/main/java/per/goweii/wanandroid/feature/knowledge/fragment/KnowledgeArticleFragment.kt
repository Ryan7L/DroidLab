package per.goweii.wanandroid.feature.knowledge.fragment

import android.os.Bundle
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.FragmentKnowledgeArticleBinding
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleHostViewModel
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleViewModel
import per.goweii.wanandroid.ui.list.bindArticleList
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
        viewLifecycleOwner.bindArticleList(binding.rv, binding.srl, binding.msv, viewModel)
    }

    override fun observeState() {
        collectWhenStarted(hostViewModel.scrollTopEvents) { targetPos ->
            if (targetPos == tabPosition && view != null) {
                RvScrollTopUtils.smoothScrollTop(binding.rv)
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
