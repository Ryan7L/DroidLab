package per.goweii.wanandroid.feature.wxarticle.fragment

import android.os.Bundle
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.refactory.base.BaseBindingFragment
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.di.viewModelFactory
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.refactory.ui.adapter.ArticleListAdapter
import per.goweii.refactory.ui.state.PageViewState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentWxArticleBinding
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxArticleUiEvent
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxArticleViewModel
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxViewModel
import per.goweii.wanandroid.utils.MultiStateUtils
import per.goweii.wanandroid.utils.RvScrollTopUtils

/**
 * 单个公众号文章分页列表页（Kotlin + MVVM + BRVAH 4 + 本地刷新库分页）。
 */
class WxArticleFragment :
    BaseBindingFragment<FragmentWxArticleBinding>(FragmentWxArticleBinding::inflate) {

    private val chapterId: Int
        get() = arguments?.getInt(ARG_CHAPTER_ID, -1) ?: -1

    private val tabPosition: Int
        get() = arguments?.getInt(ARG_POSITION, -1) ?: -1

    private val viewModel by viewModels<WxArticleViewModel> {
        viewModelFactory {
            WxArticleViewModel(
                chapterId = chapterId,
                wxArticleRepository = appContainer.wxArticleRepository,
                articleRepository = appContainer.articleRepository,
            )
        }
    }

    override fun applyInsets() {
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
                is WxArticleUiEvent.Error -> {
                    event.articleId?.let(adapter::restoreCollection)
                    ToastMaker.showShort(event.message)
                }
            }
        }
        val parentWxFragment = parentFragment as? WxFragment ?: return
        val parentViewModel = ViewModelProvider(parentWxFragment)[WxViewModel::class.java]
        collectWhenStarted(parentViewModel.scrollTopEvents) { targetPos ->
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
        fun create(chapterId: Int, position: Int): WxArticleFragment =
            WxArticleFragment().apply {
                arguments = Bundle(2).apply {
                    putInt(ARG_CHAPTER_ID, chapterId)
                    putInt(ARG_POSITION, position)
                }
            }
    }
}
