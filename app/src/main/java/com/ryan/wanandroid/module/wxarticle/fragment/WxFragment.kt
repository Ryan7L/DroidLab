package com.ryan.wanandroid.module.wxarticle.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import com.ryan.droidlab.core.adapter.MultiFragmentPagerAdapter
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentWxBinding
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.wxarticle.presenter.WxPresenter
import com.ryan.wanandroid.module.wxarticle.view.WxView
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator

class WxFragment : BaseFragment<WxPresenter, FragmentWxBinding>(), RvScrollTopUtils.ScrollTop,
    WxView {

    private lateinit var adapter: MultiFragmentPagerAdapter<ChapterBean, WxArticleFragment>
    private lateinit var commonNavigator: CommonNavigator
    private var lastClickTime = 0L
    private var lastClickPos = 0

    companion object {
        @JvmStatic
        fun create() = WxFragment()
    }

    override fun initPresenter(): WxPresenter? {
        return WxPresenter()
    }

    override fun initViewBinding(
        inflater: LayoutInflater, container: ViewGroup?
    ): FragmentWxBinding {
        return FragmentWxBinding.inflate(inflater, container, false)
    }

    override fun initView() {
        adapter = MultiFragmentPagerAdapter(childFragmentManager,
            object : MultiFragmentPagerAdapter.FragmentCreator<ChapterBean, WxArticleFragment> {
                override fun create(
                    data: ChapterBean?, pos: Int
                ): WxArticleFragment? {
                    return WxArticleFragment.create(data, pos)
                }

                override fun getTitle(data: ChapterBean): String? {
                    return data.name
                }

            })
        binding.vp.adapter = adapter
        commonNavigator =
            MagicIndicatorUtils.commonNavigator(binding.ab.getView(R.id.mi), binding.vp, adapter) {
                notifyScrollTop(it)
            }
    }

    override fun loadData() {
        presenter.getWxArticleChapters()
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            ScrollTopEvent(WxArticleFragment::class.java, binding.vp.currentItem).post()
        }
    }

    override fun getWxArticleChaptersSuccess(
        code: Int, data: List<ChapterBean>
    ) {
        adapter.dataList = data
        commonNavigator.notifyDataSetChanged()
    }

    override fun getWxArticleChaptersFailed(code: Int, msg: String?) {
        ToastMaker.showShort(msg)
    }

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            ScrollTopEvent(WxArticleFragment::class.java, binding.vp.currentItem).post()
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }
}