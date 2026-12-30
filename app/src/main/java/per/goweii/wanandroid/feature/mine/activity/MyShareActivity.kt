package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.ui.viewmodel.ArticlePageUiEvent
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import androidx.recyclerview.widget.SimpleItemAnimator
import android.content.Context
import androidx.recyclerview.widget.LinearLayoutManager
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.ActivityMyShareBinding
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.mine.adapter.MyShareAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.MyShareUiState
import per.goweii.wanandroid.feature.mine.viewmodel.MyShareViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.ShareAuditFilter
import per.goweii.wanandroid.ui.motion.FilterChipMotion
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.configurePagedRefresh
import per.goweii.wanandroid.ui.util.setOnDoubleClickListener
import per.goweii.wanandroid.ui.util.setupLinearList
import per.goweii.wanandroid.ui.util.syncLoadMoreState

/**
 * 我的分享文章列表页（M3 设计对齐版：顶部 +分享 胶囊 + 3 列统计卡 + 审核状态筛选 + 悬浮扩展 FAB）。
 */
class MyShareActivity :
    BaseBindingActivity<ActivityMyShareBinding>(ActivityMyShareBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private val viewModel by viewModels<MyShareViewModel> {
        viewModelFactory {
            MyShareViewModel(
                collectionRepository = appContainer.collectionRepository,
                articleRepository = appContainer.articleRepository,
            )
        }
    }

    private val motion by lazy { UiMotion(this) }
    private var latestState: MyShareUiState = MyShareUiState()
    private val filters by lazy {
        mapOf(
            ShareAuditFilter.ALL to FilterChipMotion(binding.chipAll, emphasize = true),
            ShareAuditFilter.PASSED to FilterChipMotion(binding.chipPassed, emphasize = true),
            ShareAuditFilter.PENDING to FilterChipMotion(binding.chipPending, emphasize = true),
        )
    }

    override fun initView(savedInstanceState: Bundle?) {
        val baseFabMargin = (binding.fabShare.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0
        ViewCompat.setOnApplyWindowInsetsListener(binding.fabShare) { view, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            view.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = baseFabMargin + navBottom
            }
            insets
        }

        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        val openShare: (android.view.View) -> Unit = { ShareArticleActivity.start(this) }
        binding.btnShareTop.setOnClickListener(openShare)
        binding.fabShare.setOnClickListener(openShare)
        binding.tvTitle.setOnDoubleClickListener { ScrollTopHelper.smoothScrollTop(binding.rv) }

        binding.chipAll.setOnClickListener { viewModel.setFilter(ShareAuditFilter.ALL) }
        binding.chipPassed.setOnClickListener { viewModel.setFilter(ShareAuditFilter.PASSED) }
        binding.chipPending.setOnClickListener { viewModel.setFilter(ShareAuditFilter.PENDING) }

        binding.srl.configurePagedRefresh(
            owner = this,
            onRefresh = viewModel::refreshForPageRequest,
            onLoadMore = viewModel::loadMoreForPageRequest,
        )
        binding.rv.setupLinearList(
            MyShareAdapter(
                onCollect = viewModel::toggleCollect,
                onDelete = viewModel::deleteShare,
            ),
        )
        MultiStateHelper.setEmptyClick(binding.msv) {
            if (latestState.isFilteredEmptyWithMore) {
                viewModel.loadMore()
            } else {
                viewModel.retry()
            }
        }
        MultiStateHelper.setErrorClick(binding.msv) { viewModel.retry() }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as MyShareAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            latestState = state
            renderStatsAndChips(state)
            adapter.submitArticles(state.filteredItems, state.collecting)
            val hasItems = state.items.isNotEmpty()
            binding.srl.syncLoadMoreState(
                hasItems = hasItems,
                hasMore = state.hasMore,
                enableLoadMore = hasItems,
            )
            if (state.viewState == per.goweii.wanandroid.ui.state.PageViewState.EMPTY) {
                MultiStateHelper.toEmpty(
                    binding.msv,
                    force = true,
                    text = getString(
                        if (state.isFilteredEmptyWithMore) {
                            R.string.share_filter_empty_load_more
                        } else {
                            R.string.nothing
                        },
                    ),
                )
            } else {
                binding.msv.renderPageState(state.viewState)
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
        viewModel.loadInitialIfNeeded()
    }

    private fun renderStatsAndChips(state: MyShareUiState) {
        val total = state.displayTotalCount
        val passed = state.passedCount
        val pending = state.pendingCount
        binding.tvStatTotal.text = total.toString()
        binding.tvStatPassed.text = if (state.isPartialStats) "$passed+" else passed.toString()
        binding.tvStatPending.text = if (state.isPartialStats) "$pending+" else pending.toString()

        binding.chipAll.text = getString(R.string.share_filter_all_fmt, total)
        binding.chipPassed.text = getString(R.string.share_filter_passed_fmt, passed)
        binding.chipPending.text = getString(R.string.share_filter_pending_fmt, pending)

        val animate = motion.enabled
        filters.forEach { (filter, chip) -> chip.select(filter == state.filter, animate) }
    }

    override fun onStop() {
        filters.values.forEach { it.settle() }
        super.onStop()
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, MyShareActivity::class.java))
        }
    }
}
