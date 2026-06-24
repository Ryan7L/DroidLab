package com.ryan.wanandroid.ui.module.navigation.ui

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding
import com.ryan.wanandroid.model.model.ResourceNavModel
import com.ryan.wanandroid.ui.adapter.NaviAdapter
import com.ryan.wanandroid.ui.module.navigation.vm.ResourceViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope

/**
 * 资源界面 内容为一些常用的网站或工具的导航
 *
 */
class ResourceFragment : BaseMvvmFragment(), RvScrollTopUtils.ScrollTop {
    override val vb: FragmentKnowledgeNavigationChildBinding by viewBinding(
        FragmentKnowledgeNavigationChildBinding::inflate
    )
    override val vm: ResourceViewModel by viewModels()

    companion object {
        @JvmStatic
        fun create() = ResourceFragment()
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
            RvScrollTopUtils.smoothScrollTop(vb.rv)
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.naviState.collectIn(scope) {
            it?.onSuccess { data ->
                getNaviListSuccess(data)
            }?.onFailure { e ->
                getNaviListFail(e.message ?: "未知错误")
            }
        }
    }

    private fun getNaviListSuccess(data: List<ResourceNavModel>) {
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