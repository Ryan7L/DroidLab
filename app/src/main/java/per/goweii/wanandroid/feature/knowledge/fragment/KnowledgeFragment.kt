package per.goweii.wanandroid.feature.knowledge.fragment

import android.os.Bundle
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import per.goweii.refactory.base.BaseBindingFragment
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.di.viewModelFactory
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.refactory.ui.state.PageViewState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding
import per.goweii.wanandroid.feature.knowledge.activity.KnowledgeArticleActivity
import per.goweii.wanandroid.feature.knowledge.adapter.KnowledgeAdapter
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeUiEvent
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeViewModel
import per.goweii.wanandroid.utils.MultiStateUtils
import per.goweii.wanandroid.utils.RvScrollTopUtils

/**
 * 知识体系目录 Tab 页面（Kotlin + MVVM + StateFlow + BRVAH 4）。
 */
class KnowledgeFragment :
    BaseBindingFragment<FragmentKnowledgeNavigationChildBinding>(FragmentKnowledgeNavigationChildBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private val viewModel by viewModels<KnowledgeViewModel> {
        viewModelFactory { KnowledgeViewModel(appContainer.knowledgeRepository) }
    }

    override fun applyInsets() {
        val barHeight = resources.getDimensionPixelSize(R.dimen.bottom_bar_height)
        val list = binding.rv
        ViewCompat.setOnApplyWindowInsetsListener(list) { view, insets ->
            val bottom = barHeight + insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            view.updatePadding(bottom = bottom)
            insets
        }
    }

    override fun initView(savedInstanceState: Bundle?) {
        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = KnowledgeAdapter { chapter, childIndex ->
            KnowledgeArticleActivity.start(requireContext(), chapter, childIndex)
        }
        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as KnowledgeAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitList(state.items)
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is KnowledgeUiEvent.Error -> ToastMaker.showShort(event.message)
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

    override fun scrollTop() {
        if (view != null) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }

    companion object {
        @JvmStatic
        fun create(): KnowledgeFragment = KnowledgeFragment()
    }
}
