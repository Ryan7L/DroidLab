package com.ryan.wanandroid.feature.navigation.ui

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.ScrollTop
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding
import com.ryan.wanandroid.model.NaviBean
import com.ryan.wanandroid.feature.navigation.adapter.NaviAdapter
import com.ryan.wanandroid.feature.navigation.vm.NaviViewModel
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope

class NaviFragment : BaseMvvmFragment(), ScrollTop {
    override val vb: FragmentKnowledgeNavigationChildBinding by viewBinding(
        FragmentKnowledgeNavigationChildBinding::inflate
    )
    override val vm: NaviViewModel by viewModels()

    companion object {
        @JvmStatic
        fun create() = NaviFragment()
    }

    private lateinit var mAdapter: NaviAdapter


    override fun initViews() {
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = NaviAdapter().apply {
            setEnableLoadMore(false)
            setOnItemClickListener { bean, _ ->
                UrlOpenUtils.Companion.with(bean).open(context)
            }
        }
        vb.rv.adapter = mAdapter
        MultiStateUtils.Companion.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.Companion.toLoading(vb.msv)
            vm.getKnowledgeList()
        }
    }

    override fun loadData() {
        MultiStateUtils.Companion.toLoading(vb.msv)
//        vm.getKnowledgeListCache()
        vm.getKnowledgeList()
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            vb.rv.smoothScrollTop()
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.naviState.collectIn(scope) {
            it?.onSuccess { data ->
                getNaviListSuccess(data)
            }?.onFailure { e ->
                getNaviListFail(e.message ?: getString(R.string.unknown_error))
            }
        }
    }

    private fun getNaviListSuccess(data: List<NaviBean>) {
        mAdapter.setNewData(data)
        if (data.isEmpty()) {
            MultiStateUtils.Companion.toEmpty(vb.msv)
        } else {
            MultiStateUtils.Companion.toContent(vb.msv)
        }
    }

    private fun getNaviListFail(msg: String) {
        ToastMaker.showShort(msg)
        MultiStateUtils.Companion.toError(vb.msv)
    }
}