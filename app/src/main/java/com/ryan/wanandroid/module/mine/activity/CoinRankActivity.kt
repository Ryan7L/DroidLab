package com.ryan.wanandroid.module.mine.activity

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter.base.BaseQuickAdapter
import com.kennyc.view.MultiStateView
import com.ryan.droidlab.core.base.BaseActivity
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.ActivityCoinRankBinding
import com.ryan.wanandroid.module.home.activity.UserPageActivity
import com.ryan.wanandroid.module.main.model.CoinInfoBean
import com.ryan.wanandroid.module.mine.adapter.CoinRankAdapter
import com.ryan.wanandroid.module.mine.model.CoinRankBean
import com.ryan.wanandroid.module.mine.presenter.CoinRankPresenter
import com.ryan.wanandroid.module.mine.view.CoinRankView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.widget.BravhLoadMoreView
import per.goweii.actionbarex.common.ActionBarCommon

class CoinRankActivity : BaseActivity<CoinRankPresenter, ActivityCoinRankBinding>(), CoinRankView {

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

    override fun initViewBinding(inflater: LayoutInflater) =
        ActivityCoinRankBinding.inflate(inflater)

    override fun initPresenter() = CoinRankPresenter()

    override fun initView() {
        abc = binding.abc
        msv = binding.msv
        rv = binding.rv

        abc.setOnRightIconClickListener { }

        rv.layoutManager = LinearLayoutManager(context)
        mAdapter = CoinRankAdapter().also { adapter ->
            adapter.setLoadMoreView(BravhLoadMoreView())
            adapter.setEnableLoadMore(false)
            adapter.setOnLoadMoreListener(BaseQuickAdapter.RequestLoadMoreListener {
                presenter.getCoinRankList(currPage)
            }, rv)
            adapter.setOnItemClickListener { _, _, position ->
                val item: CoinInfoBean? = adapter.getItem(position)
                if (item != null) {
                    UserPageActivity.start(context, item.userId)
                }
            }
        }
        rv.adapter = mAdapter

        MultiStateUtils.setEmptyAndErrorClick(msv) {
            MultiStateUtils.toLoading(msv)
            currPage = PAGE_START
            presenter.getCoinRankList(currPage)
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(msv)
        currPage = PAGE_START
        presenter.getCoinRankList(currPage)
    }

    override fun getCoinRankListSuccess(code: Int, data: CoinRankBean) {
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mAdapter?.setNewData(data.datas)
            mAdapter?.setEnableLoadMore(true)
            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.toEmpty(msv)
            } else {
                MultiStateUtils.toContent(msv)
            }
        } else {
            mAdapter?.addData(data.datas)
            mAdapter?.loadMoreComplete()
        }
        if (data.isOver) {
            mAdapter?.loadMoreEnd()
        }
    }

    override fun getCoinRankListFail(code: Int, msg: String) {
        mAdapter?.loadMoreFail()
        if (currPage == PAGE_START) {
            MultiStateUtils.toError(msv)
        }
    }
}