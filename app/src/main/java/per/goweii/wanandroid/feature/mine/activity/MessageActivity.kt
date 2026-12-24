package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.databinding.ActivityTabHostBinding
import per.goweii.wanandroid.feature.mine.fragment.MessageReadedFragment
import per.goweii.wanandroid.feature.mine.fragment.MessageUnreadFragment
import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.indicator.MagicIndicatorUtils

/**
 * 站内消息容器页（新消息 / 历史消息双 Tab）。
 */
class MessageActivity :
    BaseBindingActivity<ActivityTabHostBinding>(ActivityTabHostBinding::inflate) {

    override fun initView(savedInstanceState: Bundle?) {
        binding.ab.actionBarFixedMagicIndicatorIvBack.apply {
            visibility = View.VISIBLE
            setOnClickListener { finish() }
        }
        binding.vp.configureStandard()
        val adapter = FixedFragmentPagerAdapter(this).apply {
            setTitles(getString(R.string.new_messages), getString(R.string.historical_messages))
            setFragmentFactories(
                { MessageUnreadFragment.create() },
                { MessageReadedFragment.create() },
            )
        }
        binding.vp.adapter = adapter
        MagicIndicatorUtils.commonNavigator(binding.ab.mi, binding.vp, adapter, null)
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, MessageActivity::class.java))
        }
    }
}
