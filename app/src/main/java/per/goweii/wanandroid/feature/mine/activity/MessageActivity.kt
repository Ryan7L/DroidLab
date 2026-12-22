package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import per.goweii.actionbarex.common.ActionIconView
import per.goweii.wanandroid.core.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.core.base.BaseActivity
import per.goweii.wanandroid.core.base.BasePresenter
import per.goweii.wanandroid.core.base.BaseView
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ActivityMessageBinding
import per.goweii.wanandroid.feature.mine.fragment.MessageReadedFragment
import per.goweii.wanandroid.feature.mine.fragment.MessageUnreadFragment
import per.goweii.wanandroid.utils.MagicIndicatorUtils

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class MessageActivity : BaseActivity<BasePresenter<BaseView>, ActivityMessageBinding>() {

    companion object {
        @JvmStatic
        fun start(context: Context) {
            val intent = Intent(context, MessageActivity::class.java)
            context.startActivity(intent)
        }
    }

    override fun initViewBinding(inflater: LayoutInflater): ActivityMessageBinding {
        return ActivityMessageBinding.inflate(inflater)
    }

    override fun initPresenter(): BasePresenter<BaseView>? = null

    override fun initView() {
        binding.ab.getView<ActionIconView>(R.id.action_bar_fixed_magic_indicator_iv_back).apply {
            visibility = View.VISIBLE
            setOnClickListener {
                finish()
            }
        }
        val adapter = FixedFragmentPagerAdapter(supportFragmentManager)
        adapter.setTitles(getString(R.string.new_messages),getString(R.string.historical_messages))
        adapter.setFragmentList(
                MessageUnreadFragment.create(),
                MessageReadedFragment.create()
        )
        binding.vp.adapter = adapter
        MagicIndicatorUtils.commonNavigator(binding.ab.getView(R.id.mi), binding.vp, adapter, null)
    }

    override fun loadData() {}
}