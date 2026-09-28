package com.ryan.wanandroid.feature.mine.ui.activity

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter.base.BaseQuickAdapter
import com.kennyc.view.MultiStateView
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.listener.OnClickListener2
import com.ryan.wanandroid.common.widget.BravhLoadMoreView
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmActivity
import com.ryan.wanandroid.databinding.ActivityCoinBinding
import com.ryan.wanandroid.feature.main.dialog.WebDialog
import com.ryan.wanandroid.feature.mine.adapter.CoinRecordAdapter
import com.ryan.wanandroid.feature.mine.vm.CoinViewModel
import com.ryan.wanandroid.model.CoinRecordBean
import kotlinx.coroutines.CoroutineScope
import per.goweii.actionbarex.common.ActionBarSuper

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
                WebDialog.create(this@CoinActivity, "https://www.wanandroid.com/blog/show/2653")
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
                getCoinFail(e.message ?: getString(R.string.unknown_error))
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
//        LogUtils.i(this::class.java.name, "getCoinSuccess")
        doIntAnim(tv_coin, coin, 1000)
    }
    
    
    /**
     * 数字滚动动画
     *
     * @param target   目标 TextView
     * @param to       动画结束值
     * @param duration 动画时长
     * @param from     动画起始值，默认取 target 当前文本内容解析为 Int，解析失败则为 0
     */
    private fun doIntAnim(
        target: TextView,
        to: Int,
        duration: Long,
        from: Int = target.text.toString().toIntOrNull() ?: 0
    ) {
        val animator = ValueAnimator.ofInt(from, to)
        animator.addUpdateListener { animation ->
            val value = animation.animatedValue as Int
            target.setText(value.toString())
        }
        animator.duration = duration
        animator.interpolator = DecelerateInterpolator()
        animator.start()
    }
    
    private fun getCoinFail(msg: String) {
//        LogUtils.i(this::class.java.name, "getCoinFail")
        ToastMaker.showShort(msg)
    }
    
    private fun getCoinRecordListSuccess(data: CoinRecordBean) {
//        LogUtils.i(this::class.java.name, "getCoinRecordListSuccess")
        currPage = data.curPage + PAGE_START
        if (data.curPage == 1) {
            mCoinRecordAdapter?.setNewData(data.datas)
            mCoinRecordAdapter?.setEnableLoadMore(true)
            if (data.datas.isNullOrEmpty()) {
                MultiStateUtils.Companion.toEmpty(msv)
            } else {
                MultiStateUtils.Companion.toContent(msv)
            }
        } else {
            mCoinRecordAdapter?.addData(data.datas)
            mCoinRecordAdapter?.loadMoreComplete()
        }
        if (data.isOver) {
            mCoinRecordAdapter?.loadMoreEnd()
        }
    }
    
    private fun getCoinRecordListFail() {
//        LogUtils.i(this::class.java.name, "getCoinRecordListFail")
        mCoinRecordAdapter?.loadMoreFail()
        if (currPage == PAGE_START) {
            MultiStateUtils.Companion.toError(msv)
        }
    }
}