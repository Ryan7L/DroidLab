package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.ImageView
import androidx.activity.viewModels
import androidx.fragment.app.Fragment
import androidx.viewpager.widget.ViewPager
import com.ryan.wanandroid.common.adapter.FixedFragmentPagerAdapter
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.base.mvvm.vm.BaseViewModel
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.ActivityHostInterruptBinding
import com.ryan.wanandroid.ui.module.mine.ui.fragment.HostInterruptFragment
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import per.goweii.actionbarex.ActionBarEx

/**
 * 网址拦截页面
 *
 */
class HostInterruptActivity : BaseMvvmActivity() {
    override val vb: ActivityHostInterruptBinding by viewBinding(ActivityHostInterruptBinding::inflate)
    override val vm: BaseViewModel by viewModels()

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, HostInterruptActivity::class.java))
        }
    }

    private lateinit var ab: ActionBarEx
    private lateinit var vp: ViewPager

    private lateinit var mAdapter: FixedFragmentPagerAdapter
    private var lastClickTime = 0L
    private var lastClickPos = 0


    override fun initViews() {
        ab = vb.ab
        vp = vb.vp

        val ivBack = ab.getView<ImageView>(R.id.action_bar_fixed_magic_indicator_iv_back)
        ivBack.visibility = View.VISIBLE
        ivBack.setOnClickListener { finish() }

        mAdapter = FixedFragmentPagerAdapter(supportFragmentManager).also { adapter ->
            adapter.setTitles(getString(R.string.whitelist), getString(R.string.blacklist))
            adapter.setFragmentList(
                HostInterruptFragment.create(HostInterruptFragment.Mode.WHITE),
                HostInterruptFragment.create(HostInterruptFragment.Mode.BLACK),
            )
        }
        vp.adapter = mAdapter

        MagicIndicatorUtils.commonNavigator(
            ab.getView(R.id.mi),
            vp,
            mAdapter
        ) { data -> notifyScrollTop(data) }
    }

    override fun loadData() {}

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            val fragment: Fragment? = mAdapter.getItem(pos)
            if (fragment is RvScrollTopUtils.ScrollTop) {
                fragment.scrollTop()
            }
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }
}