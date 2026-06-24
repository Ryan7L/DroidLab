package com.ryan.wanandroid.ui.module.main.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.chad.library.adapter.base.entity.MultiItemEntity
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentUserArticleBinding
import com.ryan.wanandroid.event.ArticleShareEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.model.model.NativeAdModel
import com.ryan.wanandroid.ui.adapter.ArticleAdapter
import com.ryan.wanandroid.ui.module.main.ui.activity.ExternalArticleShareActivity
import com.ryan.wanandroid.ui.module.main.vm.UserArticleViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.utils.listener.SimpleListener
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * 广场页面
 */
class SquareFragment : BaseMvvmFragment(), RvScrollTopUtils.ScrollTop {

    override val vb: FragmentUserArticleBinding by viewBinding(FragmentUserArticleBinding::inflate)
    override val vm: UserArticleViewModel by viewModels()

    companion object {
        private const val PAGE_START = 0

        @JvmStatic
        fun create() = SquareFragment()
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: ArticleAdapter

    private var currPage = PAGE_START
    private var lastClickTime = 0L

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (event.articleId == -1) return
        mAdapter.notifyCollectionEvent(event)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onLoginEvent(event: LoginEvent) {
        if (event.isLogin) {
            currPage = PAGE_START
            getProjectArticleList(true)
        } else {
            mAdapter.notifyAllUnCollect()
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onArticleShareEvent(event: ArticleShareEvent) {
        currPage = PAGE_START
        getProjectArticleList(true)
    }

    override val isRegisterEventBus: Boolean
        get() = true

    override fun initViews() {
        vb.abc.titleTextView.setOnClickListener {
            val currClickTime = System.currentTimeMillis()
            if (currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                RvScrollTopUtils.smoothScrollTop(vb.rv)
            }
            lastClickTime = currClickTime
        }
        vb.abc.setOnRightIconClickListener {
            ExternalArticleShareActivity.start(requireContext())
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    getProjectArticleList(true)
                }
            })
        }

        vb.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                getProjectArticleList(true)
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
                getProjectArticleList(true)
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
        currPage = PAGE_START
//        vm.getUserArticleListCache(currPage)

        currPage = PAGE_START
        getProjectArticleList(false)
//        if (!CDKeyUtils.getInstance().isActive()) {
//            NativeAdProvider(requireActivity(), viewLifecycleOwner, GoogleAdUnitIds.ARTICLE_LIST_NATIVE_AD).load(object : SimpleCallback<NativeAd> {
//                override fun onResult(data: NativeAd) {
//                    val layoutManager = vb.rv.layoutManager as? LinearLayoutManager
//                    layoutManager?.let {
//                        val lastVisibleItemPosition = it.findLastVisibleItemPosition()
//                        mAdapter.addData(lastVisibleItemPosition + 1, NativeAdBean(data))
//                    }
//                }
//            })
//        }
    }


    fun getProjectArticleList(refresh: Boolean) {
        vm.getUserArticleList(currPage, refresh)
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(vb.rv)
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.userArticleState.collectIn(scope) {
            it?.onSuccess { data ->
                getUserArticleListSuccess(data)
            }?.onFailure { e ->
                getUserArticleListFailed(e.message ?: " 未知错误")
            }
        }
    }

    private fun getUserArticleListSuccess(data: PageModel<ArticleModel>) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            // 保留广告条目位置
            val ads = linkedMapOf<Int, NativeAdModel>()
            val oldList = mAdapter.data
            for (i in oldList.indices) {
                val item = oldList[i]
                if (item.itemType == ArticleAdapter.ITEM_TYPE_AD) {
                    ads[i] = item as NativeAdModel
                }
            }
            val newList = ArrayList<MultiItemEntity>(data.data)
            if (ads.isNotEmpty()) {
                for ((i, adBean) in ads) {
                    if (i > 0 && i < newList.size) {
                        newList.add(i, adBean)
                    } else {
                        newList.add(adBean)
                    }
                }
            }
            mAdapter.setNewData(newList)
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

    private fun getUserArticleListFailed(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(vb.msv)
    }
}