package com.ryan.wanandroid.module.book.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.databinding.FragmentBookBinding
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.module.book.activity.BookDetailsActivity
import com.ryan.wanandroid.module.book.adapter.BookAdapter
import com.ryan.wanandroid.module.book.contract.BookPresenter
import com.ryan.wanandroid.module.book.contract.BookView
import com.ryan.wanandroid.module.book.model.BookBean
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.widget.BravhLoadMoreView
import com.ryan.wanandroid.widget.refresh.SimpleOnMultiListener
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.constant.RefreshState

class BookFragment : BaseFragment<BookPresenter, FragmentBookBinding>(), BookView {
    private lateinit var mAdapter: BookAdapter

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentBookBinding {
        return FragmentBookBinding.inflate(inflater, container, false)
    }

    override fun initPresenter(): BookPresenter = BookPresenter()

    override fun initView() {
        SmartRefreshUtils.with(binding.srl).pureScrollMode()
        binding.srl.setOnMultiListener(object : SimpleOnMultiListener() {
            override fun onFooterMoving(
                footer: RefreshFooter?,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                footerHeight: Int,
                maxDragHeight: Int
            ) {
                super.onFooterMoving(
                    footer,
                    isDragging,
                    percent,
                    offset,
                    footerHeight,
                    maxDragHeight
                )
                if (binding.srl.state != RefreshState.PullUpCanceled && isDragging && percent > 1.2F) {
                    binding.srl.closeHeaderOrFooter()
                    CloseSecondFloorEvent().post()
                }
            }
        })
        binding.rv.layoutManager = GridLayoutManager(context, 3)
        mAdapter = BookAdapter()
        mAdapter.setLoadMoreView(BravhLoadMoreView())
        mAdapter.setEnableLoadMore(false)
        mAdapter.setOnItemClickListener { _, _, position ->
            mAdapter.getItem(position)?.let { item ->
                BookDetailsActivity.start(requireContext(), item)
            }
        }
        binding.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            MultiStateUtils.toLoading(binding.msv)
            presenter.getList()
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(binding.msv)
    }


    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        presenter.getList()
    }

    override fun onInvisible() {
        super.onInvisible()
    }

    override fun isRegisterEventBus(): Boolean = false

    override fun getBookListSuccess(list: List<BookBean>) {
        mAdapter.setNewData(list)
        if (list.isEmpty()) {
            MultiStateUtils.toEmpty(binding.msv, true)
        } else {
            MultiStateUtils.toContent(binding.msv)
        }
    }

    override fun getBookListFailed() {
        MultiStateUtils.toError(binding.msv)
    }
}