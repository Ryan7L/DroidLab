package com.ryan.wanandroid.module.main.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.NonNull
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.viewpager.widget.ViewPager
import com.ryan.droidlab.core.adapter.TabFragmentPagerAdapter
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentMainBinding
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.event.MessageCountEvent
import com.ryan.wanandroid.event.SettingChangeEvent
import com.ryan.wanandroid.module.home.fragment.HomeFragment
import com.ryan.wanandroid.module.main.adapter.MainTabAdapter
import com.ryan.wanandroid.module.main.model.TabEntity
import com.ryan.wanandroid.module.mine.ui.fragment.MineFragment
import com.ryan.wanandroid.module.question.fragment.QuestionFragment
import com.ryan.wanandroid.utils.SettingUtils
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class MainFragment : BaseFragment<BasePresenter<*>, FragmentMainBinding>() {

    companion object {
        @JvmStatic
        fun create() = MainFragment()
    }

    private var mHomePage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private var mSquarePage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private var mNaviPage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private var mQAPage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private var mMinePage: TabFragmentPagerAdapter.Page<TabEntity>? = null
    private lateinit var mTabFragmentPagerAdapter: TabFragmentPagerAdapter<TabEntity>

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageCountEvent(event: MessageCountEvent) {
        if (isDetached) return
        mMinePage?.data?.setMsgCount(event.count)
        mTabFragmentPagerAdapter.notifyPageDataChanged()
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onSettingChangeEvent(event: SettingChangeEvent) {
        if (isDetached) return
        if (event.isShowQAChanged) {
            mTabFragmentPagerAdapter.setPages(createPages())
        }
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentMainBinding.inflate(inflater, container, false)

    override fun initPresenter(): BasePresenter<*>? = null

    override fun initView() {
        mTabFragmentPagerAdapter = TabFragmentPagerAdapter(
            childFragmentManager,
            binding.vpTab,
            binding.llBottomBar,
            R.layout.tab_item_main
        )
        mTabFragmentPagerAdapter.setPages(createPages())

        binding.vpTab.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {}
            override fun onPageSelected(position: Int) {
                CloseSecondFloorEvent().post()
            }
            override fun onPageScrollStateChanged(state: Int) {}
        })

        ViewCompat.setOnApplyWindowInsetsListener(binding.flBottomBar) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            binding.flBottomBar.setPadding(0, 0, 0, b)
            insets
        }
    }

    @NonNull
    private fun createPages(): List<TabFragmentPagerAdapter.Page<TabEntity>> {
        val pages = mutableListOf<TabFragmentPagerAdapter.Page<TabEntity>>()

        if (mHomePage == null) {
            mHomePage = TabFragmentPagerAdapter.Page(
                R.string.homepage,
                HomeFragment.create(),
                TabEntity(getString(R.string.homepage), R.drawable.ic_bottom_bar_home, -1),
                MainTabAdapter()
            )
        }
        pages.add(mHomePage!!)

        if (mSquarePage == null) {
            mSquarePage = TabFragmentPagerAdapter.Page(
                2,
                UserArticleFragment.create(),
                TabEntity(getString(R.string.square), R.drawable.ic_bottom_bar_square, -1),
                MainTabAdapter()
            )
        }
        pages.add(mSquarePage!!)

        if (SettingUtils.getInstance().isShowQA()) {
            if (mQAPage == null) {
                mQAPage = TabFragmentPagerAdapter.Page(
                    3,
                    QuestionFragment.create(),
                    TabEntity(getString(R.string.qa), R.drawable.ic_bottom_bar_ques, -1),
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
                KnowledgeNavigationFragment.create(),
                TabEntity(getString(R.string.navigation), R.drawable.ic_bottom_bar_navi, -1),
                MainTabAdapter()
            )
        }
        pages.add(mNaviPage!!)

        if (mMinePage == null) {
            mMinePage = TabFragmentPagerAdapter.Page(
                5,
                MineFragment.create(),
                TabEntity(getString(R.string.mine), R.drawable.ic_bottom_bar_mine, -1),
                MainTabAdapter()
            )
        }
        pages.add(mMinePage!!)

        return pages
    }

    override fun loadData() {}

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
    }
}