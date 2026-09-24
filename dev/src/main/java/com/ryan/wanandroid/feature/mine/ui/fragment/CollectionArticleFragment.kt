package com.ryan.wanandroid.feature.mine.ui.fragment

import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.ScrollTop
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.common.widget.CollectView
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.FragmentCollectionArticleBinding
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.model.ArticleBean
import com.ryan.wanandroid.model.ArticleListBean
import com.ryan.wanandroid.feature.main.adapter.ArticleAdapter
import com.ryan.wanandroid.feature.mine.vm.CollectionViewModel
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.UrlOpenUtils
import com.ryan.wanandroid.common.utils.listener.SimpleListener
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/17
 * GitHub: https://github.com/goweii
 */
class CollectionArticleFragment : BaseMvvmFragment(), ScrollTop {
    override val vb: FragmentCollectionArticleBinding by viewBinding(
        FragmentCollectionArticleBinding::inflate
    )
    override val vm: CollectionViewModel by activityViewModels()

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
            vm.getCollectArticleList(currPage, true)
        } else {
            vm.updateCollectArticleList(PAGE_START)
            if (event.articleId != -1 || event.collectId != -1) {
                mAdapter.forEach(object : ArticleAdapter.ArticleForEach {
                    override fun forEach(
                        dataPos: Int, adapterPos: Int, bean: ArticleBean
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

    override val isRegisterEventBus: Boolean
        get() = true

    override fun initViews() {
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    vm.getCollectArticleList(currPage, true)
                }
            })
        }

        vb.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                vm.getCollectArticleList(currPage, true)
            }, vb.rv)
            setOnItemClickListener { _, _, position ->
                val item = getArticleItem(position) ?: return@setOnItemClickListener
                UrlOpenUtils.with(item).open(context)
            }
            setOnItemChildViewClickListener(object : ArticleAdapter.OnItemChildViewClickListener {
                override fun onCollectClick(helper: BaseViewHolder, v: CollectView, position: Int) {
                    val item = getArticleItem(position) ?: return
                    vm.uncollectArticle(item, v)
                }
            })
        }

        vb.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(vb.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(vb.msv)
                currPage = PAGE_START
                vm.getCollectArticleList(currPage, true)
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
//        vm.getCollectArticleListCache(currPage)
        currPage = PAGE_START
        vm.getCollectArticleList(currPage, true)
    }



    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.articleState.collectIn(scope) {
            it?.onSuccess { data ->
                getCollectArticleListSuccess(data)
            }?.onFailure { e ->
                getCollectArticleListFailed(e.message ?: getString(R.string.unknown_error))
            }
        }
    }

    private fun getCollectArticleListSuccess(data: ArticleListBean) {
        data.datas?.forEach { it.setCollect(true) }
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter.setArticleData(data.datas)
            mAdapter.setEnableLoadMore(true)
            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(vb.msv)
            } else {
                MultiStateUtils.toContent(vb.msv)
            }
        } else {
            mAdapter.addData(data.datas)
            mAdapter.loadMoreComplete()
        }
        if (data.isOver) mAdapter.loadMoreEnd()
        mSmartRefreshUtils.success()
    }

    private fun getCollectArticleListFailed(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(vb.msv)
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            vb.rv.smoothScrollTop()
        }
    }
}