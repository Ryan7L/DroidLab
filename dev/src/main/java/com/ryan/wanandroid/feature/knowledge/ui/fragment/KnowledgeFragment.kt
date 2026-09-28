package com.ryan.wanandroid.feature.knowledge.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.wanandroid.R
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.toast.ToastMaker
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.ScrollTop
import com.ryan.wanandroid.common.utils.listener.SimpleListener
import com.ryan.wanandroid.common.utils.smoothScrollTop
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding
import com.ryan.wanandroid.feature.knowledge.adapter.KnowledgeAdapter
import com.ryan.wanandroid.feature.knowledge.ui.activity.KnowledgeArticleActivity
import com.ryan.wanandroid.feature.knowledge.vm.KnowledgeViewModel
import com.ryan.wanandroid.model.ChapterBean
import kotlinx.coroutines.CoroutineScope

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
class KnowledgeFragment : BaseMvvmFragment(), ScrollTop {

    override val vb: FragmentKnowledgeNavigationChildBinding by viewBinding(
        FragmentKnowledgeNavigationChildBinding::inflate
    )
    override val vm: KnowledgeViewModel by viewModels()

    companion object {
        @JvmStatic
        fun create() = KnowledgeFragment()
    }

    private lateinit var mAdapter: KnowledgeAdapter


    override fun initViews() {
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = KnowledgeAdapter().apply {
            setEnableLoadMore(false)
            setOnItemClickListener { bean, pos ->
                KnowledgeArticleActivity.start(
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
            vb.rv.smoothScrollTop()
        }
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.knowledgeState.collectIn(scope) {
            it?.onSuccess { data ->
                getKnowledgeListSuccess(data)
            }?.onFailure { e ->
                getKnowledgeListFail(e.message ?: getString(R.string.unknown_error))
            }
        }
    }

    private fun getKnowledgeListSuccess(data: List<ChapterBean>) {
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