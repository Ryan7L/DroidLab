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
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.ActivityCoinRankBinding
import per.goweii.wanandroid.feature.home.activity.UserPageActivity
import per.goweii.wanandroid.feature.mine.adapter.CoinRankAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.CoinRankUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.CoinRankViewModel
import per.goweii.wanandroid.ui.state.MultiStateUtils

/**
 * 积分排行榜页（Kotlin + MVVM + BRVAH 4 + 本地刷新分页）。
 */
class CoinRankActivity :
    BaseBindingActivity<ActivityCoinRankBinding>(ActivityCoinRankBinding::inflate) {

    private val viewModel by viewModels<CoinRankViewModel> {
        viewModelFactory { CoinRankViewModel(appContainer.mineRepository) }
    }

    override fun initView(savedInstanceState: Bundle?) {
        binding.rv.layoutManager = LinearLayoutManager(this)
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = CoinRankAdapter { item ->
            UserPageActivity.start(this, item.userId)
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
            bindPageRequests(this@CoinRankActivity) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    viewModel.loadMoreForPageRequest()
                }
            }
        }

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as CoinRankAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.maxCoinCount = state.maxCoinCount
            adapter.submitList(state.items)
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
                is CoinRankUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        viewModel.loadInitialIfNeeded()
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, CoinRankActivity::class.java))
        }
    }
}
