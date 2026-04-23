package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter.base.BaseQuickAdapter
import com.kennyc.view.MultiStateView
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.utils.LogUtils
import com.ryan.wanandroid.databinding.ActivityCoinRankBinding
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.model.CoinInfoModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.ui.adapter.CoinRankAdapter
import com.ryan.wanandroid.ui.module.home.ui.activity.ProfileActivity
import com.ryan.wanandroid.ui.module.mine.vm.CoinRankViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.widget.BravhLoadMoreView
import kotlinx.coroutines.CoroutineScope
import per.goweii.actionbarex.common.ActionBarCommon

/**
 * 积分排行榜页面
 *
 */
class CoinRankActivity : BaseMvvmActivity() {
    override val vb: ActivityCoinRankBinding by viewBinding(ActivityCoinRankBinding::inflate)

    override val vm: CoinRankViewModel by viewModels()

    companion object {
        private const val PAGE_START = 1

        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, CoinRankActivity::class.java))
        }
    }

    private lateinit var abc: ActionBarCommon
    private lateinit var msv: MultiStateView
    private lateinit var rv: RecyclerView

    private var currPage = PAGE_START
    private var mAdapter: CoinRankAdapter? = null


    override fun initViews() {
        abc = vb.abc
        msv = vb.msv
        rv = vb.rv

        abc.setOnRightIconClickListener { }

        rv.layoutManager = LinearLayoutManager(this)
        mAdapter = CoinRankAdapter().also { adapter ->
            adapter.setLoadMoreView(BravhLoadMoreView())
            adapter.setEnableLoadMore(false)
            adapter.setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                vm.getCoinRankList(currPage)
            }, rv)
            adapter.setOnItemClickListener { _, _, position ->
                val item: CoinInfoModel? = adapter.getItem(position)
                if (item != null) {
                    ProfileActivity.Companion.start(this, item.userId)
                }
            }
        }
        rv.adapter = mAdapter

        MultiStateUtils.Companion.setEmptyAndErrorClick(msv) {
            MultiStateUtils.Companion.toLoading(msv)
            currPage = PAGE_START
            vm.getCoinRankList(currPage)
        }
    }

    override fun loadData() {
        MultiStateUtils.Companion.toLoading(msv)
        currPage = PAGE_START
        vm.getCoinRankList(currPage)
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.coinRankState.collectIn(scope) {
            it?.onSuccess { data ->
                getCoinRankListSuccess(data)
            }?.onFailure {
                getCoinRankListFail()
            }
        }
    }

    private fun getCoinRankListSuccess(data: PageModel<CoinInfoModel>) {
        LogUtils.i(this::class.java.name, "getCoinRankListSuccess")
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter?.setNewData(data.data)
            mAdapter?.setEnableLoadMore(true)
            if (data.data.isNullOrEmpty()) {
                MultiStateUtils.Companion.toEmpty(msv)
            } else {
                MultiStateUtils.Companion.toContent(msv)
            }
        } else {
            mAdapter?.addData(data.data)
            mAdapter?.loadMoreComplete()
        }
        if (data.over) {
            mAdapter?.loadMoreEnd()
        }
    }

    private fun getCoinRankListFail() {
        LogUtils.i(this::class.java.name, "getCoinRankListFail")
        mAdapter?.loadMoreFail()
        if (currPage == PAGE_START) {
            MultiStateUtils.Companion.toError(msv)
        }
    }
}