package per.goweii.wanandroid.feature.main.fragment

import android.os.Bundle
import android.widget.FrameLayout
import androidx.core.view.updateLayoutParams
import androidx.viewpager.widget.ViewPager
import per.goweii.wanandroid.base.BaseBindingFragment
import per.goweii.wanandroid.event.AppEvent
import per.goweii.wanandroid.event.AppEventBus
import per.goweii.wanandroid.ext.collectWhenStarted
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.adapter.TabFragmentPagerAdapter
import per.goweii.wanandroid.databinding.FragmentMainBinding
import per.goweii.wanandroid.feature.home.fragment.HomeFragment
import per.goweii.wanandroid.feature.main.activity.MainActivity
import per.goweii.wanandroid.feature.main.adapter.MainTabAdapter
import per.goweii.wanandroid.feature.main.model.TabEntity
import per.goweii.wanandroid.feature.mine.fragment.MineFragment
import per.goweii.wanandroid.feature.question.fragment.QuestionFragment
import per.goweii.wanandroid.utils.SettingUtils

/**
 * 主界面底部导航容器 Fragment（首页 / 广场 / [问答] / 导航 / 我的）。
 */
class MainFragment :
    BaseBindingFragment<FragmentMainBinding>(FragmentMainBinding::inflate) {

    private var homePage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private var squarePage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private var qaPage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private var naviPage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private var minePage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private lateinit var tabFragmentPagerAdapter: TabFragmentPagerAdapter<TabEntity>

    override fun initView(savedInstanceState: Bundle?) {
        tabFragmentPagerAdapter = TabFragmentPagerAdapter(
            childFragmentManager,
            binding.vpTab,
            binding.llBottomBar,
            R.layout.tab_item_main,
        )
        tabFragmentPagerAdapter.setPages(createPages())

        binding.vpTab.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                if (position != 0) {
                    setSecondFloorExpanded(false)
                    translateBottomBar(0f)
                }
                updateStatusIcons()
                AppEventBus.tryPost(AppEvent.CloseSecondFloor)
            }
        })

        updateStatusIcons()
    }

    // 普通页面在底栏上方结束。二楼复用这块空间放置抽屉把手，系统导航栏始终由 Activity 避让。
    fun setSecondFloorExpanded(expanded: Boolean) {
        if (view == null) return
        val margin = if (expanded) 0 else resources.getDimensionPixelSize(R.dimen.bottom_bar_height)
        val params = binding.vpTab.layoutParams as FrameLayout.LayoutParams
        if (params.bottomMargin != margin) {
            binding.vpTab.updateLayoutParams<FrameLayout.LayoutParams> { bottomMargin = margin }
        }
    }

    fun translateBottomBar(fraction: Float) {
        if (view == null) return
        val progress = if (binding.vpTab.currentItem == 0) fraction else 0f
        binding.flBottomBar.translationY = binding.flBottomBar.height * progress
    }

    fun updateStatusIcons() {
        if (view == null) return
        val home = childFragmentManager.fragments.filterIsInstance<HomeFragment>().firstOrNull()
        val dark = if (binding.vpTab.currentItem == 0) home?.darkStatusIcons else null
        (activity as? MainActivity)?.updateMainStatusIcons(dark)
    }

    override fun observeState() {
        collectWhenStarted(AppEventBus.events) { event ->
            if (isDetached) return@collectWhenStarted
            when (event) {
                is AppEvent.MessageUnreadCountChanged -> {
                    minePage?.data?.msgCount = event.count
                    tabFragmentPagerAdapter.notifyPageDataChanged()
                }

                is AppEvent.HomeSettingChanged -> {
                    if (event.showQaChanged) {
                        tabFragmentPagerAdapter.setPages(createPages())
                    }
                }

                else -> Unit
            }
        }
    }

    private fun createPages(): List<TabFragmentPagerAdapter.Page<TabEntity>> {
        val pages = mutableListOf<TabFragmentPagerAdapter.Page<TabEntity>>()

        val home = homePage ?: TabFragmentPagerAdapter.Page(
            R.string.homepage,
            HomeFragment.create(),
            TabEntity(getString(R.string.homepage), R.drawable.ic_bottom_bar_home, -1),
            MainTabAdapter(),
        ).also { homePage = it }
        pages += home

        val square = squarePage ?: TabFragmentPagerAdapter.Page(
            2,
            UserArticleFragment.create(),
            TabEntity(getString(R.string.square), R.drawable.ic_bottom_bar_square, -1),
            MainTabAdapter(),
        ).also { squarePage = it }
        pages += square

        if (SettingUtils.getInstance().isShowQA) {
            val qa = qaPage ?: TabFragmentPagerAdapter.Page(
                3,
                QuestionFragment.create(),
                TabEntity(getString(R.string.qa), R.drawable.ic_bottom_bar_ques, -1),
                MainTabAdapter(),
            ).also { qaPage = it }
            pages += qa
        } else {
            qaPage = null
        }

        val navi = naviPage ?: TabFragmentPagerAdapter.Page(
            4,
            KnowledgeNavigationFragment.create(),
            TabEntity(getString(R.string.navigation), R.drawable.ic_bottom_bar_navi, -1),
            MainTabAdapter(),
        ).also { naviPage = it }
        pages += navi

        val mine = minePage ?: TabFragmentPagerAdapter.Page(
            5,
            MineFragment.create(),
            TabEntity(getString(R.string.mine), R.drawable.ic_bottom_bar_mine, -1),
            MainTabAdapter(),
        ).also { minePage = it }
        pages += mine

        return pages
    }

    companion object {
        @JvmStatic
        fun create(): MainFragment = MainFragment()
    }
}
