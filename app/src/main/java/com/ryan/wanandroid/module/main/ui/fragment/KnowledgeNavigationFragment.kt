package com.ryan.wanandroid.module.main.ui.fragment

import androidx.fragment.app.viewModels
import com.ryan.wanandroid.core.adapter.FixedFragmentPagerAdapter
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.utils.listener.SimpleCallback
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationBinding
import com.ryan.wanandroid.module.knowledge.ui.fragment.KnowledgeFragment
import com.ryan.wanandroid.module.navigation.ui.NaviFragment
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
class KnowledgeNavigationFragment : BaseMvvmFragment(),
    RvScrollTopUtils.ScrollTop {

    override val vb: FragmentKnowledgeNavigationBinding by viewBinding(FragmentKnowledgeNavigationBinding::inflate)
    override val vm: BaseViewModel by viewModels()
    companion object {
        @JvmStatic
        fun create() = KnowledgeNavigationFragment()
    }

    private lateinit var mAdapter: FixedFragmentPagerAdapter
    private var lastClickTime = 0L
    private var lastClickPos = 0


    override fun initViews() {
        mAdapter = FixedFragmentPagerAdapter(childFragmentManager).apply {
            setTitles(getString(R.string.navigation), getString(R.string.architecture))
            setFragmentList(NaviFragment.create(), KnowledgeFragment.create())
        }
        vb.vp.adapter = mAdapter
        MagicIndicatorUtils.commonNavigator(
            vb.ab.getView(R.id.mi),
            vb.vp,
            mAdapter,
            object : SimpleCallback<Int> {
                override fun onResult(data: Int) {
                    notifyScrollTop(data)
                }
            }
        )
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