package com.ryan.wanandroid.module.home.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.FragmentSearchResultBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.module.home.presenter.SearchResultPresenter
import com.ryan.wanandroid.module.home.view.SearchResultView
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.CollectView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/11
 * GitHub: https://github.com/goweii
 */
class SearchResultFragment : BaseFragment<SearchResultPresenter, FragmentSearchResultBinding>(), SearchResultView {

    companion object {
        private const val PAGE_START = 0

        fun create() = SearchResultFragment()
    }

    private var currPage = PAGE_START
    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: ArticleAdapter
    private var mKey: String? = null

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) return
        if (event.articleId == -1) return
        mAdapter.notifyCollectionEvent(event)
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentSearchResultBinding.inflate(inflater, container, false)

    override fun initPresenter() = SearchResultPresenter()

    override fun initView() {
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    presenter.search(currPage, mKey ?: return)
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                presenter.search(currPage, mKey ?: return@RequestLoadMoreListener)
            }, binding.rv)
            setOnItemClickListener { _, _, position ->
                val item = getArticleItem(position) ?: return@setOnItemClickListener
                UrlOpenUtils.with(item).open(context)
            }
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = getArticleItem(position) ?: return
                    if (v.isChecked) {
                        presenter.collect(item, v)
                    } else {
                        presenter.uncollect(item, v)
                    }
                }
            })
        }

        binding.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv, object : SimpleListener {
            override fun onResult() {
                search(mKey ?: return)
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
    }

    fun clear() {
        if (!isAdded) return
        mKey = null
        currPage = PAGE_START
        MultiStateUtils.toLoading(binding.msv)
        mAdapter.setNewData(null as? MutableList<ArticleBean>, false)
    }

    fun search(key: String) {
        if (!isAdded) return
        mKey = key
        currPage = PAGE_START
        if (!MultiStateUtils.isContent(binding.msv)) {
            MultiStateUtils.toLoading(binding.msv)
        }
        presenter.search(currPage, key)
    }

    override fun searchSuccess(code: Int, data: ArticleListBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter.setArticleData(data.datas)
            mAdapter.setEnableLoadMore(true)
            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(binding.msv, true)
            } else {
                MultiStateUtils.toContent(binding.msv)
            }
        } else {
            mAdapter.addData(data.datas)
            mAdapter.loadMoreComplete()
        }
        if (data.isOver) mAdapter.loadMoreEnd()
        mSmartRefreshUtils.success()
    }

    override fun searchFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(binding.msv)
    }
}