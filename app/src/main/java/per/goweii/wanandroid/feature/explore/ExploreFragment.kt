package per.goweii.wanandroid.feature.explore

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.PopupWindow
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.PageResult
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.dpToPx
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.ResUtils
import per.goweii.wanandroid.databinding.FragmentExploreBinding
import per.goweii.wanandroid.feature.explore.adapter.DailyNewsAdapter
import per.goweii.wanandroid.feature.explore.adapter.DailyNewsPlatformAdapter
import per.goweii.wanandroid.feature.explore.viewmodel.ExploreUiEvent
import per.goweii.wanandroid.feature.explore.viewmodel.ExploreViewModel
import per.goweii.wanandroid.feature.reader.ReaderActivity
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.core.config.SettingUtils

/**
 * 发现页（今日热榜，Kotlin + MVVM + StateFlow + BRVAH 4 + 本地刷新框架）。
 */
class ExploreFragment :
    BaseBindingFragment<FragmentExploreBinding>(FragmentExploreBinding::inflate) {

    private var pageVisible: Boolean = false
    private var platformPopup: PopupWindow? = null

    private val viewModel by viewModels<ExploreViewModel> {
        viewModelFactory {
            ExploreViewModel(
                repository = appContainer.exploreRepository,
                initialPlatform = SettingUtils.getInstance().dailyNewsPlatform,
                onPlatformChanged = { SettingUtils.getInstance().dailyNewsPlatform = it },
            )
        }
    }

    override fun initView(savedInstanceState: Bundle?) {
        val arrowDrawable = ContextCompat.getDrawable(requireContext(), R.drawable.ic_down)!!.mutate()
        arrowDrawable.setTint(requireContext().themeColor(R.attr.colorHeaderContent))
        arrowDrawable.setBounds(0, 0, arrowDrawable.intrinsicWidth, arrowDrawable.intrinsicHeight)
        binding.abc.titleView.maxWidth = requireContext().dpToPx(300)
        binding.abc.titleView.compoundDrawablePadding =
            ResUtils.getDimens(R.dimen.margin_very_thin).toInt()
        binding.abc.titleView.setCompoundDrawablesRelative(null, null, arrowDrawable, null)
        updateTitle(viewModel.uiState.value.platform)
        binding.abc.titleView.setOnClickListener {
            showChoicePlatformDialog()
        }

        with(binding.srl) {
            setEnableAutoLoadMore(false)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            setEnablePureScrollMode(false)
            setEnableRefresh(true)
            setEnableLoadMore(false)
            bindPageRequests(viewLifecycleOwner) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    PageResult.Cancelled
                }
            }
        }

        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = DailyNewsAdapter { item ->
            ReaderActivity.start(
                requireContext(),
                item.url,
                item.title,
                -1,
                false,
                "",
                -1,
            )
        }

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as DailyNewsAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            updateTitle(state.platform)
            adapter.currentPlatform = state.platform
            adapter.submitList(state.items)
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is ExploreUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        if (pageVisible) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        pageVisible = menuVisible
        if (menuVisible && view != null) {
            viewModel.loadInitialIfNeeded()
        }
    }

    private fun showChoicePlatformDialog() {
        platformPopup?.dismiss()
        val hostContext = context ?: return
        val selectedPlatform = viewModel.uiState.value.platform
        val rootContainer = FrameLayout(hostContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(hostContext.themeColor(R.attr.colorDialogScrim))
            setOnClickListener { platformPopup?.dismiss() }
        }
        val contentView = LayoutInflater.from(hostContext)
            .inflate(R.layout.dialog_choice_daily_news_platform, rootContainer, false)
        contentView.isClickable = true
        val lp = (contentView.layoutParams as? FrameLayout.LayoutParams)
            ?: FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        rootContainer.addView(contentView, lp)

        val rv = contentView.findViewById<RecyclerView>(R.id.dialog_choice_daily_news_platform_rv)
        rv.layoutManager = LinearLayoutManager(hostContext)
        rv.adapter = DailyNewsPlatformAdapter(
            platforms = DailyNewsPlatform.entries.sortedBy { it.platformName },
            selectedPlatform = selectedPlatform,
            onPlatformClick = { platform ->
                platformPopup?.dismiss()
                viewModel.selectPlatform(platform)
            },
        )

        val popup = PopupWindow(
            rootContainer,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            true,
        ).apply {
            isOutsideTouchable = true
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            setOnDismissListener { platformPopup = null }
        }
        platformPopup = popup
        popup.showAsDropDown(binding.topBar)
    }

    @SuppressLint("SetTextI18n")
    private fun updateTitle(platform: DailyNewsPlatform) {
        val titleName = requireContext().getString(R.string.today_trending)
        binding.abc.titleView.text = "$titleName·${platform.platformName}"
    }

    override fun onDestroyView() {
        platformPopup?.dismiss()
        platformPopup = null
        binding.rv.adapter = null
        super.onDestroyView()
    }
}
