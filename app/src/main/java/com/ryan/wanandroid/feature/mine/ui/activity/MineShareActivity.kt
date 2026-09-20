package com.ryan.wanandroid.feature.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.common.widget.CollectView
import com.ryan.wanandroid.R
import com.ryan.wanandroid.config.Config
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.ActivityMineShareBinding
import com.ryan.wanandroid.event.ArticleDeleteEvent
import com.ryan.wanandroid.event.ArticleShareEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.model.ArticleBean
import com.ryan.wanandroid.model.ArticleListBean
import com.ryan.wanandroid.feature.main.adapter.ArticleAdapter
import com.ryan.wanandroid.feature.main.ui.activity.ShareArticleActivity
import com.ryan.wanandroid.feature.mine.adapter.MineShareArticleAdapter
import com.ryan.wanandroid.feature.mine.vm.MineShareViewModel
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.listener.SimpleListener
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import per.goweii.actionbarex.common.OnActionBarChildClickListener

class MineShareActivity : BaseMvvmActivity() {

    override val vb: ActivityMineShareBinding by viewBinding(ActivityMineShareBinding::inflate)
    override val vm: MineShareViewModel by viewModels()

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
        vm.getMineShareArticleList(currPage, true)
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onArticleDeleteEvent(event: ArticleDeleteEvent) {
        if (event.articleId <= 0) {
            currPage = PAGE_START
            vm.getMineShareArticleList(currPage, true)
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

    override val isRegisterEventBus: Boolean
        get() = true


    override fun initViews() {
        vb.abc.setOnRightIconClickListener(OnActionBarChildClickListener {
            ShareArticleActivity.Companion.start(this)
        })
        vb.abc.titleTextView.setOnClickListener {
            val currClickTime = System.currentTimeMillis()
            if (currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                vb.rv.smoothScrollTop()
            }
            lastClickTime = currClickTime
        }

        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).apply {
            pureScrollMode()
            setRefreshListener(object : SmartRefreshUtils.RefreshListener {
                override fun onRefresh() {
                    currPage = PAGE_START
                    vm.getMineShareArticleList(currPage, true)
                }
            })
        }

        vb.rv.layoutManager = LinearLayoutManager(this)

        mAdapter = MineShareArticleAdapter().apply {
            setEnableLoadMore(false)
            setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                vm.getMineShareArticleList(currPage, true)
            }, vb.rv)
            setOnCollectListener(object : ArticleAdapter.OnCollectListener {
                override fun collect(item: ArticleBean, v: CollectView) {
                    vm.collect(item, v)
                }

                override fun uncollect(item: ArticleBean, v: CollectView) {
                    vm.uncollect(item, v)
                }
            })
            setOnItemChildClickListener { adapter, view, position ->
                closeAll(null)
                val item = getArticleItem(position) ?: return@setOnItemChildClickListener
                when (view.id) {
                    R.id.tv_delete -> vm.deleteMineShareArticle(item)
                }
            }
        }

        vb.rv.adapter = mAdapter

        MultiStateUtils.Companion.setEmptyAndErrorClick(vb.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.Companion.toLoading(vb.msv)
                currPage = PAGE_START
                vm.getMineShareArticleList(currPage, true)
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.Companion.toLoading(vb.msv)
        currPage = PAGE_START
        vm.getMineShareArticleList(currPage, false)
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.shareArticleState.collectIn(scope) {
            it?.onSuccess { data ->
                getMineShareArticleListSuccess(data)
            }?.onFailure { e ->
                getMineShareArticleListFailed(e.message ?: getString(R.string.unknown_error))
            }
        }
    }

    private fun getMineShareArticleListSuccess(data: ArticleListBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter.setArticleData(data.datas)
            mAdapter.setEnableLoadMore(true)
            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.Companion.toEmpty(vb.msv)
            } else {
                MultiStateUtils.Companion.toContent(vb.msv)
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

    private fun getMineShareArticleListFailed(msg: String) {
        ToastMaker.showShort(msg)
        mSmartRefreshUtils.fail()
        mAdapter.loadMoreFail()
        if (currPage == PAGE_START) {
            MultiStateUtils.Companion.toError(vb.msv)
        }
    }
}