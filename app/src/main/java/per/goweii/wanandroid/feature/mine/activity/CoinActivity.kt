package per.goweii.wanandroid.feature.mine.activity

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Parcelable
import android.view.View
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.ActivityCoinBinding
import per.goweii.wanandroid.feature.home.activity.UserPageActivity
import per.goweii.wanandroid.feature.main.dialog.WebDialog
import per.goweii.wanandroid.feature.mine.adapter.CoinRankAdapter
import per.goweii.wanandroid.feature.mine.adapter.CoinRecordAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.CoinHeroStats
import per.goweii.wanandroid.feature.mine.viewmodel.CoinStatsCalculator
import per.goweii.wanandroid.feature.mine.viewmodel.CoinTab
import per.goweii.wanandroid.feature.mine.viewmodel.CoinUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.CoinViewModel
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.SegmentMotion
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.toast.ToastMaker
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 我的积分与排行。顶部展示个人积分和等级，下方可切换排行榜与积分明细。
 */
class CoinActivity :
    BaseBindingActivity<ActivityCoinBinding>(ActivityCoinBinding::inflate) {
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    private val viewModel by viewModels<CoinViewModel> {
        viewModelFactory {
            CoinViewModel(
                mineRepository = appContainer.mineRepository,
            )
        }
    }
    
    private lateinit var rankAdapter: CoinRankAdapter
    private lateinit var recordAdapter: CoinRecordAdapter
    private lateinit var motion: UiMotion
    private lateinit var segmentMotion: SegmentMotion
    private var segSpring: SpringAnimation? = null
    private var coinAnimator: ValueAnimator? = null
    private val coinFormat = NumberFormat.getIntegerInstance(Locale.US)
    private var displayedCoin: Int? = null
    private var heroTarget: CoinHeroStats? = null
    private var tabProgress = 0f
    private val scrollStates = mutableMapOf<CoinTab, Parcelable>()
    private var renderedTab: CoinTab? = null
    private var initialTab: CoinTab = CoinTab.RANK
    private var navBottomInset: Int = 0
    private var isShowingMyRank: Boolean = false
    private var baseFloatingRankBottomPadding: Int = 0
    
    override fun initView(savedInstanceState: Bundle?) {
        baseFloatingRankBottomPadding = binding.flMyRankContainer.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            navBottomInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            updateFloatingBottomPadding()
            insets
        }
        initialTab = if (intent.getIntExtra(EXTRA_INITIAL_TAB, TAB_RANK) == TAB_RECORD) {
            CoinTab.RECORD
        } else {
            CoinTab.RANK
        }
        
        motion = UiMotion(this)
        
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.ivRule.setOnClickListener {
            WebDialog.create(this, COIN_RULE_URL).show()
        }
        
        segmentMotion = SegmentMotion(
            indicator = binding.vSegIndicator,
            first = binding.tvTabRank,
            second = binding.tvTabRecord,
        )
        segSpring = UiMotion.progressSpring(0f, ::renderTabProgress)
        binding.vSegIndicator.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            renderTabProgress(tabProgress)
        }
        binding.tvTabRank.setOnClickListener { viewModel.selectTab(CoinTab.RANK) }
        binding.tvTabRecord.setOnClickListener { viewModel.selectTab(CoinTab.RECORD) }
        
        binding.tvCoin.text = "0"
        binding.tvLvRank.text = getString(R.string.mine_stat_empty)
        binding.tvTodayCoin.text = "+0"
        binding.tvStreakDays.text = getString(R.string.coin_streak_days_fmt, 0)
        
        rankAdapter = CoinRankAdapter { user ->
            UserPageActivity.start(this, user.userId)
        }
        recordAdapter = CoinRecordAdapter()
        
        binding.rv.layoutManager = LinearLayoutManager(this)
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        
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
        
        MultiStateHelper.setEmptyAndErrorClick(binding.msv) {
            viewModel.retryActive()
        }
    }
    
    @SuppressLint("SetTextI18n")
    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            // 1. 顶部积分摘要
            val myInfo = state.myCoinInfo
            val stats = state.heroStats
            binding.cardCoinHero.isVisible = myInfo != null && stats != null
            if (myInfo != null && stats != null) {
                renderHero(myInfo.rank, stats)
            } else {
                coinAnimator?.cancel()
                displayedCoin = null
                heroTarget = null
            }
            
            // 2. 底部悬浮「我的排名」卡片（无底色遮挡，列表底部动态预留空间）
            val showMyRank = state.activeTab == CoinTab.RANK && myInfo != null
            binding.flMyRankContainer.isVisible = showMyRank
            if (isShowingMyRank != showMyRank) {
                isShowingMyRank = showMyRank
                updateFloatingBottomPadding()
            }
            if (showMyRank) {
                val info = myInfo
                binding.tvMyRank.text = "#${info.rank}"
                binding.tvMyName.text = getString(R.string.coin_my_rank_name_fmt, info.username)
                val lv = info.level.takeIf { it > 0 } ?: (stats?.level ?: 1)
                binding.tvMySub.text = getString(R.string.coin_my_rank_sub_fmt, lv)
                binding.tvMyCoin.text = CoinStatsCalculator.formatNumber(info.coinCount)
                binding.cardMyRank.setOnClickListener {
                    UserPageActivity.start(this, info.userId)
                }
            }
            
            // 3. 切换适配器与滑动胶囊动画
            if (renderedTab != state.activeTab) {
                val previous = renderedTab
                val layout = binding.rv.layoutManager
                if (previous != null) {
                    layout?.onSaveInstanceState()?.let { scrollStates[previous] = it }
                }
                renderedTab = state.activeTab
                binding.rv.adapter = when (state.activeTab) {
                    CoinTab.RANK -> rankAdapter
                    CoinTab.RECORD -> recordAdapter
                }
                scrollStates[state.activeTab]?.let { layout?.onRestoreInstanceState(it) }
                    ?: binding.rv.scrollToPosition(0)
                moveToTab(animate = previous != null)
            }
            
            // 4. 提交对应列表数据
            rankAdapter.submitRankUsers(state.rankItems)
            recordAdapter.submitRecords(state.recordItems)
            
            val hasItems = state.activeHasItems
            binding.srl.setEnableLoadMore(hasItems)
            if (binding.srl.currentSnapshot().isFullyIdle) {
                binding.srl.setNoMoreData(hasItems && !state.activeHasMore)
            }
            binding.msv.renderPageState(state.activeViewState)
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is CoinUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }
    
    @SuppressLint("SetTextI18n")
    private fun renderHero(rank: String, stats: CoinHeroStats) {
        if (heroTarget?.coinCount != stats.coinCount || heroTarget?.progressPercent != stats.progressPercent) {
            heroTarget = stats
            updateCoinCount(stats.coinCount, stats.progressPercent)
        }
        val rankText = rank.takeIf { it.isNotBlank() } ?: getString(R.string.mine_stat_empty)
        binding.tvLvRank.text = getString(R.string.coin_lv_rank_fmt, stats.level, rankText)
        binding.tvLvNext.text = getString(
            R.string.coin_next_level_fmt,
            stats.nextLevel,
            CoinStatsCalculator.formatNumber(stats.remainingToNext),
        )
        binding.tvLvRatio.text = "${stats.coinCount} / ${stats.nextLevelThreshold}"
        binding.tvTodayCoin.text = "+${stats.todayEarned}"
        binding.tvStreakDays.text = getString(R.string.coin_streak_days_fmt, stats.streakDays)
    }
    
    private fun moveToTab(animate: Boolean) {
        val target = if (renderedTab == CoinTab.RECORD) 1f else 0f
        val spring = segSpring ?: return
        if (!animate || !binding.vSegIndicator.isLaidOut || !motion.enabled) {
            spring.cancel()
            renderTabProgress(target)
            return
        }
        if (!spring.isRunning) spring.setStartValue(tabProgress).setStartVelocity(0f)
        spring.animateToFinalPosition(target)
    }
    
    private fun renderTabProgress(value: Float) {
        tabProgress = value.coerceIn(0f, 1f)
        segmentMotion.render(value)
        // 列表立即切到业务目标，余下的距离只用于新内容的轻微淡入和位移。
        val record = renderedTab == CoinTab.RECORD
        val remaining = if (record) 1f - tabProgress else tabProgress
        val rtl = binding.root.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val offset = remaining * resources.displayMetrics.density * 6f
        binding.msv.translationX = if (record != rtl) offset else -offset
        binding.msv.alpha = 1f - remaining * 0.35f
        binding.flMyRankContainer.alpha = if (record) 1f else 1f - remaining
    }
    
    private fun updateCoinCount(to: Int, percent: Int) {
        coinAnimator?.cancel()
        val from = displayedCoin
        val startPercent = binding.pbLevel.progress
        fun show(count: Int, progress: Int) {
            if (displayedCoin != count) {
                displayedCoin = count
                binding.tvCoin.text = coinFormat.format(count)
            }
            if (binding.pbLevel.progress != progress) binding.pbLevel.setProgressCompat(
                progress,
                false
            )
        }
        if (from == null || !binding.tvCoin.isLaidOut || !motion.enabled) {
            show(to, percent)
            return
        }
        coinAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = motion.medium
            interpolator = motion.standard
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                show(
                    from + ((to - from) * fraction).roundToInt(),
                    startPercent + ((percent - startPercent) * fraction).roundToInt(),
                )
            }
            start()
        }
    }
    
    private fun updateFloatingBottomPadding() {
        val density = resources.displayMetrics.density
        val listExtraBottom = ((if (isShowingMyRank) 96f else 16f) * density).toInt()
        binding.rv.updatePadding(bottom = navBottomInset + listExtraBottom)
        binding.flMyRankContainer.updatePadding(bottom = navBottomInset + baseFloatingRankBottomPadding)
    }
    
    override fun loadData() {
        viewModel.loadInitialIfNeeded(initialTab)
    }
    
    override fun onStop() {
        coinAnimator?.end()
        moveToTab(animate = false)
        super.onStop()
    }
    
    override fun onDestroy() {
        coinAnimator?.cancel()
        coinAnimator = null
        segSpring?.cancel()
        segSpring = null
        super.onDestroy()
    }
    
    companion object {
        private const val COIN_RULE_URL = "https://wanandroid.com/blog/show/2653"
        private const val EXTRA_INITIAL_TAB = "extra_initial_tab"
        const val TAB_RANK = 0
        const val TAB_RECORD = 1
        
        @JvmStatic
        fun start(context: Context, initialTab: Int = TAB_RANK) {
            context.startActivity(
                Intent(context, CoinActivity::class.java).apply {
                    putExtra(EXTRA_INITIAL_TAB, initialTab)
                },
            )
        }
        
        @JvmStatic
        fun startRank(context: Context) {
            start(context, TAB_RANK)
        }
    }
}
