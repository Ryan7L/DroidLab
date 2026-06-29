package com.ryan.wanandroid.module.wxarticle.ui

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.devdroid.common.widget.CollectView
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentWxArticleBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.module.wxarticle.vm.WxArticleViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class WxArticleFragment : BaseMvvmFragment() {

    override val vb: FragmentWxArticleBinding by viewBinding(FragmentWxArticleBinding::inflate)
    override val vm: WxArticleViewModel by viewModels()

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

    override val isRegisterEventBus: Boolean
        get() = true

    override fun initViews() {
        arguments?.let {
            chapterBean = it.getSerializable("chapterBean") as? ChapterBean
            position = it.getInt("position", -1)
        }

        smartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener {
                currPage = PAGE_START
                getWxArticleList(true)
            }
        }

        vb.rv.layoutManager = LinearLayoutManager(context)

        adapter = ArticleAdapter().apply {
            setEnableLoadMore(false)

            setOnLoadMoreListener({
                getWxArticleList(false)
            }, vb.rv)

            setOnItemChildViewClickListener { helper, view, pos ->
                if (view is CollectView) {
                    val item = getArticleItem(pos)
                    item?.let {
                        if (view.isChecked) {
                            vm.collect(it, view)
                        } else {
                            vm.uncollect(it, view)
                        }
                    }
                }
            }
        }

        vb.rv.adapter = adapter

        MultiStateUtils.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.toLoading(vb.msv)
            currPage = PAGE_START
            getWxArticleList(false)
        }
    }

    override fun loadData() {
        chapterBean?.let {
            MultiStateUtils.toLoading(vb.msv)
            currPage = PAGE_START
            getWxArticleList(false)
        } ?: run {
            MultiStateUtils.toError(vb.msv)
        }
    }


    private fun getWxArticleList(refresh: Boolean) {
        chapterBean?.let {
            vm.getWxArticleList(it.id, currPage, refresh)
        }
    }

    private fun getWxArticleListSuccess(data: ArticleListBean) {
        currPage = data.curPage + PAGE_START

        if (data.curPage == 1) {
            adapter.setArticleData(data.datas)
            adapter.setEnableLoadMore(true)

            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(vb.msv)
            } else {
                MultiStateUtils.toContent(vb.msv)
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

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.articleState.collectIn(scope) {
            it?.onSuccess { data ->
                getWxArticleListSuccess(data)
            }?.onFailure { e ->
                getWxArticleListFailed(e.message ?: "未知错误")
            }
        }
    }

    private fun getWxArticleListFailed(msg: String?) {
        ToastMaker.showShort(msg)
        smartRefreshUtils.fail()
        adapter.loadMoreFail()

        if (currPage == PAGE_START) {
            MultiStateUtils.toError(vb.msv)
        }
    }

    private fun getWxArticleListSearchSuccess(code: Int, data: ArticleListBean) {}

    private fun getWxArticleListSearchFailed(code: Int, msg: String?) {}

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
            RvScrollTopUtils.smoothScrollTop(vb.rv)
        }
    }
}