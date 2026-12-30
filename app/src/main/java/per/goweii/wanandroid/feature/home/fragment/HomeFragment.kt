package per.goweii.wanandroid.feature.home.fragment

import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.core.config.AppConfigStore
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import androidx.recyclerview.widget.SimpleItemAnimator
import android.os.Bundle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.ConcatAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.FragmentHomeBinding
import per.goweii.wanandroid.feature.home.activity.SearchActivity
import per.goweii.wanandroid.feature.home.adapter.HomeBannerHeaderAdapter
import per.goweii.wanandroid.feature.home.delegate.HomeActionBarDelegate
import per.goweii.wanandroid.feature.home.delegate.HomeSecondFloorDelegate
import per.goweii.wanandroid.feature.home.viewmodel.HomeUiEvent
import per.goweii.wanandroid.feature.home.viewmodel.HomeViewModel
import per.goweii.wanandroid.feature.main.activity.ScanActivity
import per.goweii.wanandroid.feature.main.fragment.MainFragment
import per.goweii.wanandroid.ui.adapter.ArticleAdapter
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.configurePagedRefresh
import per.goweii.wanandroid.ui.util.setOnDoubleClickListener
import per.goweii.wanandroid.ui.util.setupLinearList
import per.goweii.wanandroid.ui.util.syncLoadMoreState

/**
 * 首页主视图（M3 视觉重构版）：
 * 完整保留二楼教程下拉抽屉、诗词刷新头、M3 圆角双源轮播图、远程顶栏皮肤配置与共享 [ArticleAdapter] 列表。
 */
class HomeFragment :
    BaseBindingFragment<FragmentHomeBinding>(FragmentHomeBinding::inflate),
    ScrollTopHelper.ScrollTop {

    private val viewModel by viewModels<HomeViewModel> {
        viewModelFactory {
            HomeViewModel(
                homeRepository = appContainer.homeRepository,
                articleRepository = appContainer.articleRepository,
                showBannerProvider = { SettingStore.getInstance().isShowBanner },
                showTopProvider = { SettingStore.getInstance().isShowTop },
            )
        }
    }

    private var bannerHeaderAdapter: HomeBannerHeaderAdapter? = null
    private var articleAdapter: ArticleAdapter? = null
    private var lastTopArticleCount: Int = 0
    private val main get() = parentFragment as? MainFragment
    private var actionBar: HomeActionBarDelegate? = null
    private var secondFloor: HomeSecondFloorDelegate? = null

    val darkStatusIcons: Boolean?
        get() {
            if (view == null) return null
            if (binding.dl.isClosed()) {
                return EdgeToEdgeUtils.isLight(
                    requireContext().themeColor(com.google.android.material.R.attr.colorSurface),
                )
            }
            return actionBar?.darkStatusIcons ?: EdgeToEdgeUtils.isLight(
                requireContext().themeColor(com.google.android.material.R.attr.colorSurface),
            )
        }

    override fun initView(savedInstanceState: Bundle?) {
        actionBar = HomeActionBarDelegate(this, binding) { main?.updateStatusIcons() }
        binding.btnSearch.setOnClickListener {
            SearchActivity.start(requireContext())
        }
        binding.btnScan.setOnClickListener {
            activity?.let { ScanActivity.start(it) }
        }
        binding.llTitle.setOnDoubleClickListener { scrollTop() }

        binding.srl.configurePagedRefresh(
            owner = viewLifecycleOwner,
            onRefresh = viewModel::refreshForPageRequest,
            onLoadMore = viewModel::loadMoreForPageRequest,
        )

        secondFloor = HomeSecondFloorDelegate(
            fragment = this,
            binding = binding,
            onStatusIconsChanged = { main?.updateStatusIcons() },
            onSecondFloorExpandedChanged = { main?.setSecondFloorExpanded(it) },
            onTranslateBottomBar = { main?.translateBottomBar(it) },
            onBannerAutoPlay = { bannerHeaderAdapter?.setAutoPlay(it) },
        ).also { it.setup() }

        val bannerAdapter = HomeBannerHeaderAdapter { (val title, val route, val isDeveloperBanner) ->
            if (isDeveloperBanner) {
                Router.routeTo(route)
            } else {
                UrlOpener.with(route)
                    .title(title)
                    .forceWeb()
                    .open(requireContext())
            }
        }
        val articles = ArticleAdapter(
            onCollect = { article, collect -> viewModel.toggleCollect(article, collect) },
        )
        bannerHeaderAdapter = bannerAdapter
        articleAdapter = articles

        binding.rv.setupLinearList(
            ConcatAdapter(bannerAdapter, articles),
            applyBottomInsets = false,
        )

        MultiStateHelper.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val articles = articleAdapter ?: return
        val bannerAdapter = bannerHeaderAdapter ?: return

        collectWhenStarted(viewModel.uiState) { state ->
            val lm = binding.rv.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager
            val firstPos = lm?.findFirstVisibleItemPosition() ?: -1
            val atTop = firstPos <= 0 && (lm?.findViewByPosition(0)?.top ?: 0) >= 0
            val hadBanner = bannerAdapter.itemCount > 0
            val prevTopCount = lastTopArticleCount
            val nextTopCount = if (state.showTop) state.topArticles.size else 0
            lastTopArticleCount = nextTopCount

            bannerAdapter.submitBanners(state.banners, state.showBanner)
            articles.submitArticles(state.displayArticles, state.collecting)

            val headerInserted = (!hadBanner && bannerAdapter.itemCount > 0) ||
                (prevTopCount == 0 && nextTopCount > 0)
            if (atTop && headerInserted) {
                binding.rv.post {
                    if (view != null) {
                        (binding.rv.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager)
                            ?.scrollToPositionWithOffset(0, 0)
                    }
                }
            }
            binding.srl.syncLoadMoreState(
                hasItems = state.articles.isNotEmpty(),
                hasMore = state.hasMore,
            )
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
        val config = AppConfigStore.getInstance().config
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
            ScrollTopHelper.smoothScrollTop(binding.rv)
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
