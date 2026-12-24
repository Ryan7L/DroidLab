package per.goweii.wanandroid.feature.mine.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentCollectionArticleBinding
import per.goweii.wanandroid.feature.mine.adapter.CollectedArticleAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionArticleUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionArticleViewModel
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 我的收藏-文章列表 Fragment（Kotlin + MVVM + BRVAH 4 + 本地刷新分页）。
 */
class CollectionArticleFragment :
    BaseBindingFragment<FragmentCollectionArticleBinding>(FragmentCollectionArticleBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private val viewModel by viewModels<CollectionArticleViewModel> {
        viewModelFactory { CollectionArticleViewModel(appContainer.collectionRepository) }
    }

    private var pageVisible: Boolean = false

    override fun initView(savedInstanceState: Bundle?) {
        with(binding.srl) {
            setEnablePureScrollMode(false)
            setEnableRefresh(true)
            setEnableLoadMore(false)
            setEnableAutoLoadMore(true)
            setEnableLoadMoreWhenContentNotFull(false)
            setEnableFooterFollowWhenNoMoreData(true)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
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
        binding.rv.adapter = CollectedArticleAdapter(onUncollect = viewModel::uncollect)

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as CollectedArticleAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitCollected(state.items, state.uncollectingIds)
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
                is CollectionArticleUiEvent.Error -> {
                    event.collectId?.let(adapter::restoreCollection)
                    ToastMaker.showShort(event.message)
                }
            }
        }
    }

    override fun loadData() {
        if (pageVisible) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        pageVisible = menuVisible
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
        fun create(): CollectionArticleFragment = CollectionArticleFragment()
    }
}
