package per.goweii.wanandroid.feature.explore

import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.R
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import com.scwang.smart.refresh.layout.ktx.PageResult
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.core.content.ContextCompat
import android.widget.PopupWindow
import android.widget.FrameLayout
import android.annotation.SuppressLint
import android.app.Dialog
import per.goweii.wanandroid.core.config.DailyNewsPlatform
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import android.widget.TextView
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.dpToPx
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.DialogExplorePlatformsBinding
import per.goweii.wanandroid.databinding.FragmentExploreBinding
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.feature.explore.adapter.DailyNewsAdapter
import per.goweii.wanandroid.feature.explore.adapter.DailyNewsPlatformAdapter
import per.goweii.wanandroid.feature.explore.viewmodel.ExploreUiEvent
import per.goweii.wanandroid.feature.explore.viewmodel.ExploreViewModel
import per.goweii.wanandroid.ui.motion.FilterChipMotion
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.configureRefreshOnly
import per.goweii.wanandroid.ui.util.setOnDoubleClickListener
import per.goweii.wanandroid.ui.util.setupLinearList

/**
 * 发现页（今日编程热榜，M3 视觉重构版）：
 * - 对接新版 `https://news.orz.ai/api/v1/dailynews/` 编程技术源；
 * - 顶部平台标签栏严格按「全部平台」多选勾选结果动态展示，并支持一键全选/取消全选与本地持久化。
 */
class ExploreFragment :
    BaseBindingFragment<FragmentExploreBinding>(FragmentExploreBinding::inflate) {

    private var platformDialog: Dialog? = null
    private lateinit var newsAdapter: DailyNewsAdapter
    private val allPlatforms: List<DailyNewsPlatform> = DailyNewsPlatform.entries
    private var renderedPlatforms: List<DailyNewsPlatform> = emptyList()
    private val chipViews = LinkedHashMap<DailyNewsPlatform, TextView>()
    private val chipMotions = LinkedHashMap<DailyNewsPlatform, FilterChipMotion>()
    private var lastSelectedPlatform: DailyNewsPlatform? = null
    private var lastRenderedListPlatform: DailyNewsPlatform? = null

    private val viewModel by viewModels<ExploreViewModel> {
        viewModelFactory {
            val settings = SettingStore.getInstance()
            ExploreViewModel(
                repository = appContainer.exploreRepository,
                initialPlatform = settings.dailyNewsPlatform,
                initialEnabledPlatforms = settings.enabledDailyNewsPlatforms,
                onPlatformChanged = { settings.dailyNewsPlatform = it },
                onEnabledPlatformsChanged = { settings.enabledDailyNewsPlatforms = it },
            )
        }
    }

    /** 供宿主 [per.goweii.wanandroid.feature.main.activity.MainActivity] 滑至发现页时同步状态栏深浅色图标。 */
    val darkStatusIcons: Boolean
        get() = EdgeToEdgeUtils.isLight(
            requireContext().themeColor(com.google.android.material.R.attr.colorSurface),
        )

    override fun initView(savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        binding.tvTitle.setOnDoubleClickListener {
            if (view != null) ScrollTopHelper.smoothScrollTop(binding.rv)
        }
        binding.btnAllPlatforms.setOnClickListener {
            showChoicePlatformDialog()
        }

        rebuildPlatformChips(viewModel.uiState.value.enabledPlatforms, viewModel.uiState.value.platform)

        binding.srl.configureRefreshOnly(
            owner = viewLifecycleOwner,
            onRefresh = viewModel::refreshForPageRequest,
        )

        newsAdapter = DailyNewsAdapter { item ->
            UrlOpener.with(item.url)
                .title(item.title)
                .preferReader()
                .open(requireContext())
        }
        binding.rv.setupLinearList(newsAdapter, applyBottomInsets = false)
        // 热榜列表切换平台时整表替换，禁用默认 ItemAnimator 避免增删淡入淡出闪烁
        binding.rv.itemAnimator = null

        MultiStateHelper.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            val tabsChanged = renderedPlatforms != state.enabledPlatforms
            if (tabsChanged) {
                rebuildPlatformChips(state.enabledPlatforms, state.platform)
            }
            val isFirstBind = lastSelectedPlatform == null
            val platformChanged = !isFirstBind && lastSelectedPlatform != state.platform
            if (tabsChanged || isFirstBind || platformChanged) {
                lastSelectedPlatform = state.platform
                syncSelectedChip(state.platform, animate = platformChanged && !tabsChanged)
            }

            val listPlatformChanged = state.itemsPlatform != null &&
                lastRenderedListPlatform != null &&
                lastRenderedListPlatform != state.itemsPlatform
            if (state.itemsPlatform != null) {
                lastRenderedListPlatform = state.itemsPlatform
            }
            newsAdapter.currentPlatform = state.itemsPlatform ?: state.platform
            newsAdapter.submitList(state.items) {
                if (view != null && listPlatformChanged) {
                    binding.rv.scrollToPosition(0)
                }
            }
            binding.msv.renderPageState(state.viewState)
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is ExploreUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadInitialIfNeeded()
    }

    override fun onStop() {
        chipMotions.values.forEach(FilterChipMotion::settle)
        super.onStop()
    }

    private fun rebuildPlatformChips(
        enabledPlatforms: List<DailyNewsPlatform>,
        activePlatform: DailyNewsPlatform,
    ) {
        renderedPlatforms = enabledPlatforms
        chipViews.clear()
        chipMotions.clear()
        binding.llPlatformChips.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        for (platform in enabledPlatforms) {
            val chip = inflater.inflate(
                R.layout.item_knowledge_tab_chip,
                binding.llPlatformChips,
                false,
            ) as TextView
            chip.text = platform.platformName
            val motion = FilterChipMotion(chip, emphasize = true)
            motion.select(platform == activePlatform, animate = false)
            chip.setOnClickListener {
                if (viewModel.uiState.value.platform == platform) {
                    ScrollTopHelper.smoothScrollTop(binding.rv)
                } else {
                    viewModel.selectPlatform(platform)
                }
            }
            chipViews[platform] = chip
            chipMotions[platform] = motion
            binding.llPlatformChips.addView(chip)
        }
    }

    private fun syncSelectedChip(selected: DailyNewsPlatform, animate: Boolean) {
        val motionEnabled = animate && UiMotion(requireContext()).enabled
        chipMotions.forEach { (platform, motion) ->
            motion.select(platform == selected, animate = motionEnabled)
        }
        val targetChip = chipViews[selected] ?: return
        binding.hsvPlatforms.post {
            if (view == null) return@post
            val scrollX = (targetChip.left + targetChip.width / 2 - binding.hsvPlatforms.width / 2)
                .coerceAtLeast(0)
            if (motionEnabled) {
                binding.hsvPlatforms.smoothScrollTo(scrollX, 0)
            } else {
                binding.hsvPlatforms.scrollTo(scrollX, 0)
            }
        }
    }

    private fun showChoicePlatformDialog() {
        platformDialog?.dismiss()
        val ctx = requireContext()
        val initialSelected = viewModel.uiState.value.enabledPlatforms

        val dialogBinding = DialogExplorePlatformsBinding.inflate(LayoutInflater.from(ctx))
        lateinit var gridAdapter: DailyNewsPlatformAdapter

        fun renderSelectionSummary(count: Int) {
            dialogBinding.tvSubtitle.text = if (count == 0) {
                getString(R.string.explore_platform_min_one)
            } else {
                getString(R.string.explore_platform_dialog_subtitle_fmt, count, allPlatforms.size)
            }
            dialogBinding.btnSelectAll.setText(
                if (count >= allPlatforms.size) {
                    R.string.explore_deselect_all
                } else {
                    R.string.explore_select_all
                },
            )
            val canConfirm = count > 0
            dialogBinding.btnConfirm.isEnabled = canConfirm
            dialogBinding.btnConfirm.alpha = if (canConfirm) 1f else 0.45f
        }

        gridAdapter = DailyNewsPlatformAdapter(
            platforms = allPlatforms,
            initialSelected = initialSelected,
            onSelectionChanged = { selected -> renderSelectionSummary(selected.size) },
        )
        renderSelectionSummary(initialSelected.size)

        dialogBinding.btnSelectAll.setOnClickListener {
            if (gridAdapter.isAllSelected()) {
                gridAdapter.clearSelection()
            } else {
                gridAdapter.selectAll()
            }
        }

        dialogBinding.rvPlatforms.layoutManager = GridLayoutManager(ctx, 2)
        (dialogBinding.rvPlatforms.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        dialogBinding.rvPlatforms.adapter = gridAdapter

        val dialog = Dialog(ctx).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(dialogBinding.root)
            setCanceledOnTouchOutside(true)
            setOnDismissListener { platformDialog = null }
        }

        dialogBinding.btnCancel.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnConfirm.setOnClickListener {
            val chosen = gridAdapter.currentSelection()
            if (chosen.isEmpty()) {
                ToastMaker.showShort(getString(R.string.explore_platform_min_one))
                return@setOnClickListener
            }
            dialog.dismiss()
            viewModel.updateEnabledPlatforms(chosen)
        }

        dialog.show()
        dialog.window?.let { window ->
            val dm = ctx.resources.displayMetrics
            val horizontalInset = ctx.dpToPx(20) * 2
            val maxHeight = (dm.heightPixels * 0.72f).toInt()
            window.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            window.setGravity(Gravity.CENTER)
            window.setLayout(
                (dm.widthPixels - horizontalInset).coerceAtLeast(ViewGroup.LayoutParams.WRAP_CONTENT),
                maxHeight,
            )
        }
        platformDialog = dialog
    }

    override fun onDestroyView() {
        platformDialog?.dismiss()
        platformDialog = null
        renderedPlatforms = emptyList()
        lastSelectedPlatform = null
        lastRenderedListPlatform = null
        chipMotions.clear()
        chipViews.clear()
        binding.rv.adapter = null
        super.onDestroyView()
    }
}
