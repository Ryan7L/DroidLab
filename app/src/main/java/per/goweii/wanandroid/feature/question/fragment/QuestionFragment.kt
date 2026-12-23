package per.goweii.wanandroid.feature.question.fragment

import android.os.Bundle
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.refactory.base.BaseBindingFragment
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.di.viewModelFactory
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.refactory.ui.adapter.ArticleListAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentQuestionBinding
import per.goweii.wanandroid.feature.question.viewmodel.PageViewState
import per.goweii.wanandroid.feature.question.viewmodel.QuestionUiEvent
import per.goweii.wanandroid.feature.question.viewmodel.QuestionViewModel
import per.goweii.wanandroid.utils.MultiStateUtils
import per.goweii.wanandroid.utils.RvScrollTopUtils

class QuestionFragment : BaseBindingFragment<FragmentQuestionBinding>(FragmentQuestionBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private val viewModel by viewModels<QuestionViewModel> {
        viewModelFactory { QuestionViewModel(appContainer.articleRepository) }
    }

    override fun applyInsets() {
        // MainFragment 的浮层底栏包含系统导航栏。列表末项和独立 Footer 都要避让。
        val barHeight = resources.getDimensionPixelSize(R.dimen.bottom_bar_height)
        val list = binding.rv
        val refresh = binding.srl
        ViewCompat.setOnApplyWindowInsetsListener(refresh) { _, insets ->
            val bottom = barHeight + insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            list.updatePadding(bottom = bottom)
            refresh.setFooterInsetStartPx(bottom)
            insets
        }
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
                if (request.isRefresh) viewModel.refreshForPageRequest()
                else viewModel.loadMoreForPageRequest()
            }
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as ArticleListAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitArticles(state.items, state.collecting)
            val hasItems = state.items.isNotEmpty()
            binding.srl.setEnableLoadMore(hasItems)
            // 手势发起的请求由 KTX 凭证收尾。仅在空闲时同步首屏、登录或视图重建后的分页状态。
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
                is QuestionUiEvent.Error -> {
                    event.articleId?.let(adapter::restoreCollection)
                    ToastMaker.showShort(event.message)
                }
            }
        }
    }

    // 旧主容器会一次创建全部 Tab，首次选中时才发起问答请求。
    override fun loadData() {
        if (isMenuVisible) viewModel.loadInitialIfNeeded()
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        if (menuVisible && view != null) viewModel.loadInitialIfNeeded()
    }

    override fun scrollTop() {
        if (view != null) RvScrollTopUtils.smoothScrollTop(binding.rv)
    }

    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }

    companion object {
        @JvmStatic fun create() = QuestionFragment()
    }
}
