package com.ryan.wanandroid.module.mine.ui.fragment

import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.utils.listener.SimpleListener
import com.ryan.wanandroid.databinding.FragmentMessageUnreadBinding
import com.ryan.wanandroid.event.MessageDeleteEvent
import com.ryan.wanandroid.event.MessageUpdateEvent
import com.ryan.wanandroid.module.main.model.ListBean
import com.ryan.wanandroid.module.mine.adapter.MessageUnreadAdapter
import com.ryan.wanandroid.module.mine.model.MessageBean
import com.ryan.wanandroid.module.mine.vm.MessageViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2020/5/16
 */
class MessageUnreadFragment : BaseMvvmFragment() {

    override val vb: FragmentMessageUnreadBinding by viewBinding(FragmentMessageUnreadBinding::inflate)

    override val vm: MessageViewModel by activityViewModels()

    companion object {
        const val PAGE_START = 1
        fun create() = MessageUnreadFragment()
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: MessageUnreadAdapter

    private var currPage = PAGE_START

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageDeleteEvent(event: MessageDeleteEvent) {
        if (isDetached) return
        mAdapter.data.forEachIndexed { index, notificationBean ->
            if (notificationBean.id == event.messageBean.id) {
                mAdapter.remove(index)
                return@forEachIndexed
            }
        }
        if (mAdapter.data.isEmpty()) {
            currPage = PAGE_START
            vm.getMessageUnreadList(currPage)
        }
    }

    override val isRegisterEventBus: Boolean
        get() = true

    override fun initViews() {
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl)
        mSmartRefreshUtils.pureScrollMode()
        mSmartRefreshUtils.setRefreshListener {
            currPage = PAGE_START
            vm.getMessageUnreadList(currPage)
        }
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = MessageUnreadAdapter()
        mAdapter.setEnableLoadMore(false)
        mAdapter.setOnLoadMoreListener({
            vm.getMessageUnreadList(currPage)
        }, vb.rv)
        mAdapter.onItemClickListener = BaseQuickAdapter.OnItemClickListener { _, _, position ->
            mAdapter.getItem(position)?.let {
                UrlOpenUtils.with(it.realLink).open(context)
            }
        }
        vb.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(vb.msv, SimpleListener {
            MultiStateUtils.toLoading(vb.msv)
            currPage = PAGE_START
            vm.getMessageUnreadList(currPage)
        })
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
        currPage = PAGE_START
        vm.getMessageUnreadList(currPage)
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.unReadMsgState.collectIn(scope) {
            it?.onSuccess { data ->
                getMessageUnreadListSuccess(data)
            }
        }
    }


    private fun getMessageUnreadListSuccess(data: ListBean<MessageBean>) {
        if (data.curPage == PAGE_START) {
            mAdapter.setNewData(data.datas)
            mAdapter.setEnableLoadMore(true)
            if (data.datas == null || data.datas.isEmpty()) {
                MultiStateUtils.toEmpty(vb.msv)
            } else {
                MultiStateUtils.toContent(vb.msv)
            }
        } else {
            mAdapter.addData(data.datas)
            mAdapter.loadMoreComplete()
        }
        if (data.isOver) {
            mAdapter.loadMoreEnd()
        }
        mSmartRefreshUtils.success()
        currPage++
        MessageUpdateEvent().post()
    }

    private fun getMessageUnreadListFail(code: Int, msg: String) {
    }
}