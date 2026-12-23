package per.goweii.wanandroid.feature.explore

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.scwang.smart.refresh.layout.ktx.PageResult
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.anylayer.AnyLayer
import per.goweii.anylayer.ktx.backgroundDimDefault
import per.goweii.anylayer.ktx.contentView
import per.goweii.anylayer.ktx.direction
import per.goweii.anylayer.ktx.horizontal
import per.goweii.anylayer.ktx.onBindData
import per.goweii.anylayer.ktx.vertical
import per.goweii.anylayer.popup.PopupLayer
import per.goweii.refactory.base.BaseBindingFragment
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.di.viewModelFactory
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.refactory.ext.dpToPx
import per.goweii.refactory.ui.state.PageViewState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.ResUtils
import per.goweii.wanandroid.databinding.FragmentExploreBinding
import per.goweii.wanandroid.feature.explore.adapter.DailyNewsAdapter
import per.goweii.wanandroid.feature.explore.adapter.DailyNewsPlatformAdapter
import per.goweii.wanandroid.feature.explore.viewmodel.ExploreUiEvent
import per.goweii.wanandroid.feature.explore.viewmodel.ExploreViewModel
import per.goweii.wanandroid.feature.reader.ReaderActivity
import per.goweii.wanandroid.utils.MultiStateUtils
import per.goweii.wanandroid.utils.SettingUtils

/**
 * 发现页（今日热榜，Kotlin + MVVM + StateFlow + BRVAH 4 + 本地刷新框架）。
 */
class ExploreFragment :
    BaseBindingFragment<FragmentExploreBinding>(FragmentExploreBinding::inflate) {

    private var pageVisible: Boolean = false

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
        val selectedPlatform = viewModel.uiState.value.platform
        AnyLayer.popup(binding.topBar)
            .backgroundDimDefault()
            .direction(PopupLayer.Align.Direction.VERTICAL)
            .horizontal(PopupLayer.Align.Horizontal.CENTER)
            .vertical(PopupLayer.Align.Vertical.BELOW)
            .contentView(R.layout.dialog_choice_daily_news_platform)
            .onBindData layer@{
                val rv = requireView<RecyclerView>(R.id.dialog_choice_daily_news_platform_rv)
                rv.layoutManager = LinearLayoutManager(requireContext())
                rv.adapter = DailyNewsPlatformAdapter(
                    platforms = DailyNewsPlatform.entries.sortedBy { it.platformName },
                    selectedPlatform = selectedPlatform,
                    onPlatformClick = { platform ->
                        this@layer.dismiss()
                        viewModel.selectPlatform(platform)
                    },
                )
            }
            .show()
    }

    @SuppressLint("SetTextI18n")
    private fun updateTitle(platform: DailyNewsPlatform) {
        val titleName = requireContext().getString(R.string.today_trending)
        binding.abc.titleView.text = "$titleName·${platform.platformName}"
    }

    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }
}
