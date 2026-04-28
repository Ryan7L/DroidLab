package com.ryan.wanandroid.ui.module.book.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.chad.library.adapter4.util.setOnDebouncedItemClick
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.droidlab.core.base.mvvm.vm.handle
import com.ryan.droidlab.core.base.mvvm.vm.onEmpty
import com.ryan.droidlab.core.base.mvvm.vm.onError
import com.ryan.droidlab.core.base.mvvm.vm.onSuccess
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentBookBinding
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.ui.adapter.BookAdapter
import com.ryan.wanandroid.ui.module.book.ui.activity.BookActivity
import com.ryan.wanandroid.ui.module.book.vm.BookShelfViewModel
import com.ryan.wanandroid.utils.ext.setEmptyAndErrorClick
import com.ryan.wanandroid.utils.ext.setMultiListener
import com.ryan.wanandroid.utils.ext.toContent
import com.ryan.wanandroid.utils.ext.toEmpty
import com.ryan.wanandroid.utils.ext.toError
import com.ryan.wanandroid.utils.ext.toLoading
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
        vb.srl.setMultiListener(onFooterMoving = { _, isDragging, percent, _, _, _->
            if (vb.srl.state != RefreshState.PullUpCanceled && isDragging && percent > 1.2F) {
                vb.srl.closeHeaderOrFooter()
                CloseSecondFloorEvent().post()
            }
            
        })
        vb.rv.layoutManager = GridLayoutManager(context, 3)
        adapter = BookAdapter()
        adapter.setOnDebouncedItemClick { adapter, _, i ->
            BookActivity.start(requireContext(),adapter.getItem(i))
        }
        vb.rv.adapter = adapter
        vb.msv.setEmptyAndErrorClick {
            vb.msv.toLoading()
            vm.getList()
        }
    }

    override fun loadData() {
        vb.msv.toLoading()
        vm.getList()
    }



    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.bookState.collectIn(scope) {state->
            state.handle(emptyChecker = {it.isEmpty()}){
                onData {
                    adapter.submitList(it)
                    vb.msv.toContent()
                }
                onEmpty {
                    vb.msv.toEmpty(true)
                }
                onError {
                    vb.msv.toError()
                }
            }
        }
    }
}