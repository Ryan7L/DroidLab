package com.ryan.wanandroid.feature.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.view.View
import androidx.activity.viewModels
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.adapter.FixedFragmentPagerAdapter
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityMessageBinding
import com.ryan.wanandroid.feature.mine.ui.fragment.MessageReadedFragment
import com.ryan.wanandroid.feature.mine.ui.fragment.MessageUnreadFragment
import com.ryan.wanandroid.feature.mine.vm.MessageViewModel
import com.ryan.wanandroid.common.utils.MagicIndicatorUtils
import per.goweii.actionbarex.common.ActionIconView

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class MessageActivity : BaseMvvmActivity() {
    override val vb: ActivityMessageBinding by viewBinding(ActivityMessageBinding::inflate)
    override val vm: MessageViewModel by viewModels()


    companion object {
        @JvmStatic
        fun start(context: Context) {
            val intent = Intent(context, MessageActivity::class.java)
            context.startActivity(intent)
        }
    }

    override fun initViews() {
        vb.ab.getView<ActionIconView>(R.id.action_bar_fixed_magic_indicator_iv_back).apply {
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
        vb.vp.adapter = adapter
        MagicIndicatorUtils.commonNavigator(vb.ab.getView(R.id.mi), vb.vp, adapter, null)
    }

    override fun loadData() {}
}