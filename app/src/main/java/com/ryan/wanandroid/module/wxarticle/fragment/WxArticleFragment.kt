package com.ryan.wanandroid.module.wxarticle.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.FragmentWxArticleBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.wxarticle.presenter.WxArticlePresenter
import com.ryan.wanandroid.module.wxarticle.view.WxArticleView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.widget.CollectView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class WxArticleFragment :
    BaseFragment<WxArticlePresenter, FragmentWxArticleBinding>(),
    WxArticleView {

    companion object {
        private const val PAGE_START = 1

        fun create(chapterBean: ChapterBean?, position: Int): WxArticleFragment {
            return WxArticleFragment().apply {
                arguments = Bundle(2).apply {
                    putSerializable("chapterBean", chapterBean)
                    putInt("position", position)
                }
            }
        }
    }

    private lateinit var smartRefreshUtils: SmartRefreshUtils
    private lateinit var adapter: ArticleAdapter

    private var chapterBean: ChapterBean? = null
    private var position: Int = -1

    private var currPage = PAGE_START

    override fun isRegisterEventBus(): Boolean = true

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentWxArticleBinding {
        return FragmentWxArticleBinding.inflate(inflater, container, false)
    }

    override fun initPresenter(): WxArticlePresenter {
        return WxArticlePresenter()
    }

    override fun initView() {
        arguments?.let {
            chapterBean = it.getSerializable("chapterBean") as? ChapterBean
            position = it.getInt("position", -1)
        }

        smartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener {
                currPage = PAGE_START
                getWxArticleList(true)
            }
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        adapter = ArticleAdapter().apply {
            setEnableLoadMore(false)

            setOnLoadMoreListener({
                getWxArticleList(false)
            }, binding.rv)

            setOnItemChildViewClickListener { helper, view, pos ->
                if (view is CollectView) {
                    val item = getArticleItem(pos)
                    item?.let {
                        if (view.isChecked) {
                            presenter.collect(it, view)
                        } else {
                            presenter.uncollect(it, view)
                        }
                    }
                }
            }
        }

        binding.rv.adapter = adapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            MultiStateUtils.toLoading(binding.msv)
            currPage = PAGE_START
            getWxArticleList(false)
        }
    }

    override fun loadData() {
        chapterBean?.let {
            MultiStateUtils.toLoading(binding.msv)
            presenter.getWxArticleListCache(it.id, currPage)
        } ?: run {
            MultiStateUtils.toError(binding.msv)
        }
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) {
            currPage = PAGE_START
            getWxArticleList(false)
        }
    }

    private fun getWxArticleList(refresh: Boolean) {
        chapterBean?.let {
            presenter.getWxArticleList(it.id, currPage, refresh)
        }
    }

    override fun getWxArticleListSuccess(code: Int, data: ArticleListBean) {
        currPage = data.curPage + PAGE_START

        if (data.curPage == 1) {
            adapter.setArticleData(data.datas)
            adapter.setEnableLoadMore(true)

            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(binding.msv)
            } else {
                MultiStateUtils.toContent(binding.msv)
            }
        } else {
            adapter.addData(data.datas)
            adapter.loadMoreComplete()
        }

        if (data.isOver) {
            adapter.loadMoreEnd()
        }

        smartRefreshUtils.success()
    }

    override fun getWxArticleListFailed(code: Int, msg: String?) {
        ToastMaker.showShort(msg)
        smartRefreshUtils.fail()
        adapter.loadMoreFail()

        if (currPage == PAGE_START) {
            MultiStateUtils.toError(binding.msv)
        }
    }

    override fun getWxArticleListSearchSuccess(code: Int, data: ArticleListBean) {}

    override fun getWxArticleListSearchFailed(code: Int, msg: String?) {}

    // ================= EventBus =================

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) return
        if (event.articleId == -1) return
        adapter.notifyCollectionEvent(event)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (isDetached) return

        if (event.isLogin) {
            currPage = PAGE_START
            getWxArticleList(true)
        } else {
            adapter.notifyAllUnCollect()
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onScrollTopEvent(event: ScrollTopEvent) {
        if (this::class.java != event.clazz) return
        if (position != event.position) return

        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }
}