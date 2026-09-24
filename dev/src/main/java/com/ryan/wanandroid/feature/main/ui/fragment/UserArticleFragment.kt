package com.ryan.wanandroid.feature.main.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.chad.library.adapter.base.entity.MultiItemEntity
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.ScrollTop
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.common.widget.CollectView
import com.ryan.wanandroid.R
import com.ryan.wanandroid.config.Config
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.FragmentUserArticleBinding
import com.ryan.wanandroid.event.ArticleShareEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.model.ArticleListBean
import com.ryan.wanandroid.model.NativeAdBean
import com.ryan.wanandroid.feature.main.adapter.ArticleAdapter
import com.ryan.wanandroid.feature.main.ui.activity.ShareArticleActivity
import com.ryan.wanandroid.feature.main.vm.UserArticleViewModel
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.UrlOpenUtils
import com.ryan.wanandroid.common.utils.listener.SimpleListener
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/18
 * GitHub: https://github.com/goweii
 */
class UserArticleFragment : BaseMvvmFragment(), ScrollTop {

    override val vb: FragmentUserArticleBinding by viewBinding(FragmentUserArticleBinding::inflate)
    override val vm: UserArticleViewModel by viewModels()

    companion object {
        private const val PAGE_START = 0

        @JvmStatic
        fun create() = UserArticleFragment()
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
                vb.rv.smoothScrollTop()
            }
            lastClickTime = currClickTime
        }
        vb.abc.setOnRightIconClickListener {
            ShareArticleActivity.start(requireContext())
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
            vb.rv.smoothScrollTop()
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.userArticleState.collectIn(scope) {
            it?.onSuccess { data ->
                getUserArticleListSuccess(data)
            }?.onFailure { e ->
                getUserArticleListFailed(e.message ?: getString(R.string.unknown_error))
            }
        }
    }

    private fun getUserArticleListSuccess(data: ArticleListBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            // 保留广告条目位置
            val ads = linkedMapOf<Int, NativeAdBean>()
            val oldList = mAdapter.data
            for (i in oldList.indices) {
                val item = oldList[i]
                if (item.itemType == ArticleAdapter.ITEM_TYPE_AD) {
                    ads[i] = item as NativeAdBean
                }
            }
            val newList = ArrayList<MultiItemEntity>(data.datas)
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

    private fun getUserArticleListFailed(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(vb.msv)
    }
}