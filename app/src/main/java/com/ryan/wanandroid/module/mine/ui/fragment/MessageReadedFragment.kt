package com.ryan.wanandroid.module.mine.ui.fragment

import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager.widget.ViewPager
import androidx.viewpager.widget.ViewPager.OnPageChangeListener
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.wanandroid.R
import com.ryan.wanandroid.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.wanandroid.core.utils.SmartRefreshUtils
import com.ryan.wanandroid.core.utils.ext.collectIn
import com.ryan.wanandroid.core.utils.ext.viewBinding
import com.ryan.wanandroid.databinding.FragmentMessageReadedBinding
import com.ryan.wanandroid.event.MessageDeleteEvent
import com.ryan.wanandroid.module.main.model.ListBean
import com.ryan.wanandroid.module.mine.adapter.MessageReadedAdapter
import com.ryan.wanandroid.module.mine.model.MessageBean
import com.ryan.wanandroid.module.mine.vm.MessageViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import com.ryan.wanandroid.utils.listener.SimpleListener
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2020/5/16
 */
class MessageReadedFragment : BaseMvvmFragment() {

    override val vb: FragmentMessageReadedBinding by viewBinding(FragmentMessageReadedBinding::inflate)

    override val vm: MessageViewModel by activityViewModels ()


    companion object {
        const val PAGE_START = 1
        fun create() = MessageReadedFragment()
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: MessageReadedAdapter

    private var currPage = PAGE_START

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageDeleteEvent(event: MessageDeleteEvent) {
        if (isDetached) return
        mAdapter.data.forEachIndexed { index, messageBean ->
            if (messageBean.id == event.messageBean.id) {
                mAdapter.remove(index)
                return@forEachIndexed
            }
        }
        if (mAdapter.data.isEmpty()) {
            currPage = PAGE_START
            vm.getMessageReadList(currPage)
        }
    }

    override val isRegisterEventBus: Boolean
        get() = true

    override fun initViews() {
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl)
        mSmartRefreshUtils.pureScrollMode()
        mSmartRefreshUtils.setRefreshListener {
            currPage = PAGE_START
            vm.getMessageReadList(currPage)
        }
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = MessageReadedAdapter()
        mAdapter.setEnableLoadMore(false)
        mAdapter.setOnLoadMoreListener({
            vm.getMessageReadList(currPage)
        }, vb.rv)
        mAdapter.onItemChildClickListener = BaseQuickAdapter.OnItemChildClickListener { _, view, position ->
            mAdapter.closeAll(null)
            val item = mAdapter.getItem(position) ?: return@OnItemChildClickListener
            when (view.id) {
                R.id.rl_message -> {
                    UrlOpenUtils.with(item.realLink).open(context)
                }
                R.id.tv_delete -> {
                    vm.delete(item)
                }
            }
        }
        vb.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(vb.msv, SimpleListener {
            MultiStateUtils.toLoading(vb.msv)
            currPage = PAGE_START
            vm.getMessageReadList(currPage)
        })
        val parent = vb.root.parent
        if (parent is ViewPager) {
            parent.addOnPageChangeListener(object : OnPageChangeListener {
                override fun onPageScrolled(i: Int, v: Float, i1: Int) {}
                override fun onPageSelected(i: Int) {}
                override fun onPageScrollStateChanged(i: Int) {
                    if (i != ViewPager.SCROLL_STATE_IDLE) {
                        mAdapter.closeAll(null)
                    }
                }
            })
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
        currPage = PAGE_START
        vm.getMessageReadList(currPage)
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)
        vm.msgState.collectIn(scope){
            it?.onSuccess { data->
                getMessageReadListSuccess(data)
            }
        }
        vm.msgDeleteEvent.collectIn(scope){
            it.onSuccess { data->
                deleteMessageSuccess(data)
            }

        }
    }
    private fun getMessageReadListSuccess(data: ListBean<MessageBean>) {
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
    }

    private fun getMessageReadListFail() {
    }

    private fun deleteMessageSuccess(data: MessageBean) {
        MessageDeleteEvent.post(data)
    }

    private fun deleteMessageFail() {
    }
}