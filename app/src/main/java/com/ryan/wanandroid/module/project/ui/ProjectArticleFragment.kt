package com.ryan.wanandroid.module.project.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewbinding.ViewBinding
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.droidlab.core.base.mvvm.vm.BaseViewModel
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.wanandroid.databinding.FragmentProjectArticleBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.ChapterBean

import com.ryan.wanandroid.module.project.vm.ProjectArticleViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class ProjectArticleFragment : BaseMvvmFragment() {
    override val vb: FragmentProjectArticleBinding by viewBinding(FragmentProjectArticleBinding::inflate)
    override val vm: ProjectArticleViewModel by viewModels()
    companion object {
        private const val PAGE_START = 1

        fun create(chapterBean: ChapterBean?, position: Int) =
            ProjectArticleFragment().apply {
                arguments = Bundle(2).apply {
                    putSerializable("chapterBean", chapterBean)
                    putInt("position", position)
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
                getProjectArticleList(true)
            }
        }

        vb.rv.layoutManager = LinearLayoutManager(context)

        adapter = ArticleAdapter().apply {
            setEnableLoadMore(false)

            setOnLoadMoreListener({
                currPage++
                getProjectArticleList(false)
            }, vb.rv)

            setOnItemClickListener { _, _, pos ->
                getArticleItem(pos)?.let {
                    UrlOpenUtils.with(it).open(context)
                }
            }

            setOnItemChildViewClickListener { _, view, pos ->
                if (view is CollectView) {
                    getArticleItem(pos)?.let {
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
            getProjectArticleList(false)
        }
    }

    override fun loadData() {
        chapterBean?.let {
            MultiStateUtils.toLoading(vb.msv)
            currPage = PAGE_START
            getProjectArticleList(false)
        } ?: MultiStateUtils.toError(vb.msv)

    }



    private fun getProjectArticleList(refresh: Boolean) {
        chapterBean?.let {
            vm.getProjectArticleList(it.id, currPage, refresh)
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.articleState.collectIn(scope){
            it?.onSuccess { data->
                getProjectArticleListSuccess(data)
            }?.onFailure { e->
                getProjectArticleListFailed(e.message?:"未知错误")
            }
        }
    }

    private fun getProjectArticleListSuccess( data: ArticleListBean) {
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

    private fun getProjectArticleListFailed(msg: String?) {
        ToastMaker.showShort(msg)
        smartRefreshUtils.fail()
        adapter.loadMoreFail()

        if (currPage == PAGE_START) {
            MultiStateUtils.toError(vb.msv)
        }
    }

    // ===== EventBus =====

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
            getProjectArticleList(true)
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