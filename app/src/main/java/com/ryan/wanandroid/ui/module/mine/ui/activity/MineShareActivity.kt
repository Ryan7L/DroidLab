package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.ActivityMineShareBinding
import com.ryan.wanandroid.event.ArticleDeleteEvent
import com.ryan.wanandroid.event.ArticleShareEvent
import com.ryan.wanandroid.event.CollectionEvent
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.model.ArticleModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.ui.adapter.ArticleAdapter
import com.ryan.wanandroid.ui.adapter.MineShareArticleAdapter
import com.ryan.wanandroid.ui.module.main.ui.activity.ExternalArticleShareActivity
import com.ryan.wanandroid.ui.module.mine.vm.MineShareViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.widget.CollectView
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode
import per.goweii.actionbarex.common.OnActionBarChildClickListener

/**
 * 我的分享页面
 *
 */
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
                override fun forEach(dataPos: Int, adapterPos: Int, bean: ArticleModel): Boolean {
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
            ExternalArticleShareActivity.Companion.start(this)
        })
        vb.abc.titleTextView.setOnClickListener {
            val currClickTime = System.currentTimeMillis()
            if (currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                RvScrollTopUtils.smoothScrollTop(vb.rv)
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
                override fun collect(item: ArticleModel, v: CollectView) {
                    vm.collect(item, v)
                }

                override fun uncollect(item: ArticleModel, v: CollectView) {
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
                getMineShareArticleListFailed(e.message ?: "未知错误")
            }
        }
    }

    private fun getMineShareArticleListSuccess(data: PageModel<ArticleModel>) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter.setArticleData(data.data)
            mAdapter.setEnableLoadMore(true)
            if (data.data.isNullOrEmpty()) {
                MultiStateUtils.Companion.toEmpty(vb.msv)
            } else {
                MultiStateUtils.Companion.toContent(vb.msv)
            }
        } else {
            mAdapter.addData(data.data)
            mAdapter.loadMoreComplete()
        }
        if (data.over) {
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