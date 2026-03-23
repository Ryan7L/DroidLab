package com.ryan.wanandroid.module.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.kennyc.view.MultiStateView
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.ActivityMineShareBinding
import com.ryan.wanandroid.event.ArticleDeleteEvent
import com.ryan.wanandroid.event.ArticleShareEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.module.main.activity.ShareArticleActivity
import com.ryan.wanandroid.module.main.adapter.ArticleAdapter
import com.ryan.wanandroid.module.main.model.ArticleBean
import com.ryan.wanandroid.module.main.model.ArticleListBean
import com.ryan.wanandroid.module.mine.adapter.MineShareArticleAdapter
import com.ryan.wanandroid.module.mine.presenter.MineSharePresenter
import com.ryan.wanandroid.module.mine.view.MineShareView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.widget.CollectView
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import per.goweii.actionbarex.common.ActionBarCommon
import per.goweii.actionbarex.common.OnActionBarChildClickListener

class MineShareActivity : BaseActivity<MineSharePresenter, ActivityMineShareBinding>(), MineShareView {

    companion object {
        const val PAGE_START = 1
        @JvmStatic
        fun start(context: Context) {
            val intent = Intent(context, MineShareActivity::class.java)
            context.startActivity(intent)
        }
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: MineShareArticleAdapter

    private var currPage = PAGE_START
    private var lastClickTime = 0L

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onCollectionEvent(event: CollectionEvent) {
        if (isDestroyed) return
        mAdapter.notifyCollectionEvent(event)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onArticleShareEvent(event: ArticleShareEvent) {
        currPage = PAGE_START
        presenter.getMineShareArticleList(currPage, true)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onArticleDeleteEvent(event: ArticleDeleteEvent) {
        if (event.articleId <= 0) {
            currPage = PAGE_START
            presenter.getMineShareArticleList(currPage, true)
        } else {
            mAdapter.forEach(object : ArticleAdapter.ArticleForEach {
                override fun forEach(dataPos: Int, adapterPos: Int, bean: ArticleBean): Boolean {
                    if (event.articleId == bean.id) {
                        mAdapter.remove(adapterPos)
                        return true
                    }
                    return false
                }
            })
        }
    }

    override fun isRegisterEventBus() = true

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityMineShareBinding.inflate(inflater)

    override fun initPresenter() = MineSharePresenter()

    override fun initView() {
        binding.abc.setOnRightIconClickListener(OnActionBarChildClickListener {
            ShareArticleActivity.start(context)
        })
        binding.abc.titleTextView.setOnClickListener {
            val currClickTime = System.currentTimeMillis()
            if (currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                RvScrollTopUtils.smoothScrollTop(binding.rv)
            }
            lastClickTime = currClickTime
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    presenter.getMineShareArticleList(currPage, true)
                }
            })
        }

        binding.rv.layoutManager = LinearLayoutManager(context)

        mAdapter = MineShareArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                presenter.getMineShareArticleList(currPage, true)
            }, binding.rv)
            setOnCollectListener(object : ArticleAdapter.OnCollectListener {
                override fun collect(item: ArticleBean, v: CollectView) {
                    presenter.collect(item, v)
                }
                override fun uncollect(item: ArticleBean, v: CollectView) {
                    presenter.uncollect(item, v)
                }
            })
            setOnItemChildClickListener { adapter, view, position ->
                closeAll(null)
                val item = getArticleItem(position) ?: return@setOnItemChildClickListener
                when (view.id) {
                    R.id.tv_delete -> presenter.deleteMineShareArticle(item)
                }
            }
        }

        binding.rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(binding.msv)
                currPage = PAGE_START
                presenter.getMineShareArticleList(currPage, true)
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        currPage = PAGE_START
        presenter.getMineShareArticleList(currPage, false)
    }

    override fun getMineShareArticleListSuccess(code: Int, data: ArticleListBean) {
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
        if (data.isOver) {
            mAdapter.loadMoreEnd()
        }
        mSmartRefreshUtils.success()
    }

    override fun getMineShareArticleListFailed(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) {
            MultiStateUtils.toError(binding.msv)
        }
    }
}