package per.goweii.wanandroid.feature.mine.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.databinding.ActivityCollectionBinding
import per.goweii.wanandroid.feature.mine.fragment.CollectionArticleFragment
import per.goweii.wanandroid.feature.mine.fragment.CollectionLinkFragment
import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.indicator.MagicIndicatorUtils
import per.goweii.wanandroid.ui.util.RvScrollTopUtils

/**
 * 我的收藏容器页（文章 / 网址双 Tab，完整保留 MagicIndicator 与双击置顶交互）。
 */
class CollectionActivity :
    BaseBindingActivity<ActivityCollectionBinding>(ActivityCollectionBinding::inflate) {

    private lateinit var pagerAdapter: FixedFragmentPagerAdapter
    private var lastClickTime: Long = 0L
    private var lastClickPos: Int = 0

    override fun initView(savedInstanceState: Bundle?) {
        val ivBack = binding.ab.actionBarFixedMagicIndicatorIvBack
        ivBack.visibility = View.VISIBLE
        ivBack.setOnClickListener { finish() }

        binding.vp.configureStandard()
        pagerAdapter = FixedFragmentPagerAdapter(this).apply {
            setTitles(getString(R.string.article), getString(R.string.website))
            setFragmentFactories(
                { CollectionArticleFragment.create() },
                { CollectionLinkFragment.create() },
            )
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
            (pagerAdapter.findFragmentAt(pos) as? RvScrollTopUtils.ScrollTop)?.scrollTop()
        }
        lastClickPos = pos
        lastClickTime = now
    }

    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, CollectionActivity::class.java))
        }
    }
}
