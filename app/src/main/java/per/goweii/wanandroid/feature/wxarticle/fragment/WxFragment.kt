package per.goweii.wanandroid.feature.wxarticle.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.ui.adapter.MultiFragmentPagerAdapter
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentWxBinding
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxUiEvent
import per.goweii.wanandroid.feature.wxarticle.viewmodel.WxViewModel
import per.goweii.wanandroid.ui.indicator.MagicIndicatorUtils
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 公众号容器页（Kotlin + MVVM + ViewPager + MagicIndicator，完整保留原版 UI 样式）。
 */
class WxFragment :
    BaseBindingFragment<FragmentWxBinding>(FragmentWxBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private val viewModel by viewModels<WxViewModel> {
        viewModelFactory { WxViewModel(appContainer.wxArticleRepository) }
    }

    private lateinit var pagerAdapter: MultiFragmentPagerAdapter<ChapterModel, WxArticleFragment>
    private var commonNavigator: CommonNavigator? = null
    private var lastSubmittedChapters: List<ChapterModel> = emptyList()
    private var lastClickTime = 0L
    private var lastClickPos = 0

    override fun initView(savedInstanceState: Bundle?) {
        lastSubmittedChapters = emptyList()
        binding.vp.configureStandard()
        pagerAdapter = MultiFragmentPagerAdapter(
            this,
            object : MultiFragmentPagerAdapter.FragmentCreator<ChapterModel, WxArticleFragment> {
                override fun create(data: ChapterModel, pos: Int): WxArticleFragment =
                    WxArticleFragment.create(data.id, pos)

                override fun getTitle(data: ChapterModel): String = data.name

                override fun getItemId(data: ChapterModel, pos: Int): Long = data.id.toLong()
            },
        )
        binding.vp.adapter = pagerAdapter
        commonNavigator = MagicIndicatorUtils.commonNavigator(
            binding.ab.root,
            binding.vp,
            pagerAdapter,
        ) { pos ->
            notifyScrollTop(pos)
        }
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            if (state.chapters != lastSubmittedChapters) {
                lastSubmittedChapters = state.chapters
                pagerAdapter.setDataList(state.chapters)
                commonNavigator?.notifyDataSetChanged()
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is WxUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        viewModel.loadInitialIfNeeded()
    }

    override fun scrollTop() {
        if (view != null) {
            viewModel.requestScrollTop(binding.vp.currentItem)
        }
    }

    override fun onDestroyView() {
        commonNavigator = null
        lastSubmittedChapters = emptyList()
        super.onDestroyView()
    }

    private fun notifyScrollTop(pos: Int) {
        val now = System.currentTimeMillis()
        if (lastClickPos == pos && now - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            viewModel.requestScrollTop(binding.vp.currentItem)
        }
        lastClickPos = pos
        lastClickTime = now
    }

    companion object {
        @JvmStatic
        fun create(): WxFragment = WxFragment()
    }
}
