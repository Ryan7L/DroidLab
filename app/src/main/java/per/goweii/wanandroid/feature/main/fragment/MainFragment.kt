package per.goweii.wanandroid.feature.main.fragment

import android.os.Bundle
import android.widget.FrameLayout
import androidx.core.view.updateLayoutParams
import androidx.viewpager2.widget.ViewPager2
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.config.SettingStore
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.databinding.FragmentMainBinding
import per.goweii.wanandroid.feature.home.fragment.HomeFragment
import per.goweii.wanandroid.feature.main.activity.MainActivity
import per.goweii.wanandroid.feature.main.adapter.MainTabAdapter
import per.goweii.wanandroid.feature.main.model.MainTabItem
import per.goweii.wanandroid.feature.mine.fragment.MineFragment
import per.goweii.wanandroid.feature.question.fragment.QuestionFragment
import per.goweii.wanandroid.ui.adapter.TabFragmentPagerAdapter
import per.goweii.wanandroid.ui.base.BaseBindingFragment

/**
 * 主界面 M3 胶囊底部导航容器 Fragment（首页 / 广场 / 问答 / 导航 / 我的，基于 [ViewPager2] + [TabFragmentPagerAdapter]）。
 */
class MainFragment :
    BaseBindingFragment<FragmentMainBinding>(FragmentMainBinding::inflate) {
    
    private var homePage: TabFragmentPagerAdapter.Page<MainTabItem>? = null
    private var squarePage: TabFragmentPagerAdapter.Page<MainTabItem>? = null
    private var qaPage: TabFragmentPagerAdapter.Page<MainTabItem>? = null
    private var naviPage: TabFragmentPagerAdapter.Page<MainTabItem>? = null
    private var minePage: TabFragmentPagerAdapter.Page<MainTabItem>? = null
    private var tabFragmentPagerAdapter: TabFragmentPagerAdapter<MainTabItem>? = null
    
    private val tabPageChangeCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageSelected(position: Int) {
            if (position != 0) {
                setSecondFloorExpanded(false)
                translateBottomBar(0f)
            }
            updateStatusIcons()
            AppEventBus.tryPost(AppEvent.CloseSecondFloor)
        }
    }
    
    override fun initView(savedInstanceState: Bundle?) {
        binding.vpTab.configureStandard()
        val adapter = TabFragmentPagerAdapter<MainTabItem>(
            this,
            binding.vpTab,
            binding.llBottomBar,
            R.layout.tab_item_main,
        )
        tabFragmentPagerAdapter = adapter
        adapter.setPages(createPages())
        binding.vpTab.registerOnPageChangeCallback(tabPageChangeCallback)
        updateStatusIcons()
    }
    
    override fun onStop() {
        tabFragmentPagerAdapter?.finishTabMotion()
        super.onStop()
    }
    
    override fun onDestroyView() {
        binding.vpTab.unregisterOnPageChangeCallback(tabPageChangeCallback)
        tabFragmentPagerAdapter?.release()
        tabFragmentPagerAdapter = null
        binding.vpTab.adapter = null
        super.onDestroyView()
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
        val currentPosition = binding.vpTab.currentItem
        val lastIndex = (tabFragmentPagerAdapter?.itemCount ?: 0) - 1
        val naviIndex = lastIndex - 1
        val qaIndex = if (qaPage != null) naviIndex - 1 else -1
        val dark = when {
            currentPosition == 0 ->
                childFragmentManager.fragments.filterIsInstance<HomeFragment>()
                    .firstOrNull()?.darkStatusIcons
            
            currentPosition == 1 ->
                childFragmentManager.fragments.filterIsInstance<SquareFragment>()
                    .firstOrNull()?.darkStatusIcons
            
            qaIndex >= 0 && currentPosition == qaIndex ->
                childFragmentManager.fragments.filterIsInstance<QuestionFragment>()
                    .firstOrNull()?.darkStatusIcons
            
            naviIndex >= 0 && currentPosition == naviIndex ->
                childFragmentManager.fragments.filterIsInstance<KnowledgeNavigationFragment>()
                    .firstOrNull()?.darkStatusIcons
            
            lastIndex >= 0 && currentPosition == lastIndex ->
                childFragmentManager.fragments.filterIsInstance<MineFragment>()
                    .firstOrNull()?.darkStatusIcons
            
            else -> null
        }
        (activity as? MainActivity)?.updateMainStatusIcons(dark)
    }
    
    override fun observeState() {
        collectWhenStarted(AppEventBus.events) { event ->
            if (isDetached) return@collectWhenStarted
            when (event) {
                is AppEvent.MessageUnreadCountChanged -> {
                    minePage?.data?.msgCount = event.count
                    tabFragmentPagerAdapter?.notifyPageDataChanged()
                }
                
                is AppEvent.HomeSettingChanged -> {
                    if (event.showQaChanged) {
                        tabFragmentPagerAdapter?.setPages(createPages())
                    }
                }
                
                else -> Unit
            }
        }
    }
    
    private fun createPages(): List<TabFragmentPagerAdapter.Page<MainTabItem>> {
        val pages = mutableListOf<TabFragmentPagerAdapter.Page<MainTabItem>>()
        
        val home = homePage ?: TabFragmentPagerAdapter.Page(
            R.string.homepage,
            { HomeFragment.create() },
            MainTabItem(getString(R.string.homepage), R.drawable.ic_nav_home, -1),
            MainTabAdapter(),
            fadeThrough = true,
        ).also { homePage = it }
        pages += home
        
        val square = squarePage ?: TabFragmentPagerAdapter.Page(
            2,
            { SquareFragment.create() },
            MainTabItem(getString(R.string.square), R.drawable.ic_nav_square, -1),
            MainTabAdapter(),
            fadeThrough = true,
        ).also { squarePage = it }
        pages += square
        
        if (SettingStore.getInstance().isShowQA) {
            val qa = qaPage ?: TabFragmentPagerAdapter.Page(
                3,
                { QuestionFragment.create() },
                MainTabItem(getString(R.string.qa), R.drawable.ic_nav_qa, -1),
                MainTabAdapter(),
                fadeThrough = true,
            ).also { qaPage = it }
            pages += qa
        } else {
            qaPage = null
        }
        
        val navi = naviPage ?: TabFragmentPagerAdapter.Page(
            4,
            { KnowledgeNavigationFragment.create() },
            MainTabItem(getString(R.string.navigation), R.drawable.ic_nav_navi, -1),
            MainTabAdapter(),
            fadeThrough = true,
        ).also { naviPage = it }
        pages += navi
        
        val mine = minePage ?: TabFragmentPagerAdapter.Page(
            5,
            { MineFragment.create() },
            MainTabItem(getString(R.string.mine), R.drawable.ic_nav_mine, -1),
            MainTabAdapter(),
            fadeThrough = true,
        ).also { minePage = it }
        pages += mine
        
        return pages
    }
    
    companion object {
        @JvmStatic
        fun create(): MainFragment = MainFragment()
    }
}
