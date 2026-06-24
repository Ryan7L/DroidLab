package com.ryan.wanandroid.ui.module.knowledge.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.devdroid.common.ui.widget.ToastMaker
import com.ryan.wanandroid.common.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.common.utils.ext.collectIn
import com.ryan.wanandroid.common.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding
import com.ryan.wanandroid.model.model.ChapterModel
import com.ryan.wanandroid.ui.adapter.KnowledgeAdapter
import com.ryan.wanandroid.ui.module.knowledge.ui.activity.KnowledgeDetailActivity
import com.ryan.wanandroid.ui.module.knowledge.vm.KnowledgeViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils
import com.ryan.wanandroid.utils.utils.listener.SimpleListener
import kotlinx.coroutines.CoroutineScope

/**
 * 知识体系导航页面
 */
class KnowledgeNavFragment : BaseMvvmFragment(), RvScrollTopUtils.ScrollTop {

    override val vb: FragmentKnowledgeNavigationChildBinding by viewBinding(
        FragmentKnowledgeNavigationChildBinding::inflate
    )
    override val vm: KnowledgeViewModel by viewModels()

    companion object {
        @JvmStatic
        fun create() = KnowledgeNavFragment()
    }

    private lateinit var mAdapter: KnowledgeAdapter


    override fun initViews() {
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = KnowledgeAdapter().apply {
            setEnableLoadMore(false)
            setOnItemClickListener { bean, pos ->
                KnowledgeDetailActivity.start(
                    requireContext(), bean, pos
                )
            }
        }
        vb.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(vb.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(vb.msv)
                vm.getKnowledgeList()
            }
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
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
        vm.knowledgeState.collectIn(scope) {
            it?.onSuccess { data ->
                getKnowledgeListSuccess(data)
            }?.onFailure { e ->
                getKnowledgeListFail(e.message ?: "未知错误")
            }
        }
    }

    private fun getKnowledgeListSuccess(data: List<ChapterModel>) {
        mAdapter.setNewData(data)
        if (data.isEmpty()) {
            MultiStateUtils.toEmpty(vb.msv)
        } else {
            MultiStateUtils.toContent(vb.msv)
        }
    }

    private fun getKnowledgeListFail(msg: String) {
        ToastMaker.showShort(msg)
        MultiStateUtils.toError(vb.msv)
    }
}