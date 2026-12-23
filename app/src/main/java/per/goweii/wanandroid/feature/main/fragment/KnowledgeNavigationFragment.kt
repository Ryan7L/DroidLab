package per.goweii.wanandroid.feature.main.fragment

import android.os.Bundle
import per.goweii.refactory.base.BaseBindingFragment
import per.goweii.wanandroid.R
import per.goweii.wanandroid.common.Config
import per.goweii.wanandroid.core.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.databinding.FragmentKnowledgeNavigationBinding
import per.goweii.wanandroid.feature.knowledge.fragment.KnowledgeFragment
import per.goweii.wanandroid.feature.navigation.fragment.NaviFragment
import per.goweii.wanandroid.utils.MagicIndicatorUtils
import per.goweii.wanandroid.utils.RvScrollTopUtils

/**
 * 导航/体系组合容器页（Kotlin + ViewBinding，支持双击 Tab 与底栏回顶）。
 */
class KnowledgeNavigationFragment :
    BaseBindingFragment<FragmentKnowledgeNavigationBinding>(FragmentKnowledgeNavigationBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private lateinit var pagerAdapter: FixedFragmentPagerAdapter
    private var lastClickTime: Long = 0L
    private var lastClickPos: Int = 0

    override fun initView(savedInstanceState: Bundle?) {
        pagerAdapter = FixedFragmentPagerAdapter(childFragmentManager).apply {
            setTitles(getString(R.string.navigation), getString(R.string.architecture))
            setFragmentList(NaviFragment.create(), KnowledgeFragment.create())
        }
        binding.vp.adapter = pagerAdapter
        MagicIndicatorUtils.commonNavigator(
            binding.ab.getView(R.id.mi),
            binding.vp,
            pagerAdapter,
        ) { pos ->
            notifyScrollTop(pos)
        }
    }

    override fun scrollTop() {
        if (isAdded && !isDetached && ::pagerAdapter.isInitialized) {
            val fragment = pagerAdapter.getItem(binding.vp.currentItem)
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
