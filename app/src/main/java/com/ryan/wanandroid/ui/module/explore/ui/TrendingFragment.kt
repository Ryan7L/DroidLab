package com.ryan.wanandroid.ui.module.explore.ui

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.databinding.FragmentExploreBinding
import com.ryan.wanandroid.model.model.DailyNewsModel
import com.ryan.wanandroid.ui.adapter.DailyNewsAdapter
import com.ryan.wanandroid.ui.module.explore.vm.TrendingViewModel
import com.ryan.wanandroid.ui.module.main.ui.activity.ArticleActivity
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import kotlinx.coroutines.CoroutineScope

/**
 * 今日热点界面
 */
class TrendingFragment : BaseMvvmFragment() {

    override val vb: FragmentExploreBinding by viewBinding(FragmentExploreBinding::inflate)
    override val vm: TrendingViewModel by viewModels()
    private var mSmartRefreshUtils: SmartRefreshUtils? = null
    private var mAdapter: DailyNewsAdapter? = null

    private var lastClickTime = 0L


    override fun initViews() {
        vb.abc.titleTextView.setOnClickListener {
            val currClickTime = System.currentTimeMillis()
            if (currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                RvScrollTopUtils.smoothScrollTop(vb.rv)
            }
            lastClickTime = currClickTime
        }
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl)
        mSmartRefreshUtils!!.pureScrollMode()
        mSmartRefreshUtils!!.setRefreshListener {
            vm.getDailyNewsFromNet()
        }
        vb.rv.setLayoutManager(LinearLayoutManager(context))
        mAdapter = DailyNewsAdapter()
        mAdapter!!.setEnableLoadMore(false)
        mAdapter!!.setOnItemClickListener { adapter, view, position ->
            val bean = mAdapter?.getItem(position)
            if (bean != null) {
                ArticleActivity.start(
                    requireContext(), bean.url, bean.title, -1, false, "", -1
                )
//                UrlOpenUtils.with(bean.url).open(requireContext())
            }
        }
        vb.rv.setAdapter(mAdapter)
        MultiStateUtils.Companion.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.Companion.toLoading(vb.msv)
            vm.getDailyNewsFromNet()
        }
    }

    override fun loadData() {
        MultiStateUtils.Companion.toLoading(vb.msv)
//        vm.getDailyNewsFromCache()
        vm.getDailyNewsFromNet()
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.dailyNewState.collectIn(scope) {
            it?.onSuccess { data ->
                getDailyNewsSuccess(data)
            }?.onFailure {
                getDailyFailed()
            }
        }
    }

    private fun getDailyNewsSuccess(data: List<DailyNewsModel>) {
        mAdapter?.setNewData(data)
        if (data.isEmpty()) {
            MultiStateUtils.Companion.toEmpty(vb.msv)
        } else {
            MultiStateUtils.Companion.toContent(vb.msv)
        }
        mSmartRefreshUtils?.success()
    }

    private fun getDailyFailed() {
        mSmartRefreshUtils!!.fail()
        MultiStateUtils.Companion.toError(vb.msv)
    }
}