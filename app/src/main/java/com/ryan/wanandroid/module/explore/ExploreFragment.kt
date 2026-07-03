package com.ryan.wanandroid.module.explore

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.devdroid.common.ext.collectIn
import com.ryan.devdroid.common.ext.viewBinding
import com.ryan.devdroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.common.Config
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.FragmentExploreBinding
import com.ryan.wanandroid.model.DailyNewsBean
import com.ryan.wanandroid.module.explore.vm.ExploreViewModel
import com.ryan.wanandroid.module.main.ui.activity.ArticleActivity
import com.ryan.wanandroid.utils.MultiStateUtils
import kotlinx.coroutines.CoroutineScope

class ExploreFragment : BaseMvvmFragment() {
    
    override val vb: FragmentExploreBinding by viewBinding(FragmentExploreBinding::inflate)
    override val vm: ExploreViewModel by viewModels()
    private var mSmartRefreshUtils: SmartRefreshUtils? = null
    private var mAdapter: DailyNewsAdapter? = null

    private var lastClickTime = 0L


    override fun initViews() {
        vb.abc.titleTextView.setOnClickListener {
            val currClickTime = System.currentTimeMillis()
            if (currClickTime - lastClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                vb.rv.smoothScrollTop()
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
        MultiStateUtils.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.toLoading(vb.msv)
            vm.getDailyNewsFromNet()
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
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

    private fun getDailyNewsSuccess(data: List<DailyNewsBean>) {
        mAdapter?.setNewData(data)
        if (data.isEmpty()) {
            MultiStateUtils.toEmpty(vb.msv)
        } else {
            MultiStateUtils.toContent(vb.msv)
        }
        mSmartRefreshUtils?.success()
    }

    private fun getDailyFailed() {
        mSmartRefreshUtils!!.fail()
        MultiStateUtils.toError(vb.msv)
    }
}