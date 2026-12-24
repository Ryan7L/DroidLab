package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.databinding.ActivityHostInterruptBinding
import per.goweii.wanandroid.feature.mine.fragment.HostBlackFragment
import per.goweii.wanandroid.feature.mine.fragment.HostWhiteFragment
import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.indicator.MagicIndicatorUtils
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 网页域名拦截白名单/黑名单管理容器页。
 */
class HostInterruptActivity :
    BaseBindingActivity<ActivityHostInterruptBinding>(ActivityHostInterruptBinding::inflate) {

    private lateinit var pagerAdapter: FixedFragmentPagerAdapter
    private var lastClickTime: Long = 0L
    private var lastClickPos: Int = 0

    override fun initView(savedInstanceState: Bundle?) {
        val ivBack = binding.ab.actionBarFixedMagicIndicatorIvBack
        ivBack.visibility = View.VISIBLE
        ivBack.setOnClickListener { finish() }

        binding.vp.configureStandard()
        pagerAdapter = FixedFragmentPagerAdapter(this).apply {
            setTitles(getString(R.string.whitelist), getString(R.string.blacklist))
            setFragmentFactories({ HostWhiteFragment.create() }, { HostBlackFragment.create() })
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

    private fun notifyScrollTop(pos: Int) {
        val now = System.currentTimeMillis()
        if (lastClickPos == pos && now - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            val fragment = pagerAdapter.findFragmentAt(pos)
            if (fragment is RvScrollTopUtils.ScrollTop) {
                fragment.scrollTop()
            }
        }
        lastClickPos = pos
        lastClickTime = now
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, HostInterruptActivity::class.java))
        }
    }
}
