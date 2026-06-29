package com.ryan.wanandroid.module.book.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.ryan.devdroid.common.widget.BravhLoadMoreView
import com.ryan.devdroid.common.widget.refresh.SimpleOnMultiListener
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentBookBinding
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.module.book.adapter.BookAdapter
import com.ryan.wanandroid.module.book.model.BookBean
import com.ryan.wanandroid.module.book.ui.activity.BookDetailsActivity
import com.ryan.wanandroid.module.book.vm.BookViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.constant.RefreshState
import kotlinx.coroutines.CoroutineScope

class BookFragment : BaseMvvmFragment() {
    override val vb: FragmentBookBinding by viewBinding(FragmentBookBinding::inflate)
    override val vm: BookViewModel by viewModels()
    private lateinit var mAdapter: BookAdapter


    override fun initViews() {
        SmartRefreshUtils.with(vb.srl).pureScrollMode()
        vb.srl.setOnMultiListener(object : SimpleOnMultiListener() {
            override fun onFooterMoving(
                footer: RefreshFooter?,
                isDragging: Boolean,
                percent: Float,
                offset: Int,
                footerHeight: Int,
                maxDragHeight: Int
            ) {
                super.onFooterMoving(
                    footer, isDragging, percent, offset, footerHeight, maxDragHeight
                )
                if (vb.srl.state != RefreshState.PullUpCanceled && isDragging && percent > 1.2F) {
                    vb.srl.closeHeaderOrFooter()
                    CloseSecondFloorEvent().post()
                }
            }
        })
        vb.rv.layoutManager = GridLayoutManager(context, 3)
        mAdapter = BookAdapter()
        mAdapter.setLoadMoreView(BravhLoadMoreView())
        mAdapter.setEnableLoadMore(false)
        mAdapter.setOnItemClickListener { _, _, position ->
            mAdapter.getItem(position)?.let { item ->
                BookDetailsActivity.start(requireContext(), item)
            }
        }
        vb.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(vb.msv) {
            MultiStateUtils.toLoading(vb.msv)
            vm.getList()
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
        vm.getList()
    }



    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.bookState.collectIn(scope) {
            it?.onSuccess { data ->
                getBookListSuccess(data)
            }?.onFailure {
                getBookListFailed()
            }
        }
    }

    private fun getBookListSuccess(list: List<BookBean>) {
        mAdapter.setNewData(list)
        if (list.isEmpty()) {
            MultiStateUtils.toEmpty(vb.msv, true)
        } else {
            MultiStateUtils.toContent(vb.msv)
        }
    }

    private fun getBookListFailed() {
        MultiStateUtils.toError(vb.msv)
    }
}