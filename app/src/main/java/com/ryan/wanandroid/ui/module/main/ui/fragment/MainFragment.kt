package com.ryan.wanandroid.ui.module.main.ui.fragment

import androidx.annotation.NonNull
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.viewModels
import androidx.viewpager.widget.ViewPager
import com.ryan.wanandroid.common.adapter.TabFragmentPagerAdapter
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentMainBinding
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.event.MessageCountEvent
import com.ryan.wanandroid.event.SettingChangeEvent
import com.ryan.wanandroid.model.model.TabItemModel
import com.ryan.wanandroid.ui.adapter.MainTabAdapter
import com.ryan.wanandroid.ui.module.home.ui.fragment.HomeFragment
import com.ryan.wanandroid.ui.module.knowledge.ui.fragment.DiscoverFragment
import com.ryan.wanandroid.ui.module.mine.ui.fragment.MineFragment
import com.ryan.wanandroid.ui.module.question.ui.QuestionFragment
import com.ryan.wanandroid.utils.SettingUtils
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * 主页面
 *
 */
class MainFragment : BaseMvvmFragment() {
    override val vb: FragmentMainBinding by viewBinding(FragmentMainBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    companion object {
        @JvmStatic
        fun create() = MainFragment()
    }

    private var mHomePage: TabFragmentPagerAdapter.Page<TabItemModel>? = null
    private var mSquarePage: TabFragmentPagerAdapter.Page<TabItemModel>? = null
    private var mNaviPage: TabFragmentPagerAdapter.Page<TabItemModel>? = null
    private var mQAPage: TabFragmentPagerAdapter.Page<TabItemModel>? = null
    private var mMinePage: TabFragmentPagerAdapter.Page<TabItemModel>? = null
    private lateinit var mTabFragmentPagerAdapter: TabFragmentPagerAdapter<TabItemModel>

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageCountEvent(event: MessageCountEvent) {
        if (isDetached) return
        mMinePage?.data?.msgCount = (event.count)
        mTabFragmentPagerAdapter.notifyPageDataChanged()
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onSettingChangeEvent(event: SettingChangeEvent) {
        if (isDetached) return
        if (event.isShowQAChanged) {
            mTabFragmentPagerAdapter.setPages(createPages())
        }
    }

    override val isRegisterEventBus: Boolean
        get() = true
    
    override fun initViews() {
        mTabFragmentPagerAdapter = TabFragmentPagerAdapter(
            childFragmentManager,
            vb.vpTab,
            vb.llBottomBar,
            R.layout.tab_item_main
        )
        mTabFragmentPagerAdapter.setPages(createPages())

        vb.vpTab.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}
            override fun onPageSelected(position: Int) {
                CloseSecondFloorEvent().post()
            }
            override fun onPageScrollStateChanged(state: Int) {}
        })

        ViewCompat.setOnApplyWindowInsetsListener(vb.flBottomBar) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            vb.flBottomBar.setPadding(0, 0, 0, b)
            insets
        }
    }

    @NonNull
    private fun createPages(): List<TabFragmentPagerAdapter.Page<TabItemModel>> {
        val pages = mutableListOf<TabFragmentPagerAdapter.Page<TabItemModel>>()

        if (mHomePage == null) {
            mHomePage = TabFragmentPagerAdapter.Page(
                R.string.homepage,
                HomeFragment.create(),
                TabItemModel(getString(R.string.homepage), R.drawable.ic_bottom_bar_home, -1),
                MainTabAdapter()
            )
        }
        pages.add(mHomePage!!)

        if (mSquarePage == null) {
            mSquarePage = TabFragmentPagerAdapter.Page(
                2,
                SquareFragment.create(),
                TabItemModel(getString(R.string.square), R.drawable.ic_bottom_bar_square, -1),
                MainTabAdapter()
            )
        }
        pages.add(mSquarePage!!)

        if (SettingUtils.getInstance().isShowQA()) {
            if (mQAPage == null) {
                mQAPage = TabFragmentPagerAdapter.Page(
                    3,
                    QuestionFragment.create(),
                    TabItemModel(getString(R.string.qa), R.drawable.ic_bottom_bar_ques, -1),
                    MainTabAdapter()
                )
            }
            pages.add(mQAPage!!)
        } else {
            mQAPage = null
        }

        if (mNaviPage == null) {
            mNaviPage = TabFragmentPagerAdapter.Page(
                4,
                DiscoverFragment.create(),
                TabItemModel(getString(R.string.navigation), R.drawable.ic_bottom_bar_navi, -1),
                MainTabAdapter()
            )
        }
        pages.add(mNaviPage!!)

        if (mMinePage == null) {
            mMinePage = TabFragmentPagerAdapter.Page(
                5,
                MineFragment.create(),
                TabItemModel(getString(R.string.mine), R.drawable.ic_bottom_bar_mine, -1),
                MainTabAdapter()
            )
        }
        pages.add(mMinePage!!)

        return pages
    }

}