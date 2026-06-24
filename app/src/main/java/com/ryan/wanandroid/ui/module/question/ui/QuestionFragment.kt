package com.ryan.wanandroid.ui.module.question.ui

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.databinding.FragmentQuestionBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.ui.adapter.ArticleAdapter
import com.ryan.wanandroid.ui.module.question.vm.QuestionViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * 问答页面
 */
class QuestionFragment : BaseMvvmFragment(), RvScrollTopUtils.ScrollTop {
    override val vb: FragmentQuestionBinding by viewBinding(FragmentQuestionBinding::inflate)
    override val vm: QuestionViewModel by viewModels()

    companion object {
        private const val PAGE_START = 1

        @JvmStatic
        fun create(): QuestionFragment {
            return QuestionFragment()
        }
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: ArticleAdapter

    private var currPage = PAGE_START

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) {
            return
        }
        if (event.articleId == -1) {
            return
        }
        mAdapter.notifyCollectionEvent(event)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (isDetached) {
            return
        }
        if (event.isLogin) {
            currPage = PAGE_START
            vm.getQuestionList(currPage)
        } else {
            mAdapter.notifyAllUnCollect()
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onScrollTopEvent(event: ScrollTopEvent) {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(vb.rv)
        }
    }

    override val isRegisterEventBus: Boolean
        get() = true

    override fun initViews() {
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl)
        mSmartRefreshUtils.pureScrollMode()
        mSmartRefreshUtils.setRefreshListener {
            currPage = PAGE_START
            vm.getQuestionList(currPage)
        }
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = ArticleAdapter()
        mAdapter.setEnableLoadMore(false)
        mAdapter.setOnLoadMoreListener({
            vm.getQuestionList(currPage)
        }, vb.rv)
        mAdapter.setOnItemChildViewClickListener { _, v, position ->
            mAdapter.getArticleItem(position)?.let { item ->
                if (v.isChecked) {
                    vm.collect(item, v)
                } else {
                    vm.uncollect(item, v)
                }
            }
        }
        vb.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.toLoading(vb.msv)
            vm.getQuestionList(currPage)
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
//        vm.getQuestionListCache(PAGE_START)
        currPage = PAGE_START
        vm.getQuestionList(currPage)
    }


    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(vb.rv)
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.questionState.collectIn(scope) {
            it?.onSuccess { data ->
                getQuestionListSuccess(data)
            }?.onFailure { e ->
                getQuestionListFail(e.message ?: "未知错误")
            }
        }
    }

    private fun getQuestionListSuccess(data: PageModel<ArticleModel>) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == PAGE_START) {
            MultiStateUtils.toContent(vb.msv)
            mAdapter.articleData = data.data
        } else {
            mAdapter.addData(data.data)
            mAdapter.loadMoreComplete()
        }
        if (data.over) {
            mAdapter.loadMoreEnd()
        } else {
            if (!mAdapter.isLoadMoreEnable) {
                mAdapter.setEnableLoadMore(true)
            }
        }
        mSmartRefreshUtils.success()
    }

    private fun getQuestionListFail(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
    }
}