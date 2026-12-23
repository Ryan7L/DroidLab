package per.goweii.wanandroid.feature.main.fragment

import android.os.Bundle
import androidx.viewpager.widget.ViewPager
import per.goweii.refactory.base.BaseBindingFragment
import per.goweii.refactory.event.AppEvent
import per.goweii.refactory.event.AppEventBus
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.adapter.TabFragmentPagerAdapter
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.FragmentMainBinding
import per.goweii.wanandroid.feature.home.fragment.HomeFragment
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
                AppEventBus.tryPost(AppEvent.CloseSecondFloor)
            }
        })

        EdgeToEdgeUtils.applyBottomSystemBarInset(binding.flBottomBar)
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
