package com.ryan.wanandroid.ui.module.book.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.chad.library.adapter4.util.setOnDebouncedItemClick
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentBookBinding
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.ui.adapter.BookAdapter
import com.ryan.wanandroid.oldModel.model.BookBean
import com.ryan.wanandroid.ui.module.book.ui.activity.BookActivity
import com.ryan.wanandroid.ui.module.book.vm.BookShelfViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.widget.refresh.SimpleOnMultiListener
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.constant.RefreshState
import kotlinx.coroutines.CoroutineScope

/**
 * 书架界面
 */
class BookShelfFragment : BaseMvvmFragment() {
    override val vb: FragmentBookBinding by viewBinding(FragmentBookBinding::inflate)
    override val vm: BookShelfViewModel by viewModels()
    private lateinit var adapter: BookAdapter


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
        adapter = BookAdapter()
        adapter.setOnDebouncedItemClick { adapter, _, i ->
            BookActivity.start(requireContext(),adapter.getItem(i))
        }
        vb.rv.adapter = adapter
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
                addBook(data)
            }?.onFailure {
                MultiStateUtils.toError(vb.msv)
            }
        }
    }

    private fun addBook(data:List<BookBean>){
        if (data.isEmpty()){
            MultiStateUtils.toEmpty(vb.msv,true)
        }else{
            adapter.submitList(data)
            MultiStateUtils.toContent(vb.msv)
        }
    }
}