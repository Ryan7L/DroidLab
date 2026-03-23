package com.ryan.wanandroid.module.main.fragment

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.chad.library.adapter.base.entity.MultiItemEntity
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentUserArticleBinding
import com.ryan.wanandroid.event.ArticleShareEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.event.LoginEvent
import com.ryan.wanandroid.module.main.activity.ShareArticleActivity
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.main.model.NativeAdBean
import com.ryan.wanandroid.module.main.presenter.UserArticlePresenter
import com.ryan.wanandroid.module.main.view.UserArticleView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.widget.CollectView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2019/5/18
 * GitHub: https://github.com/goweii
 */
class UserArticleFragment : BaseFragment<UserArticlePresenter, FragmentUserArticleBinding>(),
    UserArticleView, RvScrollTopUtils.ScrollTop {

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

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentUserArticleBinding.inflate(inflater, container, false)

    override fun initPresenter() = UserArticlePresenter()

    override fun initView() {
        binding.abc.titleTextView.setOnClickListener {
            val currClickTime = System.currentTimeMillis()
            if (currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                RvScrollTopUtils.smoothScrollTop(binding.rv)
            }
            lastClickTime = currClickTime
        }
        binding.abc.setOnRightIconClickListener {
            ShareArticleActivity.start(requireContext())
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    getProjectArticleList(true)
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = ArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                getProjectArticleList(true)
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
                MultiStateUtils.toLoading(binding.msv)
                currPage = PAGE_START
                getProjectArticleList(true)
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        currPage = PAGE_START
        presenter.getUserArticleListCache(currPage)

//        if (!CDKeyUtils.getInstance().isActive()) {
//            NativeAdProvider(requireActivity(), viewLifecycleOwner, GoogleAdUnitIds.ARTICLE_LIST_NATIVE_AD).load(object : SimpleCallback<NativeAd> {
//                override fun onResult(data: NativeAd) {
//                    val layoutManager = binding.rv.layoutManager as? LinearLayoutManager
//                    layoutManager?.let {
//                        val lastVisibleItemPosition = it.findLastVisibleItemPosition()
//                        mAdapter.addData(lastVisibleItemPosition + 1, NativeAdBean(data))
//                    }
//                }
//            })
//        }
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) {
            currPage = PAGE_START
            getProjectArticleList(false)
        }
    }

    fun getProjectArticleList(refresh: Boolean) {
        presenter.getUserArticleList(currPage, refresh)
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun getUserArticleListSuccess(code: Int, data: ArticleListBean) {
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

    override fun getUserArticleListFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) MultiStateUtils.toError(binding.msv)
    }
}