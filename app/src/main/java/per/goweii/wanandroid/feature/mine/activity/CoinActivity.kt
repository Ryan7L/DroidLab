package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.refactory.base.BaseBindingActivity
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.di.viewModelFactory
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.refactory.ui.state.PageViewState
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.AnimatorUtils
import per.goweii.wanandroid.databinding.ActivityCoinBinding
import per.goweii.wanandroid.feature.main.dialog.WebDialog
import per.goweii.wanandroid.feature.mine.adapter.CoinRecordAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.CoinUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.CoinViewModel
import per.goweii.wanandroid.utils.MultiStateUtils

/**
 * 我的积分页（Kotlin + MVVM + BRVAH 4 + 本地刷新分页，完整保留数字递增动画、规则弹窗与排行榜入口）。
 */
class CoinActivity :
    BaseBindingActivity<ActivityCoinBinding>(ActivityCoinBinding::inflate) {

    private val viewModel by viewModels<CoinViewModel> {
        viewModelFactory { CoinViewModel(appContainer.mineRepository) }
    }

    private var lastAnimatedCoin: Int? = null

    override fun initView(savedInstanceState: Bundle?) {
        binding.abc.getRightActionView(0).setOnClickListener {
            WebDialog.create(this, COIN_RULE_URL).show()
        }
        binding.abc.getRightActionView(1).setOnClickListener {
            CoinRankActivity.start(this)
        }

        binding.tvCoin.text = "0"
        binding.rv.layoutManager = LinearLayoutManager(this)
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = CoinRecordAdapter()

        with(binding.srl) {
            setEnablePureScrollMode(false)
            setEnableRefresh(true)
            setEnableLoadMore(false)
            setEnableAutoLoadMore(true)
            setEnableLoadMoreWhenContentNotFull(false)
            setEnableFooterFollowWhenNoMoreData(true)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            bindPageRequests(this@CoinActivity) { request ->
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
        val adapter = binding.rv.adapter as CoinRecordAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            val coin = state.totalCoin
            if (coin != null && coin != lastAnimatedCoin) {
                lastAnimatedCoin = coin
                AnimatorUtils.doIntAnim(binding.tvCoin, coin, 1000)
            }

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
                is CoinUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        viewModel.loadInitialIfNeeded()
    }

    companion object {
        private const val COIN_RULE_URL = "https://wanandroid.com/blog/show/2653"

        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, CoinActivity::class.java))
        }
    }
}
