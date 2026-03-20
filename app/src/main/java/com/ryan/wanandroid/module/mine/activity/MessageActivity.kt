package com.ryan.wanandroid.module.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import butterknife.BindView
import per.goweii.actionbarex.ActionBarEx
import per.goweii.actionbarex.common.ActionIconView
import com.ryan.droidlab.core.adapter.FixedFragmentPagerAdapter
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.base.BasePresenter
import com.ryan.droidlab.core.base.BaseView
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.ActivityMessageBinding
import com.ryan.wanandroid.module.mine.fragment.MessageReadedFragment
import com.ryan.wanandroid.module.mine.fragment.MessageUnreadFragment
import com.ryan.wanandroid.utils.MagicIndicatorUtils

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class MessageActivity : BaseActivity<BasePresenter<BaseView>, ActivityMessageBinding>() {

//    @BindView(R.id.ab)
//    lateinit var ab: ActionBarEx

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