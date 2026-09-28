package com.ryan.wanandroid.feature.book.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.ryan.wanandroid.common.ext.collectIn
import com.ryan.wanandroid.common.ext.setMultiListener
import com.ryan.wanandroid.common.ext.viewBinding
import com.ryan.wanandroid.common.utils.MultiStateUtils
import com.ryan.wanandroid.common.utils.SmartRefreshUtils
import com.ryan.wanandroid.common.widget.BravhLoadMoreView
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.databinding.FragmentBookBinding
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.feature.book.adapter.BookAdapter
import com.ryan.wanandroid.feature.book.ui.activity.BookDetailsActivity
import com.ryan.wanandroid.feature.book.vm.BookViewModel
import com.ryan.wanandroid.model.BookBean
import com.scwang.smart.refresh.layout.constant.RefreshState
import kotlinx.coroutines.CoroutineScope

class BookFragment : BaseMvvmFragment() {
    override val vb: FragmentBookBinding by viewBinding(FragmentBookBinding::inflate)
    override val vm: BookViewModel by viewModels()
    private lateinit var mAdapter: BookAdapter
    
    
    override fun initViews() {
        SmartRefreshUtils.with(vb.srl).pureScrollMode()
        vb.srl.setMultiListener(
            onFooterMoving = { _, isDragging, percent, _, _, _ ->
                if (vb.srl.state != RefreshState.PullUpCanceled && isDragging && percent > 1.2F) {
                    vb.srl.closeHeaderOrFooter()
                    CloseSecondFloorEvent().post()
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