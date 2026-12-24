package per.goweii.wanandroid.feature.main.fragment

import android.os.Bundle
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.databinding.FragmentKnowledgeNavigationBinding
import per.goweii.wanandroid.feature.knowledge.fragment.KnowledgeFragment
import per.goweii.wanandroid.feature.navigation.fragment.NaviFragment
import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.ui.indicator.MagicIndicatorUtils
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 导航/体系组合容器页（Kotlin + ViewBinding + ViewPager2，支持双击 Tab 与底栏回顶）。
 */
class KnowledgeNavigationFragment :
    BaseBindingFragment<FragmentKnowledgeNavigationBinding>(FragmentKnowledgeNavigationBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private lateinit var pagerAdapter: FixedFragmentPagerAdapter
    private var lastClickTime: Long = 0L
    private var lastClickPos: Int = 0

    override fun initView(savedInstanceState: Bundle?) {
        binding.vp.configureStandard()
        pagerAdapter = FixedFragmentPagerAdapter(this).apply {
            setTitles(getString(R.string.navigation), getString(R.string.architecture))
            setFragmentFactories({ NaviFragment.create() }, { KnowledgeFragment.create() })
        }
        binding.vp.adapter = pagerAdapter
        MagicIndicatorUtils.commonNavigator(
            binding.ab.mi,
            binding.vp,
            pagerAdapter,
        ) { pos ->
            notifyScrollTop(pos)
        }
    }

    override fun scrollTop() {
        if (isAdded && !isDetached && ::pagerAdapter.isInitialized) {
            val fragment = pagerAdapter.findFragmentAt(binding.vp.currentItem)
            if (fragment is RvScrollTopUtils.ScrollTop) {
                fragment.scrollTop()
            }
        }
    }

    private fun notifyScrollTop(pos: Int) {
        val now = System.currentTimeMillis()
        if (lastClickPos == pos && now - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            scrollTop()
        }
        lastClickPos = pos
        lastClickTime = now
    }

    companion object {
        @JvmStatic
        fun create(): KnowledgeNavigationFragment = KnowledgeNavigationFragment()
    }
}
