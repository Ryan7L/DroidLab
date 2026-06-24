package com.ryan.wanandroid.ui.module.knowledge.ui.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentKnowledgeArticleBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.ChapterModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.ui.adapter.ArticleAdapter
import com.ryan.wanandroid.ui.module.knowledge.vm.KnowledgeTopicViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.utils.listener.SimpleListener
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 *  某个知识体系模块下的一个具体知识点页面
 */
class KnowledgeTopicFragment : BaseMvvmFragment() {
    override val vb: FragmentKnowledgeArticleBinding by viewBinding(FragmentKnowledgeArticleBinding::inflate)
    override val vm: KnowledgeTopicViewModel by viewModels()

    companion object {
        private const val PAGE_START = 0

        fun create(chapterBean: ChapterModel, position: Int): KnowledgeTopicFragment {
            return KnowledgeTopicFragment().apply {
                arguments = Bundle(2).apply {
                    putSerializable("chapterBean", chapterBean)
                    putInt("position", position)
                }
            }
        }
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: ArticleAdapter

    private var mChapterBean: ChapterModel? = null
    private var mPosition = -1
    private var currPage = PAGE_START

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) return
        if (event.articleId == -1) return
        mAdapter.notifyCollectionEvent(event)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (isDetached) return
        if (event.isLogin) {
            currPage = PAGE_START
            getKnowledgeArticleList(true)
        } else {
            mAdapter.notifyAllUnCollect()
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onScrollTopEvent(event: ScrollTopEvent) {
        if (javaClass != event.clazz) return
        if (mPosition != event.position) return
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(vb.rv)
        }
    }

    override val isRegisterEventBus: Boolean
        get() = true

    override fun initViews() {
        arguments?.let { args ->
            mChapterBean = args.getSerializable("chapterBean") as? ChapterModel
            mPosition = args.getInt("position", -1)
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    getKnowledgeArticleList(true)
                }
            })
        }

        vb.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                getKnowledgeArticleList(false)
            }, vb.rv)
            setOnItemClickListener { _, _, position ->
                val item = getArticleItem(position) ?: return@setOnItemClickListener
                UrlOpenUtils.with(item).open(context)
            }
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = getArticleItem(position) ?: return
                    if (v.isChecked) {
                        vm.collect(item, v)
                    } else {
                        vm.uncollect(item, v)
                    }
                }
            })
        }

        vb.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(vb.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(vb.msv)
                currPage = PAGE_START
                getKnowledgeArticleList(false)
            }
        })
    }

    override fun loadData() {
        if (mChapterBean != null) {
            MultiStateUtils.toLoading(vb.msv)
//            vm.getKnowledgeArticleListCache(mChapterBean!!.id, currPage)
            currPage = PAGE_START
            getKnowledgeArticleList(false)
        } else {
            MultiStateUtils.toError(vb.msv)
        }
    }


    fun getKnowledgeArticleList(refresh: Boolean) {
        mChapterBean?.let {
            vm.getKnowledgeArticleList(it.id, currPage, true)
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.knowledgeArticleState.collectIn(scope) {
            it?.onSuccess { data ->
                getKnowledgeArticleListSuccess(data)
            }?.onFailure { e ->
                getKnowledgeArticleListFail(e.message ?: "未知错误")
            }
        }
    }

    private fun getKnowledgeArticleListSuccess(data: PageModel<ArticleModel>) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter.setArticleData(data.data)
            mAdapter.setEnableLoadMore(true)
            if (data.data.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(vb.msv)
            } else {
                MultiStateUtils.toContent(vb.msv)
            }
        } else {
            mAdapter.addData(data.data)
            mAdapter.loadMoreComplete()
        }
        if (data.over) mAdapter.loadMoreEnd()
        mSmartRefreshUtils.success()
    }

    private fun getKnowledgeArticleListFail(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(vb.msv)
    }
}