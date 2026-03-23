package com.ryan.wanandroid.module.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter.base.BaseQuickAdapter
import com.kennyc.view.MultiStateView
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.AnimatorUtils
import com.ryan.droidlab.utils.listener.OnClickListener2
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.ActivityCoinBinding
import com.ryan.wanandroid.module.main.dialog.WebDialog
import com.ryan.wanandroid.module.mine.adapter.CoinRecordAdapter
import com.ryan.wanandroid.module.mine.model.CoinRecordBean
import com.ryan.wanandroid.module.mine.presenter.CoinPresenter
import com.ryan.wanandroid.module.mine.view.CoinView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.widget.BravhLoadMoreView
import per.goweii.actionbarex.common.ActionBarSuper

class CoinActivity : BaseActivity<CoinPresenter, ActivityCoinBinding>(), CoinView {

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

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityCoinBinding.inflate(inflater)

    override fun initPresenter() = CoinPresenter()

    override fun initView() {
        abc = binding.abc
        tv_coin = binding.tvCoin
        msv = binding.msv
        rv = binding.rv

        abc.getRightActionView(0).setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                WebDialog.create(context, "https://www.wanandroid.com/blog/show/2653").show()
            }
        })
        abc.getRightActionView(1).setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) {
                CoinRankActivity.start(context)
            }
        })

        tv_coin.text = "0"
        rv.layoutManager = LinearLayoutManager(context)
        mCoinRecordAdapter = CoinRecordAdapter().also { adapter ->
            adapter.setLoadMoreView(BravhLoadMoreView())
            adapter.setEnableLoadMore(false)
            adapter.setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                presenter.getCoinRecordList(currPage)
            }, rv)
        }
        rv.adapter = mCoinRecordAdapter

        MultiStateUtils.setEmptyAndErrorClick(msv) {
            MultiStateUtils.toLoading(msv)
            currPage = PAGE_START
            presenter.getCoinRecordList(currPage)
        }
    }

    override fun loadData() {
        presenter.getCoin()
        MultiStateUtils.toLoading(msv)
        currPage = PAGE_START
        presenter.getCoinRecordList(currPage)
    }

    override fun getCoinSuccess(code: Int, coin: Int) {
        AnimatorUtils.doIntAnim(tv_coin, coin, 1000)
    }

    override fun getCoinFail(code: Int, msg: String) {
        ToastMaker.showShort(msg)
    }

    override fun getCoinRecordListSuccess(code: Int, data: CoinRecordBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mCoinRecordAdapter?.setNewData(data.datas)
            mCoinRecordAdapter?.setEnableLoadMore(true)
            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(msv)
            } else {
                MultiStateUtils.toContent(msv)
            }
        } else {
            mCoinRecordAdapter?.addData(data.datas)
            mCoinRecordAdapter?.loadMoreComplete()
        }
        if (data.isOver) {
            mCoinRecordAdapter?.loadMoreEnd()
        }
    }

    override fun getCoinRecordListFail(code: Int, msg: String) {
        mCoinRecordAdapter?.loadMoreFail()
        if (currPage == PAGE_START) {
            MultiStateUtils.toError(msv)
        }
    }
}