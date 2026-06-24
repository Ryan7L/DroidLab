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
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.ActivityCollectionBinding
import com.ryan.wanandroid.ui.module.mine.ui.fragment.CollectionArticleFragment
import com.ryan.wanandroid.ui.module.mine.ui.fragment.CollectionLinkFragment
import com.ryan.wanandroid.ui.module.mine.vm.CollectionViewModel
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import per.goweii.actionbarex.ActionBarEx

/**
 * 收藏页面
 *
 */
class CollectionActivity : BaseMvvmActivity() {
    override val vm: CollectionViewModel by viewModels()
    override val vb: ActivityCollectionBinding by viewBinding(ActivityCollectionBinding::inflate)

    companion object {
        fun start(context: Context) {
            context.startActivity(Intent(context, CollectionActivity::class.java))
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
            adapter.setTitles(getString(R.string.article), getString(R.string.website))
            adapter.setFragmentList(
                CollectionArticleFragment.Companion.create(), CollectionLinkFragment.Companion.create()
            )
        }
        vp.adapter = mAdapter

        MagicIndicatorUtils.commonNavigator(
            ab.getView(R.id.mi), vp, mAdapter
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