package per.goweii.wanandroid.feature.home.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.adapter.ArticleListAdapter
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentHomeBinding
import per.goweii.wanandroid.feature.home.activity.SearchActivity
import per.goweii.wanandroid.feature.home.adapter.HomeBannerHeaderAdapter
import per.goweii.wanandroid.feature.home.delegate.HomeActionBarDelegate
import per.goweii.wanandroid.feature.home.delegate.HomeSecondFloorDelegate
import per.goweii.wanandroid.feature.home.viewmodel.HomeUiEvent
import per.goweii.wanandroid.feature.home.viewmodel.HomeViewModel
import per.goweii.wanandroid.feature.main.activity.ScanActivity
import per.goweii.wanandroid.feature.main.fragment.MainFragment
import per.goweii.wanandroid.core.config.ConfigUtils
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.util.RvScrollTopUtils
import per.goweii.wanandroid.core.config.SettingUtils
import per.goweii.wanandroid.core.router.UrlOpenUtils

/**
 * 首页主视图（Kotlin + MVVM + BRVAH 4 `ArticleListAdapter` + 本地刷新分页，
 * 完整保留二楼教程下拉抽屉、诗词刷新头、双源轮播图与远程顶栏皮肤配置）。
 */
class HomeFragment :
    BaseBindingFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private val viewModel by viewModels<HomeViewModel> {
        viewModelFactory {
            HomeViewModel(
                homeRepository = appContainer.homeRepository,
                articleRepository = appContainer.articleRepository,
                showBannerProvider = { SettingUtils.getInstance().isShowBanner },
                showTopProvider = { SettingUtils.getInstance().isShowTop },
            )
        }
    }

    private var bannerHeaderAdapter: HomeBannerHeaderAdapter? = null
    private var articleAdapter: ArticleListAdapter? = null
    private val main get() = parentFragment as? MainFragment
    private var actionBar: HomeActionBarDelegate? = null
    private var secondFloor: HomeSecondFloorDelegate? = null
    val darkStatusIcons: Boolean?
        get() = if (view == null || binding.dl.isClosed()) null else actionBar?.darkStatusIcons

    override fun initView(savedInstanceState: Bundle?) {
        actionBar = HomeActionBarDelegate(this, binding) { main?.updateStatusIcons() }
        binding.abc.rightView.setOnClickListener {
            SearchActivity.start(requireContext())
        }
        binding.abc.leftView.setOnClickListener {
            activity?.let { ScanActivity.start(it) }
        }

        with(binding.srl) {
            setEnableRefresh(true)
            setEnableLoadMore(false)
            setEnableAutoLoadMore(true)
            setEnableLoadMoreWhenContentNotFull(false)
            setEnableFooterFollowWhenNoMoreData(true)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            setEnablePureScrollMode(false)
            bindPageRequests(viewLifecycleOwner) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    viewModel.loadMoreForPageRequest()
                }
            }
        }

        secondFloor = HomeSecondFloorDelegate(
            fragment = this,
            binding = binding,
            onStatusIconsChanged = { main?.updateStatusIcons() },
            onSecondFloorExpandedChanged = { main?.setSecondFloorExpanded(it) },
            onTranslateBottomBar = { main?.translateBottomBar(it) },
            onBannerAutoPlay = { bannerHeaderAdapter?.setAutoPlay(it) },
        ).also { it.setup() }

        val bannerAdapter = HomeBannerHeaderAdapter { banner ->
            if (banner.isDeveloperBanner) {
                Router.routeTo(banner.route)
            } else {
                UrlOpenUtils.with(banner.route)
                    .title(banner.title)
                    .open(requireContext())
            }
        }
        val articles = ArticleListAdapter(
            onCollect = { article, collect -> viewModel.toggleCollect(article, collect) },
        )
        bannerHeaderAdapter = bannerAdapter
        articleAdapter = articles

        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = ConcatAdapter(bannerAdapter, articles)

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val articles = articleAdapter ?: return
        val bannerAdapter = bannerHeaderAdapter ?: return

        collectWhenStarted(viewModel.uiState) { state ->
            bannerAdapter.submitBanners(state.banners, state.showBanner)
            articles.submitArticles(state.displayArticles, state.collecting)
            val hasArticles = state.articles.isNotEmpty()
            binding.srl.setEnableLoadMore(hasArticles)
            if (binding.srl.currentSnapshot().isFullyIdle) {
                binding.srl.setNoMoreData(hasArticles && !state.hasMore)
            }
            binding.msv.renderPageState(state.viewState)
        }

        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is HomeUiEvent.Error -> {
                    event.articleId?.let(articles::restoreCollection)
                    ToastMaker.showShort(event.message)
                }
            }
        }

        collectWhenStarted(AppEventBus.events) { event ->
            when (event) {
                AppEvent.CloseSecondFloor -> {
                    secondFloor?.resetEntering()
                    binding.dl.open(300)
                }
                is AppEvent.BannerAutoSwitch -> {
                    bannerAdapter.setAutoPlay(event.enabled && binding.dl.isOpened())
                }

                is AppEvent.HomeActionBarConfig -> actionBar?.updateByConfig(event)
                else -> Unit
            }
        }
    }

    override fun loadData() {
        val config = ConfigUtils.getInstance().config
        if (config.isEnableAtNow) {
            actionBar?.updateByConfig(
                AppEvent.HomeActionBarConfig(
                    homeTitle = config.homeTitle,
                    actionBarBgColor = config.actionBarBgColor,
                    actionBarBgImageUrl = config.actionBarBgImageUrl,
                    secondFloorBgImageUrl = config.secondFloorBgImageUrl,
                    secondFloorBgImageBlurPercent = config.secondFloorBgImageBlurPercent,
                ),
            )
        } else {
            actionBar?.updateByConfig(AppEvent.HomeActionBarConfig())
        }
        viewModel.loadInitialIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        main?.updateStatusIcons()
        if (binding.dl.isOpened()) {
            bannerHeaderAdapter?.setAutoPlay(true)
        }
    }

    override fun onPause() {
        super.onPause()
        bannerHeaderAdapter?.setAutoPlay(false)
    }

    override fun onStop() {
        super.onStop()
        secondFloor?.resetEntering()
        binding.dl.open(0)
    }

    override fun scrollTop() {
        if (view != null) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun onDestroyView() {
        actionBar?.invalidateBackground()
        actionBar = null
        secondFloor?.release()
        secondFloor = null
        bannerHeaderAdapter?.release()
        bannerHeaderAdapter = null
        articleAdapter = null
        binding.rv.adapter = null
        super.onDestroyView()
    }

    companion object {
        @JvmStatic
        fun create(): HomeFragment = HomeFragment()
    }
}
