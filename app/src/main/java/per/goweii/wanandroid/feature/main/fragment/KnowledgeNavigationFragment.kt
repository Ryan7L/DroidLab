package per.goweii.wanandroid.feature.main.fragment

import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.FragmentKnowledgeNavigationBinding
import per.goweii.wanandroid.databinding.PageRefreshListBinding
import per.goweii.wanandroid.feature.home.activity.SearchActivity
import per.goweii.wanandroid.feature.knowledge.activity.KnowledgeArticleActivity
import per.goweii.wanandroid.feature.knowledge.adapter.KnowledgeAdapter
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeUiEvent
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeUiState
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeViewModel
import per.goweii.wanandroid.feature.navigation.adapter.NavigationAdapter
import per.goweii.wanandroid.feature.navigation.viewmodel.NavigationUiEvent
import per.goweii.wanandroid.feature.navigation.viewmodel.NavigationViewModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.ui.motion.SegmentMotion
import per.goweii.wanandroid.ui.motion.TwoPageMotion
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.configurePureScroll
import per.goweii.wanandroid.ui.util.setupLinearList

/**
 * 导航 / 体系双 Tab 组合页（M3 重构版）：
 * - 使用 ViewPager2 视图分页（零子 Fragment），保留左右跟手横滑、顶部胶囊切换器实时联动（[SegmentMotion]）与双击回顶；
 * - 右侧搜索按钮直接进入 [SearchActivity]，对齐 `m3_knowledge/screen.png`。
 */
class KnowledgeNavigationFragment :
    BaseBindingFragment<FragmentKnowledgeNavigationBinding>(FragmentKnowledgeNavigationBinding::inflate),
    ScrollTopHelper.ScrollTop {

    private val naviViewModel by viewModels<NavigationViewModel> {
        viewModelFactory { NavigationViewModel(appContainer.navigationRepository) }
    }

    private val knowledgeViewModel by viewModels<KnowledgeViewModel> {
        viewModelFactory { KnowledgeViewModel(appContainer.knowledgeRepository) }
    }

    private lateinit var segmentMotion: SegmentMotion
    private lateinit var naviAdapter: NavigationAdapter
    private lateinit var knowledgeAdapter: KnowledgeAdapter

    private var naviPageBinding: PageRefreshListBinding? = null
    private var knowledgePageBinding: PageRefreshListBinding? = null
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
    private val motion by lazy { UiMotion(requireContext()) }
    private var lastClickTime: Long = 0L
    private var lastClickPos: Int = TAB_NAVI

    /** 供宿主 [MainFragment] 切至「导航」Tab 时同步状态栏深浅色图标。 */
    val darkStatusIcons: Boolean
        get() = EdgeToEdgeUtils.isLight(
            requireContext().themeColor(com.google.android.material.R.attr.colorSurface),
        )

    override fun initView(savedInstanceState: Bundle?) {
        binding.btnSearch.setOnClickListener {
            SearchActivity.start(requireContext())
        }

        segmentMotion = SegmentMotion(
            indicator = binding.vSegIndicator,
            first = binding.tvTabNavi,
            second = binding.tvTabKnowledge,
        )

        naviAdapter = NavigationAdapter { article ->
            // 导航站的网站/工具入口应直达网页，不先尝试正文提取。
            UrlOpener.with(article).forceWeb().open(requireContext())
        }
        knowledgeAdapter = KnowledgeAdapter { chapter, childIndex ->
            KnowledgeArticleActivity.start(requireContext(), chapter, childIndex)
        }

        binding.vp.configureStandard()
        binding.vp.offscreenPageLimit = 1
        binding.vp.adapter = object : RecyclerView.Adapter<ViewBindingViewHolder<PageRefreshListBinding>>() {
            override fun getItemCount(): Int = 2
            override fun getItemViewType(position: Int): Int = position

            override fun onCreateViewHolder(
                parent: ViewGroup,
                viewType: Int,
            ): ViewBindingViewHolder<PageRefreshListBinding> {
                val pageBinding = PageRefreshListBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false,
                )
                setupTabPage(pageBinding, isNavi = viewType == TAB_NAVI)
                if (viewType == TAB_NAVI) {
                    naviPageBinding = pageBinding
                    renderNaviState(pageBinding)
                } else {
                    knowledgePageBinding = pageBinding
                    renderKnowledgeState(pageBinding, knowledgeViewModel.uiState.value)
                }
                return ViewBindingViewHolder(pageBinding)
            }

            override fun onBindViewHolder(
                holder: ViewBindingViewHolder<PageRefreshListBinding>,
                position: Int,
            ) = Unit
        }

        val callback = TwoPageMotion(
            pager = binding.vp,
            render = segmentMotion::render,
            onMoving = {},
            onSelected = { position ->
                if (position == TAB_NAVI) {
                    naviViewModel.loadInitialIfNeeded()
                } else {
                    knowledgeViewModel.loadInitialIfNeeded()
                }
            },
        )
        pageChangeCallback = callback
        binding.vp.registerOnPageChangeCallback(callback)

        binding.tvTabNavi.setOnClickListener { onSegmentClick(TAB_NAVI) }
        binding.tvTabKnowledge.setOnClickListener { onSegmentClick(TAB_KNOWLEDGE) }

        binding.vSegIndicator.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (binding.vp.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
                segmentMotion.render(binding.vp.currentItem.toFloat())
            }
        }
    }

    override fun observeState() {
        collectWhenStarted(naviViewModel.uiState) { state ->
            naviAdapter.submitList(state.items)
            naviPageBinding?.msv?.renderPageState(state.viewState)
        }
        collectWhenStarted(naviViewModel.uiEvents) { event ->
            when (event) {
                is NavigationUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
        collectWhenStarted(knowledgeViewModel.uiState) { state ->
            knowledgeAdapter.submitList(state.items)
            knowledgePageBinding?.let { renderKnowledgeState(it, state) }
        }
        collectWhenStarted(knowledgeViewModel.uiEvents) { event ->
            when (event) {
                is KnowledgeUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (binding.vp.currentItem == TAB_NAVI) {
            naviViewModel.loadInitialIfNeeded()
        } else {
            knowledgeViewModel.loadInitialIfNeeded()
        }
    }

    override fun scrollTop() {
        if (!isAdded || isDetached || view == null) return
        val rv = if (binding.vp.currentItem == TAB_NAVI) {
            naviPageBinding?.rv
        } else {
            knowledgePageBinding?.rv
        } ?: return
        ScrollTopHelper.smoothScrollTop(rv)
    }

    override fun onDestroyView() {
        pageChangeCallback?.let { binding.vp.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        naviPageBinding?.rv?.adapter = null
        knowledgePageBinding?.rv?.adapter = null
        naviPageBinding = null
        knowledgePageBinding = null
        binding.vp.adapter = null
        super.onDestroyView()
    }

    private fun setupTabPage(pageBinding: PageRefreshListBinding, isNavi: Boolean) {
        pageBinding.srl.configurePureScroll()
        pageBinding.rv.setupLinearList(
            listAdapter = if (isNavi) naviAdapter else knowledgeAdapter,
            applyBottomInsets = false,
        )
        MultiStateHelper.setEmptyAndErrorClick(pageBinding.msv) {
            if (isNavi) naviViewModel.retry() else knowledgeViewModel.retry()
        }
    }

    private fun renderNaviState(pageBinding: PageRefreshListBinding) {
        val state = naviViewModel.uiState.value
        naviAdapter.submitList(state.items)
        pageBinding.msv.renderPageState(state.viewState)
    }

    private fun renderKnowledgeState(pageBinding: PageRefreshListBinding, state: KnowledgeUiState) {
        pageBinding.msv.renderPageState(state.viewState)
    }

    private fun onSegmentClick(targetPos: Int) {
        if (binding.vp.currentItem == targetPos) {
            notifyScrollTop(targetPos)
        } else {
            binding.vp.setCurrentItem(targetPos, motion.enabled)
            lastClickPos = targetPos
            lastClickTime = System.currentTimeMillis()
        }
    }

    private fun notifyScrollTop(pos: Int) {
        val now = System.currentTimeMillis()
        if (lastClickPos == pos && now - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            scrollTop()
            lastClickTime = 0L
        } else {
            lastClickPos = pos
            lastClickTime = now
        }
    }

    companion object {
        private const val TAB_NAVI = 0
        private const val TAB_KNOWLEDGE = 1

        @JvmStatic
        fun create(): KnowledgeNavigationFragment = KnowledgeNavigationFragment()
    }
}
