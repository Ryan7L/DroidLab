package com.ryan.wanandroid.module.main.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import com.ryan.droidlab.core.adapter.FixedFragmentPagerAdapter
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.utils.listener.SimpleCallback
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationBinding
import com.ryan.wanandroid.module.knowledge.fragment.KnowledgeFragment
import com.ryan.wanandroid.module.navigation.fragment.NaviFragment
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils

/**
 * @author CuiZhen
 * @date 2019/5/19
 * GitHub: https://github.com/goweii
 */
class KnowledgeNavigationFragment : BaseFragment<BasePresenter<*>, FragmentKnowledgeNavigationBinding>(),
    RvScrollTopUtils.ScrollTop {

    companion object {
        @JvmStatic
        fun create() = KnowledgeNavigationFragment()
    }

    private lateinit var mAdapter: FixedFragmentPagerAdapter
    private var lastClickTime = 0L
    private var lastClickPos = 0

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentKnowledgeNavigationBinding.inflate(inflater, container, false)

    override fun initPresenter(): BasePresenter<*>? = null

    override fun initView() {
        mAdapter = FixedFragmentPagerAdapter(childFragmentManager).apply {
            setTitles(getString(R.string.navigation), getString(R.string.architecture))
            setFragmentList(NaviFragment.create(), KnowledgeFragment.create())
        }
        binding.vp.adapter = mAdapter
        MagicIndicatorUtils.commonNavigator(
            binding.ab.getView(R.id.mi),
            binding.vp,
            mAdapter,
            object : SimpleCallback<Int> {
                override fun onResult(data: Int) {
                    notifyScrollTop(data)
                }
            }
        )
    }

    override fun loadData() {}

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            val fragment = mAdapter.getItem(binding.vp.currentItem)
            (fragment as? RvScrollTopUtils.ScrollTop)?.scrollTop()
        }
    }

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            val fragment = mAdapter.getItem(binding.vp.currentItem)
            (fragment as? RvScrollTopUtils.ScrollTop)?.scrollTop()
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }
}