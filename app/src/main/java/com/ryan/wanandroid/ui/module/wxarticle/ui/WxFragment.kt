package com.ryan.wanandroid.ui.module.wxarticle.ui

import androidx.fragment.app.viewModels
import com.ryan.droidlab.core.adapter.MultiFragmentPagerAdapter
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentWxBinding
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.oldModel.model.ChapterBean
import com.ryan.wanandroid.ui.module.wxarticle.vm.WxViewModel
import com.ryan.wanandroid.utils.MagicIndicatorUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import kotlinx.coroutines.CoroutineScope
import net.lucode.hackware.magicindicator.buildins.commonnavigator.CommonNavigator

class WxFragment : BaseMvvmFragment(), RvScrollTopUtils.ScrollTop {
    override val vb: FragmentWxBinding by viewBinding(FragmentWxBinding::inflate)
    override val vm: WxViewModel by viewModels()
    private lateinit var adapter: MultiFragmentPagerAdapter<ChapterBean, WxArticleFragment>
    private lateinit var commonNavigator: CommonNavigator
    private var lastClickTime = 0L
    private var lastClickPos = 0

    companion object {
        @JvmStatic
        fun create() = WxFragment()
    }


    override fun initViews() {
        adapter = MultiFragmentPagerAdapter(
            childFragmentManager,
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
        vb.vp.adapter = adapter
        commonNavigator =
            MagicIndicatorUtils.commonNavigator(vb.ab.getView(R.id.mi), vb.vp, adapter) {
                notifyScrollTop(it)
            }
    }

    override fun loadData() {
        vm.getWxArticleChapters()
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            ScrollTopEvent(WxArticleFragment::class.java, vb.vp.currentItem).post()
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.articleState.collectIn(scope) {
            it?.onSuccess { data ->
                getWxArticleChaptersSuccess(data)
            }?.onFailure { e ->
                getWxArticleChaptersFailed(e.message ?: "未知错误")
            }
        }
    }

    private fun getWxArticleChaptersSuccess(
        data: List<ChapterBean>
    ) {
        adapter.dataList = data
        commonNavigator.notifyDataSetChanged()
    }

    private fun getWxArticleChaptersFailed(msg: String?) {
        ToastMaker.showShort(msg)
    }

    private fun notifyScrollTop(pos: Int) {
        val currClickTime = System.currentTimeMillis()
        if (lastClickPos == pos && currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
            ScrollTopEvent(WxArticleFragment::class.java, vb.vp.currentItem).post()
        }
        lastClickPos = pos
        lastClickTime = currClickTime
    }
}