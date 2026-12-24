package per.goweii.wanandroid.feature.home.fragment

import android.animation.Animator
import android.animation.ObjectAnimator
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.core.view.doOnLayout
import androidx.core.view.doOnNextLayout
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import coil3.load
import coil3.request.allowHardware
import coil3.request.transformations
import com.scwang.smart.refresh.layout.api.RefreshHeader
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import per.goweii.cropimageview.CropImageView
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.image.CoilBlurTransformation
import per.goweii.wanandroid.core.image.CoilImageLoaderHelper
import per.goweii.wanandroid.ui.adapter.ArticleListAdapter
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.changingColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.core.util.ResUtils
import per.goweii.wanandroid.databinding.FragmentHomeBinding
import per.goweii.wanandroid.feature.book.fragment.BookFragment
import per.goweii.wanandroid.feature.home.activity.SearchActivity
import per.goweii.wanandroid.feature.home.adapter.HomeBannerHeaderAdapter
import per.goweii.wanandroid.feature.home.viewmodel.HomeUiEvent
import per.goweii.wanandroid.feature.home.viewmodel.HomeViewModel
import per.goweii.wanandroid.feature.main.activity.ScanActivity
import per.goweii.wanandroid.feature.main.fragment.MainFragment
import per.goweii.wanandroid.feature.main.utils.BottomDrawerViewOutlineProvider
import per.goweii.wanandroid.core.config.ConfigUtils
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.ui.util.RvScrollTopUtils
import per.goweii.wanandroid.core.config.SettingUtils
import per.goweii.wanandroid.core.router.UrlOpenUtils
import per.goweii.wanandroid.ui.widget.refresh.ShiciRefreshHeader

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
    private var bookFragment: BookFragment? = null
    private var onBackPressedCallback: OnBackPressedCallback? = null
    private var abcAnim: Animator? = null
    private val main get() = parentFragment as? MainFragment
    private var enteringSecondFloor = false
    private var backgroundVersion = 0
    private var headerDarkIcons: Boolean? = null
    val darkStatusIcons: Boolean?
        get() = if (view == null || binding.dl.isClosed()) null else headerDarkIcons

    override fun initView(savedInstanceState: Bundle?) {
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

        initSecondFloor()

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

    private fun initSecondFloor() {
        val hostActivity = activity ?: return
        val shiciRefreshHeader = binding.srl.getRefreshHeader() as? ShiciRefreshHeader
        shiciRefreshHeader?.setColor(hostActivity.themeColor(R.attr.colorHeaderContent))

        val existingBook = childFragmentManager.findFragmentByTag(BookFragment::class.java.name) as? BookFragment
        bookFragment = if (existingBook == null) {
            BookFragment().also { created ->
                childFragmentManager.beginTransaction()
                    .add(R.id.fl_dl_second_floor, created, BookFragment::class.java.name)
                    .hide(created)
                    .commitAllowingStateLoss()
            }
        } else {
            existingBook
        }

        val backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                binding.dl.open(300)
            }
        }
        onBackPressedCallback = backCallback
        hostActivity.onBackPressedDispatcher.addCallback(viewLifecycleOwner, backCallback)

        binding.flDlSecondFloor.setPadding(0, 0, 0, binding.dl.getCloseHeight())
        binding.ivSecondFloorBackground.setAutoMoveDuration(20_000)
        binding.ivSecondFloorBackground.setSmoothMoveAnimDuration(0)
        binding.ivSecondFloorBackground.setCropScale(1.3f)
        binding.ivSecondFloorBackground.setCropType(CropImageView.CropType.CENTER)
        binding.vDlContentMask.setOnClickListener {
            binding.dl.open(300)
        }
        binding.dl.setEnable(true)
        binding.dl.setDraggable(false)
        binding.dl.onClosed {
            main?.updateStatusIcons()
            onBackPressedCallback?.isEnabled = true
            binding.vDlContentMask.isClickable = true
            binding.dl.setDraggable(true)
            binding.ivSecondFloorBackground.setAutoMove(true)
            bannerHeaderAdapter?.setAutoPlay(false)
        }
        binding.dl.onOpened {
            if (enteringSecondFloor) return@onOpened
            main?.setSecondFloorExpanded(false)
            main?.updateStatusIcons()
            onBackPressedCallback?.isEnabled = false
            binding.vDlContentMask.isClickable = false
            binding.dl.setDraggable(false)
            bookFragment?.let { bf ->
                if (bf.isAdded && !bf.isHidden) {
                    childFragmentManager.beginTransaction()
                        .hide(bf)
                        .commitAllowingStateLoss()
                }
            }
            binding.ivSecondFloorBackground.setAutoMove(false)
            bannerHeaderAdapter?.setAutoPlay(true)
        }
        binding.dl.onDragStart {
            bannerHeaderAdapter?.setAutoPlay(false)
        }
        binding.dl.onDragEnd { }

        val outlineProvider = BottomDrawerViewOutlineProvider(ResUtils.getDimens(R.dimen.round_radius))
        outlineProvider.setToView(binding.flDlContent)
        binding.dl.onDragging { f ->
            main?.translateBottomBar(f)
            binding.flDlSecondFloor.alpha = f
            val minScale = 0.95f
            val scale = minScale + f * (1f - minScale)
            binding.flDlSecondFloor.pivotX = binding.flDlSecondFloor.width * 0.5f
            binding.flDlSecondFloor.pivotY = 0f
            binding.flDlSecondFloor.scaleX = scale
            binding.flDlSecondFloor.scaleY = scale
            outlineProvider.updateFaction(f)
            val bgScale = 1.3f
            binding.ivSecondFloorBackground.setCropScale(bgScale + (1f - f) * (1f - bgScale))
            if (abcAnim == null || abcAnim?.isRunning != true) {
                binding.topBar.translationY = -binding.topBar.height * f
            }
            val fromFraction = 0.6f
            if (f < fromFraction) {
                binding.srl.alpha = 1f
                binding.vDlContentMask.alpha = 0f
                binding.vDlContentHandle.alpha = 0f
            } else {
                val fa = (f - fromFraction) / (1f - fromFraction)
                binding.vDlContentMask.alpha = fa
                binding.vDlContentHandle.alpha = fa
            }
            binding.srl.visibility = if (f == 1f) View.INVISIBLE else View.VISIBLE
        }

        binding.srl.setOnMultiListener(object : SimpleMultiListener() {
            private var isSecondFloor = false

            override fun onHeaderMoving(
                header: RefreshHeader,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                headerHeight: Int,
                maxDragHeight: Int,
            ) {
                super.onHeaderMoving(header, isDragging, percent, offset, headerHeight, maxDragHeight)
                if (!isDragging) return
                val secondPercent = 1.5f
                if (percent > secondPercent) {
                    if (!isSecondFloor) {
                        isSecondFloor = true
                        val haptic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            HapticFeedbackConstants.GESTURE_START
                        } else {
                            HapticFeedbackConstants.VIRTUAL_KEY
                        }
                        binding.srl.performHapticFeedback(haptic)
                        abcAnim?.cancel()
                        abcAnim = ObjectAnimator.ofFloat(
                            binding.topBar,
                            "translationY",
                            binding.topBar.translationY,
                            -binding.topBar.height.toFloat(),
                        ).also { it.start() }
                        shiciRefreshHeader?.setTextAndHideIcon(getString(R.string.release_into_the_book_tutorial))
                    }
                } else if (isSecondFloor) {
                    isSecondFloor = false
                    abcAnim?.cancel()
                    abcAnim = ObjectAnimator.ofFloat(
                        binding.topBar,
                        "translationY",
                        binding.topBar.translationY,
                        0f,
                    ).also { it.start() }
                    shiciRefreshHeader?.restoreToCurrState()
                }
            }

            override fun onHeaderReleased(header: RefreshHeader, headerHeight: Int, maxDragHeight: Int) {
                super.onHeaderReleased(header, headerHeight, maxDragHeight)
                if (!isSecondFloor) return
                isSecondFloor = false
                abcAnim?.cancel()
                abcAnim = ObjectAnimator.ofFloat(
                    binding.topBar,
                    "translationY",
                    binding.topBar.translationY,
                    -binding.topBar.height.toFloat(),
                ).apply {
                    duration = 300L
                    start()
                }
                binding.srl.closeHeaderOrFooter()
                binding.srl.finishRefresh()
                // 扩大可用高度后再启动动画，拖动距离以新的抽屉高度为准。
                enteringSecondFloor = true
                main?.setSecondFloorExpanded(true)
                binding.dl.doOnNextLayout {
                    if (!enteringSecondFloor || view == null) return@doOnNextLayout
                    enteringSecondFloor = false
                    binding.dl.close(300)
                }
                binding.dl.requestLayout()
                bookFragment?.let { bf ->
                    if (bf.isAdded) {
                        childFragmentManager.beginTransaction()
                            .show(bf)
                            .commitAllowingStateLoss()
                    }
                }
            }
        })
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
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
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
                    enteringSecondFloor = false
                    binding.dl.open(300)
                }
                is AppEvent.BannerAutoSwitch -> {
                    bannerAdapter.setAutoPlay(event.enabled && binding.dl.isOpened())
                }

                is AppEvent.HomeActionBarConfig -> updateActionBarByConfig(event)
                else -> Unit
            }
        }
    }

    override fun loadData() {
        val config = ConfigUtils.getInstance().config
        if (config.isEnableAtNow) {
            updateActionBarByConfig(
                AppEvent.HomeActionBarConfig(
                    homeTitle = config.homeTitle,
                    actionBarBgColor = config.actionBarBgColor,
                    actionBarBgImageUrl = config.actionBarBgImageUrl,
                    secondFloorBgImageUrl = config.secondFloorBgImageUrl,
                    secondFloorBgImageBlurPercent = config.secondFloorBgImageBlurPercent,
                ),
            )
        } else {
            updateActionBarByConfig(AppEvent.HomeActionBarConfig())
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
        enteringSecondFloor = false
        binding.dl.open(0)
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        if (view == null) return
        if (menuVisible) {
            main?.updateStatusIcons()
            if (binding.dl.isOpened()) {
                bannerHeaderAdapter?.setAutoPlay(true)
            }
        } else {
            bannerHeaderAdapter?.setAutoPlay(false)
        }
    }

    override fun scrollTop() {
        if (view != null) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun onDestroyView() {
        backgroundVersion++
        enteringSecondFloor = false
        abcAnim?.cancel()
        abcAnim = null
        bannerHeaderAdapter?.release()
        bannerHeaderAdapter = null
        articleAdapter = null
        binding.rv.adapter = null
        super.onDestroyView()
    }

    private fun updateActionBarByConfig(config: AppEvent.HomeActionBarConfig) {
        if (config.homeTitle == null) {
            binding.abc.titleView.setText(R.string.homepage)
        } else {
            binding.abc.titleView.text = config.homeTitle
        }
        val version = ++backgroundVersion
        setHeaderContentColor(binding.abc.themeColor(R.attr.colorHeaderContent))
        changeActionBarBgColor(config.actionBarBgColor)
        if (!config.actionBarBgImageUrl.isNullOrEmpty()) {
            CoilImageLoaderHelper.loadBitmap(
                context = requireContext(),
                data = config.actionBarBgImageUrl,
                allowHardware = false,
                onSuccess = { bitmap: Bitmap ->
                    if (view != null && version == backgroundVersion) {
                        binding.topBar.background = BitmapDrawable(resources, bitmap)
                        binding.topBar.doOnLayout { bar ->
                            if (version != backgroundVersion || view == null) return@doOnLayout
                            // BitmapDrawable 填满整个顶栏，采样状态栏所在的图像区域。
                            val y = (bitmap.height * bar.paddingTop / (2 * bar.height.coerceAtLeast(1))).coerceIn(0, bitmap.height - 1)
                            val lightSamples = (0 until 16).count { index ->
                                EdgeToEdgeUtils.isLight(bitmap.getPixel(bitmap.width * (2 * index + 1) / 32, y))
                            }
                            headerDarkIcons = lightSamples >= 8
                            main?.updateStatusIcons()
                        }
                    }
                },
            )
        }
        if (!config.secondFloorBgImageUrl.isNullOrEmpty()) {
            binding.ivSecondFloorBackground.load(config.secondFloorBgImageUrl) {
                allowHardware(false)
                transformations(CoilBlurTransformation(config.secondFloorBgImageBlurPercent))
            }
        } else {
            setSecondFloorDefBgColor()
        }
    }

    private fun changeActionBarBgColor(colorStr: String?) {
        if (!colorStr.isNullOrEmpty()) {
            try {
                val color = Color.parseColor(colorStr)
                binding.topBar.setBackgroundColor(color)
                headerDarkIcons = EdgeToEdgeUtils.isLight(color)
                main?.updateStatusIcons()
                changeActionBarMode(isColorLight(color))
                return
            } catch (_: IllegalArgumentException) {
            }
        }
        binding.topBar.setBackgroundColor(binding.abc.themeColor(R.attr.colorHeaderBackground))
        headerDarkIcons = null
        main?.updateStatusIcons()
    }

    private fun setSecondFloorDefBgColor() {
        val base = binding.ivSecondFloorBackground.themeColor(R.attr.colorPrimary)
        val darkened = base.changingColor(Color.BLACK, 0.5f)
        binding.ivSecondFloorBackground.setImageDrawable(ColorDrawable(darkened))
    }

    private fun isColorLight(color: Int): Boolean {
        val ctx = context
        if (ctx != null && ThemeModeManager.isDarkMode(ctx)) {
            return androidx.core.graphics.ColorUtils.calculateLuminance(color) > 0.1f
        }
        return EdgeToEdgeUtils.isLight(color)
    }

    private fun setHeaderContentColor(color: Int) {
        binding.abc.titleView.setTextColor(color)
        binding.abc.leftView.setTextColor(color)
        binding.abc.rightView.setTextColor(color)
        binding.abc.setRightIconTint(color)
        binding.abc.setLeftIconTint(color)
    }

    private fun changeActionBarMode(darkIcon: Boolean) {
        val attr = if (darkIcon) R.attr.colorIconDark else R.attr.colorIconLight
        setHeaderContentColor(binding.abc.themeColor(attr))
    }

    companion object {
        @JvmStatic
        fun create(): HomeFragment = HomeFragment()
    }
}
