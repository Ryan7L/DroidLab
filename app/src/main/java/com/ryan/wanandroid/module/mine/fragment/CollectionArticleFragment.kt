package com.ryan.wanandroid.module.mine.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.FragmentCollectionArticleBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.mine.presenter.CollectionArticlePresenter
import com.ryan.wanandroid.module.mine.view.CollectionArticleView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.CollectView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class CollectionArticleFragment :
    BaseFragment<CollectionArticlePresenter, FragmentCollectionArticleBinding>(),
    RvScrollTopUtils.ScrollTop, CollectionArticleView {

    companion object {
        const val PAGE_START = 0

        @JvmStatic
        fun create() = CollectionArticleFragment()
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: ArticleAdapter

    private var currPage = PAGE_START

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDetached) return
        if (event.isCollect) {
            currPage = PAGE_START
            presenter.getCollectArticleList(currPage, true)
        } else {
            presenter.updateCollectArticleList(PAGE_START)
            if (event.articleId != -1 || event.collectId != -1) {
                mAdapter.forEach(object : ArticleAdapter.ArticleForEach {
                    override fun forEach(
                        dataPos: Int,
                        adapterPos: Int,
                        bean: ArticleBean
                    ): Boolean {
                        if (event.articleId != -1) {
                            if (bean.originId == event.articleId) {
                                mAdapter.remove(adapterPos)
                                return true
                            }
                        } else if (event.collectId != -1) {
                            if (bean.id == event.collectId) {
                                mAdapter.remove(adapterPos)
                                return true
                            }
                        }
                        return false
                    }
                })
            }
        }
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentCollectionArticleBinding.inflate(inflater, container, false)

    override fun initPresenter() = CollectionArticlePresenter()

    override fun initView() {
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    presenter.getCollectArticleList(currPage, true)
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                presenter.getCollectArticleList(currPage, true)
            }, binding.rv)
            setOnItemClickListener { _, _, position ->
                val item = getArticleItem(position) ?: return@setOnItemClickListener
                UrlOpenUtils.with(item).open(context)
            }
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = getArticleItem(position) ?: return
                    presenter.uncollectArticle(item, v)
                }
            })
        }

        binding.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(binding.msv)
                currPage = PAGE_START
                presenter.getCollectArticleList(currPage, true)
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        presenter.getCollectArticleListCache(currPage)
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) {
            currPage = PAGE_START
            presenter.getCollectArticleList(currPage, true)
        }
    }

    override fun getCollectArticleListSuccess(code: Int, data: ArticleListBean) {
        data.datas?.forEach { it.setCollect(true) }
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter.setArticleData(data.datas)
            mAdapter.setEnableLoadMore(true)
            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(binding.msv)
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

    override fun getCollectArticleListFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(binding.msv)
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }
}