package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.ui.viewmodel.ArticlePageUiEvent
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.ActivityMineShareBinding
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.mine.adapter.MineShareArticleAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.MineShareViewModel
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 我的分享文章列表页（Kotlin + MVVM + BRVAH 4 + 侧滑删除 + 本地刷新分页）。
 */
class MineShareActivity :
    BaseBindingActivity<ActivityMineShareBinding>(ActivityMineShareBinding::inflate) {

    private val viewModel by viewModels<MineShareViewModel> {
        viewModelFactory {
            MineShareViewModel(
                collectionRepository = appContainer.collectionRepository,
                articleRepository = appContainer.articleRepository,
            )
        }
    }

    private var lastTitleClickTime: Long = 0L

    override fun initView(savedInstanceState: Bundle?) {
        binding.abc.rightView.setOnClickListener {
            ShareArticleActivity.start(this)
        }
        binding.abc.titleView.setOnClickListener {
            val now = System.currentTimeMillis()
            if (now - lastTitleClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                RvScrollTopUtils.smoothScrollTop(binding.rv)
            }
            lastTitleClickTime = now
        }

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
            bindPageRequests(this@MineShareActivity) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    viewModel.loadMoreForPageRequest()
                }
            }
        }

        binding.rv.layoutManager = LinearLayoutManager(this)
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = MineShareArticleAdapter(
            onCollect = { article, collect -> viewModel.toggleCollect(article, collect) },
            onDelete = { article -> viewModel.deleteShare(article) },
        )

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as MineShareArticleAdapter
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
        viewModel.loadInitialIfNeeded()
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, MineShareActivity::class.java))
        }
    }
}
