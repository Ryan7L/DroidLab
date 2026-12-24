package per.goweii.wanandroid.feature.project.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModelProvider
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.FragmentCategoryArticleListBinding
import per.goweii.wanandroid.feature.project.viewmodel.ProjectArticleViewModel
import per.goweii.wanandroid.feature.project.viewmodel.ProjectViewModel
import per.goweii.wanandroid.ui.list.bindArticleList
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 单个项目分类下的文章分页列表页（Kotlin + MVVM + BRVAH 4 + 本地刷新库分页）。
 */
class ProjectArticleFragment :
    BaseBindingFragment<FragmentCategoryArticleListBinding>(FragmentCategoryArticleListBinding::inflate) {

    private val chapterId: Int
        get() = arguments?.getInt(ARG_CHAPTER_ID, -1) ?: -1

    private val tabPosition: Int
        get() = arguments?.getInt(ARG_POSITION, -1) ?: -1

    private val viewModel by viewModels<ProjectArticleViewModel> {
        viewModelFactory {
            ProjectArticleViewModel(
                chapterId = chapterId,
                projectRepository = appContainer.projectRepository,
                articleRepository = appContainer.articleRepository,
            )
        }
    }

    override fun initView(savedInstanceState: Bundle?) {
        viewLifecycleOwner.bindArticleList(binding.rv, binding.srl, binding.msv, viewModel)
    }

    override fun observeState() {
        val parentProjectFragment = parentFragment as? ProjectFragment ?: return
        val parentViewModel = ViewModelProvider(parentProjectFragment)[ProjectViewModel::class.java]
        collectWhenStarted(parentViewModel.scrollTopEvents) { targetPos ->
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
        fun create(chapterId: Int, position: Int): ProjectArticleFragment =
            ProjectArticleFragment().apply {
                arguments = Bundle(2).apply {
                    putInt(ARG_CHAPTER_ID, chapterId)
                    putInt(ARG_POSITION, position)
                }
            }
    }
}
