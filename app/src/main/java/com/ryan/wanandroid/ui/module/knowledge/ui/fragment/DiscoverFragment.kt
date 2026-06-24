package com.ryan.wanandroid.ui.module.knowledge.ui.fragment

import androidx.fragment.app.viewModels
import com.ryan.wanandroid.common.adapter.FixedFragmentPagerAdapter
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationBinding
import com.ryan.wanandroid.ui.module.navigation.ui.ResourceFragment
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils

/**
 * 发现界面，包含 资源页面和 体系页面
 *
 *
 */
class DiscoverFragment : BaseMvvmFragment(),
    RvScrollTopUtils.ScrollTop {

    override val vb: FragmentKnowledgeNavigationBinding by viewBinding(
        FragmentKnowledgeNavigationBinding::inflate)
    override val vm: BaseViewModel by viewModels()
    companion object {
        @JvmStatic
        fun create() = DiscoverFragment()
    }

    private lateinit var mAdapter: FixedFragmentPagerAdapter
    private var lastClickTime = 0L
    private var lastClickPos = 0


    override fun initViews() {
        mAdapter = FixedFragmentPagerAdapter(childFragmentManager).apply {
            setTitles(getString(R.string.navigation), getString(R.string.architecture))
            setFragmentList(ResourceFragment.create(), KnowledgeNavFragment.create())
        }
        vb.vp.adapter = mAdapter
        MagicIndicatorUtils.commonNavigator(
            vb.ab.getView(R.id.mi),
            vb.vp,
            mAdapter
        ) { data -> notifyScrollTop(data) }
    }


    override fun scrollTop() {
        if (isAdded && !isDetached) {
            val fragment = mAdapter.getItem(vb.vp.currentItem)
            (fragment as? RvScrollTopUtils.ScrollTop)?.scrollTop()
        }
    }

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            val fragment = mAdapter.getItem(vb.vp.currentItem)
            (fragment as? RvScrollTopUtils.ScrollTop)?.scrollTop()
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }
}