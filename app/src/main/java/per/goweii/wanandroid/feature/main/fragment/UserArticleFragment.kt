package per.goweii.wanandroid.feature.main.fragment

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
import per.goweii.refactory.ui.state.PageViewState
import per.goweii.refactory.ui.viewmodel.ArticlePageUiEvent
import per.goweii.wanandroid.R
import per.goweii.wanandroid.common.Config
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentUserArticleBinding
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.main.viewmodel.UserArticleViewModel
import per.goweii.wanandroid.utils.MultiStateUtils
import per.goweii.wanandroid.utils.RvScrollTopUtils

/**
 * 广场文章列表页（Kotlin + MVVM + BRVAH 4 + 本地刷新库分页）。
 */
class UserArticleFragment :
    BaseBindingFragment<FragmentUserArticleBinding>(FragmentUserArticleBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private val viewModel by viewModels<UserArticleViewModel> {
        viewModelFactory { UserArticleViewModel(appContainer.articleRepository) }
    }

    private var lastTitleClickTime: Long = 0L
    private var tabVisible: Boolean = false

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
        binding.abc.titleTextView.setOnClickListener {
            val now = System.currentTimeMillis()
            if (now - lastTitleClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                RvScrollTopUtils.smoothScrollTop(binding.rv)
            }
            lastTitleClickTime = now
        }
        binding.abc.setOnRightIconClickListener {
            ShareArticleActivity.start(requireContext())
        }

        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = ArticleListAdapter(viewModel::toggleCollect)

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }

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
    }

    override fun loadData() {
        if (tabVisible) viewModel.loadInitialIfNeeded()
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        tabVisible = menuVisible
        if (menuVisible && view != null) viewModel.loadInitialIfNeeded()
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
        fun create(): UserArticleFragment = UserArticleFragment()
    }
}
