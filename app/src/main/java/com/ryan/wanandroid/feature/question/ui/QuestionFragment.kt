package com.ryan.wanandroid.feature.question.ui

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.ScrollTop
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.FragmentQuestionBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.model.ArticleListBean
import com.ryan.wanandroid.feature.main.adapter.ArticleAdapter
import com.ryan.wanandroid.feature.question.vm.QuestionViewModel
import com.ryan.wanandroid.common.utils.MultiStateUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2020/3/25
 */
class QuestionFragment : BaseMvvmFragment(), ScrollTop {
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
            vb.rv.smoothScrollTop()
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
            vb.rv.smoothScrollTop()
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.questionState.collectIn(scope) {
            it?.onSuccess { data ->
                getQuestionListSuccess(data)
            }?.onFailure { e ->
                getQuestionListFail(e.message ?: getString(R.string.unknown_error))
            }
        }
    }

    private fun getQuestionListSuccess(data: ArticleListBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == PAGE_START) {
            MultiStateUtils.toContent(vb.msv)
            mAdapter.articleData = data.datas
        } else {
            mAdapter.addData(data.datas)
            mAdapter.loadMoreComplete()
        }
        if (data.isOver) {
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