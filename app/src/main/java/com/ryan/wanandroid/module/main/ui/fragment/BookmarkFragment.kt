package com.ryan.wanandroid.module.main.ui.fragment

import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.ryan.devdroid.common.widget.BravhLoadMoreView
import com.ryan.devdroid.common.widget.refresh.SimpleOnMultiListener
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentBookmarkBinding
import com.ryan.wanandroid.db.model.ReadLaterModel
import com.ryan.wanandroid.event.CloseSecondFloorEvent
import com.ryan.wanandroid.event.ReadLaterEvent
import com.ryan.wanandroid.module.main.adapter.BookmarkAdapter
import com.ryan.wanandroid.module.main.vm.BookmarkViewModel
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.setEmptyAndErrorClick
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.toContent
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.toEmpty
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.toError
import com.ryan.wanandroid.utils.MultiStateUtils.Companion.toLoading
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.constant.RefreshState
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

class BookmarkFragment : BaseMvvmFragment() {

    override val vb: FragmentBookmarkBinding by viewBinding(FragmentBookmarkBinding::inflate)

    override val vm: BookmarkViewModel by viewModels()

    private lateinit var mAdapter: BookmarkAdapter

    private var offset = 0
    private val perPageCount = 20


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
                    footer,
                    isDragging,
                    percent,
                    offset,
                    footerHeight,
                    maxDragHeight
                )
                if (vb.srl.state != RefreshState.PullUpCanceled && isDragging && percent > 1.2F) {
                    vb.srl.closeHeaderOrFooter()
                    CloseSecondFloorEvent().post()
                }
            }
        })
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = BookmarkAdapter()
        mAdapter.setLoadMoreView(BravhLoadMoreView())
        mAdapter.setEnableLoadMore(true)
        mAdapter.setOnLoadMoreListener({ getPageList() }, vb.rv)
        mAdapter.setOnItemClickListener { _, _, position ->
            mAdapter.getItem(position)?.let { item ->
                UrlOpenUtils.with(item.link).open(context)
            }
        }
        vb.rv.adapter = mAdapter
        setEmptyAndErrorClick(vb.msv) {
            toLoading(vb.msv)
            offset = 0
            getPageList()
        }
    }

    override fun loadData() {
        toLoading(vb.msv)
        offset = 0
        getPageList()
    }


    override val isRegisterEventBus: Boolean
        get() = true

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onReadLaterEvent(event: ReadLaterEvent) {
        if (!isAdded) return
        offset = 0
        vm.getList(0, perPageCount)
    }

    private fun getPageList() {
        vm.getList(offset, perPageCount)
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.bookmarkState.collectIn(scope) {
            it?.onSuccess { data ->
                getBookmarkListSuccess(data)
            }?.onFailure {
                getBookmarkListFailed()
            }
        }
    }

    private fun getBookmarkListSuccess(list: List<ReadLaterModel>) {
        if (offset == 0) {
            mAdapter.setNewData(list)
            if (list.isEmpty()) {
                toEmpty(vb.msv, true)
            } else {
                toContent(vb.msv)
            }
        } else {
            mAdapter.addData(list)
            mAdapter.loadMoreComplete()
        }
        offset = mAdapter.data.size
        if (list.size < perPageCount) {
            mAdapter.loadMoreEnd()
        }
    }

    private fun getBookmarkListFailed() {
        if (offset == 0) {
            toError(vb.msv)
        } else {
            mAdapter.loadMoreFail()
        }
    }
}