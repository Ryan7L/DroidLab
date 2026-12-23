package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import per.goweii.actionbarex.common.ActionIconView
import per.goweii.refactory.base.BaseBindingActivity
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.databinding.ActivityMessageBinding
import per.goweii.wanandroid.feature.mine.fragment.MessageReadedFragment
import per.goweii.wanandroid.feature.mine.fragment.MessageUnreadFragment
import per.goweii.wanandroid.utils.MagicIndicatorUtils

/**
 * 站内消息容器页（新消息 / 历史消息双 Tab）。
 */
class MessageActivity :
    BaseBindingActivity<ActivityMessageBinding>(ActivityMessageBinding::inflate) {

    override fun initView(savedInstanceState: Bundle?) {
        binding.ab.getView<ActionIconView>(R.id.action_bar_fixed_magic_indicator_iv_back).apply {
            visibility = View.VISIBLE
            setOnClickListener { finish() }
        }
        val adapter = FixedFragmentPagerAdapter(supportFragmentManager).apply {
            setTitles(getString(R.string.new_messages), getString(R.string.historical_messages))
            setFragmentList(
                MessageUnreadFragment.create(),
                MessageReadedFragment.create(),
            )
        }
        binding.vp.adapter = adapter
        MagicIndicatorUtils.commonNavigator(binding.ab.getView(R.id.mi), binding.vp, adapter, null)
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, MessageActivity::class.java))
        }
    }
}
