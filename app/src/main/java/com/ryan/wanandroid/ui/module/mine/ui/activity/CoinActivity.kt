package com.ryan.wanandroid.ui.module.mine.ui.activity

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.TextView
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter.base.BaseQuickAdapter
import com.kennyc.view.MultiStateView
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.AnimatorUtils
import com.ryan.droidlab.utils.LogUtils
import com.ryan.droidlab.utils.listener.OnClickListener2
import com.ryan.wanandroid.databinding.ActivityCoinBinding
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.model.CoinRecordModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.ui.adapter.CoinRecordAdapter
import com.ryan.wanandroid.ui.dialog.WebDialog
import com.ryan.wanandroid.ui.module.mine.vm.CoinViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.widget.BravhLoadMoreView
import kotlinx.coroutines.CoroutineScope
import per.goweii.actionbarex.common.ActionBarSuper

/**
 * 积分页面
 *
 */
class CoinActivity : BaseMvvmActivity() {
    override val vm: CoinViewModel by viewModels()
    override val vb: ActivityCoinBinding by viewBinding(ActivityCoinBinding::inflate)

    companion object {
        private const val PAGE_START = 1

        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, CoinActivity::class.java))
        }
    }

    private lateinit var abc: ActionBarSuper
    private lateinit var tv_coin: TextView
    private lateinit var msv: MultiStateView
    private lateinit var rv: RecyclerView

    private var currPage = PAGE_START
    private var mCoinRecordAdapter: CoinRecordAdapter? = null


    override fun initViews() {
        abc = vb.abc
        tv_coin = vb.tvCoin
        msv = vb.msv
        rv = vb.rv

        abc.getRightActionView(0).setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                WebDialog.create(this@CoinActivity, "https://wanandroid.com/blog/show/2653")
                    .show()
            }
        })
        abc.getRightActionView(1).setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                CoinRankActivity.Companion.start(this@CoinActivity)
            }
        })

        tv_coin.text = "0"
        rv.layoutManager = LinearLayoutManager(this)
        mCoinRecordAdapter = CoinRecordAdapter().also { adapter ->
            adapter.setLoadMoreView(BravhLoadMoreView())
            adapter.setEnableLoadMore(false)
            adapter.setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                vm.getCoinRecordList(currPage)
            }, rv)
        }
        rv.adapter = mCoinRecordAdapter

        MultiStateUtils.Companion.setEmptyAndErrorClick(msv) {
            MultiStateUtils.Companion.toLoading(msv)
            currPage = PAGE_START
            vm.getCoinRecordList(currPage)
        }
    }

    override fun loadData() {
        vm.getCoin()
        MultiStateUtils.Companion.toLoading(msv)
        currPage = PAGE_START
        vm.getCoinRecordList(currPage)
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.coinState.collectIn(scope) {
            it?.onSuccess { data ->
                getCoinSuccess(data)
            }?.onFailure { e ->
                getCoinFail(e.message ?: "未知错误")
            }
        }
        vm.coinRecordState.collectIn(scope) {
            it?.onSuccess { data ->
                getCoinRecordListSuccess(data)
            }?.onFailure { e ->
                getCoinRecordListFail()

            }
        }
    }

    private fun getCoinSuccess(coin: Int) {
        LogUtils.i(this::class.java.name, "getCoinSuccess")
        AnimatorUtils.doIntAnim(tv_coin, coin, 1000)
    }

    private fun getCoinFail(msg: String) {
        LogUtils.i(this::class.java.name, "getCoinFail")
        ToastMaker.showShort(msg)
    }

    private fun getCoinRecordListSuccess(data: PageModel<CoinRecordModel>) {
        LogUtils.i(this::class.java.name, "getCoinRecordListSuccess")
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mCoinRecordAdapter?.setNewData(data.data)
            mCoinRecordAdapter?.setEnableLoadMore(true)
            if (data.data.isNullOrEmpty()) {
                MultiStateUtils.Companion.toEmpty(msv)
            } else {
                MultiStateUtils.Companion.toContent(msv)
            }
        } else {
            mCoinRecordAdapter?.addData(data.data)
            mCoinRecordAdapter?.loadMoreComplete()
        }
        if (data.over) {
            mCoinRecordAdapter?.loadMoreEnd()
        }
    }

    private fun getCoinRecordListFail() {
        LogUtils.i(this::class.java.name, "getCoinRecordListFail")
        mCoinRecordAdapter?.loadMoreFail()
        if (currPage == PAGE_START) {
            MultiStateUtils.Companion.toError(msv)
        }
    }
}