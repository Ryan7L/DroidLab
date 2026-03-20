package com.ryan.wanandroid.module.navigation.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding
import com.ryan.wanandroid.module.navigation.adapter.NaviAdapter
import com.ryan.wanandroid.module.navigation.model.NaviBean
import com.ryan.wanandroid.module.navigation.presenter.NaviPresenter
import com.ryan.wanandroid.module.navigation.view.NaviView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.UrlOpenUtils

class NaviFragment : BaseFragment<NaviPresenter, FragmentKnowledgeNavigationChildBinding>(),
    RvScrollTopUtils.ScrollTop, NaviView {

    companion object {
        @JvmStatic
        fun create() = NaviFragment()
    }

    private lateinit var mAdapter: NaviAdapter

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentKnowledgeNavigationChildBinding.inflate(inflater, container, false)

    override fun initPresenter() = NaviPresenter()

    override fun initView() {
        binding.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = NaviAdapter().apply {
            setEnableLoadMore(false)
            setOnItemClickListener { bean, _ ->
                UrlOpenUtils.with(bean).open(context)
            }
        }
        binding.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            MultiStateUtils.toLoading(binding.msv)
            presenter.getKnowledgeList()
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
        presenter.getKnowledgeListCache()
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) {
            presenter.getKnowledgeList()
        }
    }

    override fun scrollTop() {
        if (isAdded && !isDetached) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
        }
    }

    override fun getNaviListSuccess(code: Int, data: List<NaviBean>) {
        mAdapter.setNewData(data)
        if (data.isEmpty()) {
            MultiStateUtils.toEmpty(binding.msv)
        } else {
            MultiStateUtils.toContent(binding.msv)
        }
    }

    override fun getNaviListFail(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        MultiStateUtils.toError(binding.msv)
    }
}