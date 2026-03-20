package com.ryan.wanandroid.module.question.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.FragmentQuestionBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.event.ScrollTopEvent
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.question.presenter.QuestionPresenter
import com.ryan.wanandroid.module.question.view.QuestionView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.setEmptyAndErrorClick
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils.ScrollTop
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2020/3/25
 */
class QuestionFragment : BaseFragment<QuestionPresenter, FragmentQuestionBinding>(), QuestionView, ScrollTop {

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
            presenter.getQuestionList(currPage)
        } else {
            mAdapter.notifyAllUnCollect()
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onScrollTopEvent(event: ScrollTopEvent) {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentQuestionBinding {
        return FragmentQuestionBinding.inflate(inflater, container, false)
    }

    override fun initPresenter(): QuestionPresenter = QuestionPresenter()

    override fun initView() {
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl)
        mSmartRefreshUtils.pureScrollMode()
        mSmartRefreshUtils.setRefreshListener {
            currPage = PAGE_START
            presenter.getQuestionList(currPage)
        }
        binding.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = ArticleAdapter()
        mAdapter.setEnableLoadMore(false)
        mAdapter.setOnLoadMoreListener({
            presenter.getQuestionList(currPage)
        }, binding.rv)
        mAdapter.setOnItemChildViewClickListener { _, v, position ->
            mAdapter.getArticleItem(position)?.let { item ->
                if (v.isChecked) {
                    presenter.collect(item, v)
                } else {
                    presenter.uncollect(item, v)
                }
            }
        }
        binding.rv.adapter = mAdapter
        setEmptyAndErrorClick(binding.msv, SimpleListener {
            MultiStateUtils.toLoading(binding.msv)
            presenter.getQuestionList(currPage)
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        presenter.getQuestionListCache(PAGE_START)
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) {
            currPage = PAGE_START
            presenter.getQuestionList(currPage)
        }
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun getQuestionListSuccess(code: Int, data: ArticleListBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == PAGE_START) {
            MultiStateUtils.toContent(binding.msv)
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

    override fun getQuestionListFail(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
    }
}