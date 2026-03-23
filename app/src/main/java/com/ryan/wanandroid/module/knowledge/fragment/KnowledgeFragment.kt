package com.ryan.wanandroid.module.knowledge.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.ui.toast.ToastMaker
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.FragmentKnowledgeNavigationChildBinding
import com.ryan.wanandroid.module.knowledge.activity.KnowledgeArticleActivity
import com.ryan.wanandroid.module.knowledge.adapter.KnowledgeAdapter
import com.ryan.wanandroid.module.knowledge.presenter.KnowledgePresenter
import com.ryan.wanandroid.module.knowledge.view.KnowledgeView
import com.ryan.wanandroid.module.main.model.ChapterBean
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.RvScrollTopUtils

/**
 * @author CuiZhen
 * @date 2019/5/12
 * GitHub: https://github.com/goweii
 */
class KnowledgeFragment : BaseFragment<KnowledgePresenter, FragmentKnowledgeNavigationChildBinding>(),
    RvScrollTopUtils.ScrollTop, KnowledgeView {

    companion object {
        @JvmStatic
        fun create() = KnowledgeFragment()
    }

    private lateinit var mAdapter: KnowledgeAdapter

    override fun initViewBinding(inflater: LayoutInflater, container: ViewGroup?) =
        FragmentKnowledgeNavigationChildBinding.inflate(inflater, container, false)

    override fun initPresenter() = KnowledgePresenter()

    override fun initView() {
        binding.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = KnowledgeAdapter().apply {
            setEnableLoadMore(false)
            setOnItemClickListener { bean, pos ->
                KnowledgeArticleActivity.start(
                    requireContext(),
                    bean,
                    pos
                )
            }
        }
        binding.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, object : SimpleListener {
            override fun onResult() {
                MultiStateUtils.toLoading(binding.msv)
                presenter.getKnowledgeList()
            }
        })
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

    override fun getKnowledgeListSuccess(code: Int, data: List<ChapterBean>) {
        mAdapter.setNewData(data)
        if (data.isNullOrEmpty()) {
            MultiStateUtils.toEmpty(binding.msv)
        } else {
            MultiStateUtils.toContent(binding.msv)
        }
    }

    override fun getKnowledgeListFail(code: Int, msg: String) {
        ToastMaker.showShort(msg)
        MultiStateUtils.toError(binding.msv)
    }
}