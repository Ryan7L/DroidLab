package com.ryan.wanandroid.module.mine.fragment

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager.widget.ViewPager
import androidx.viewpager.widget.ViewPager.OnPageChangeListener
import com.chad.library.adapter.base.BaseQuickAdapter
import com.ryan.droidlab.core.base.BaseFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentMessageReadedBinding
import com.ryan.wanandroid.event.MessageDeleteEvent
import com.ryan.wanandroid.module.main.model.ListBean
import com.ryan.wanandroid.module.mine.adapter.MessageReadedAdapter
import com.ryan.wanandroid.module.mine.model.MessageBean
import com.ryan.wanandroid.module.mine.presenter.MessageReadedPresenter
import com.ryan.wanandroid.module.mine.view.MessageReadedView
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * @author CuiZhen
 * @date 2020/5/16
 */
class MessageReadedFragment : BaseFragment<MessageReadedPresenter, FragmentMessageReadedBinding>(), MessageReadedView {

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
            presenter.getMessageReadList(currPage)
        }
    }

    override fun isRegisterEventBus(): Boolean {
        return true
    }

    override fun initViewBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentMessageReadedBinding {
        return FragmentMessageReadedBinding.inflate(inflater, container, false)
    }

    override fun initPresenter() = MessageReadedPresenter()

    override fun initView() {
        mSmartRefreshUtils = SmartRefreshUtils.with(binding.srl)
        mSmartRefreshUtils.pureScrollMode()
        mSmartRefreshUtils.setRefreshListener {
            currPage = PAGE_START
            presenter.getMessageReadList(currPage)
        }
        binding.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = MessageReadedAdapter()
        mAdapter.setEnableLoadMore(false)
        mAdapter.setOnLoadMoreListener({
            presenter.getMessageReadList(currPage)
        }, binding.rv)
        mAdapter.onItemChildClickListener = BaseQuickAdapter.OnItemChildClickListener { _, view, position ->
            mAdapter.closeAll(null)
            val item = mAdapter.getItem(position) ?: return@OnItemChildClickListener
            when (view.id) {
                R.id.rl_message -> {
                    UrlOpenUtils.with(item.realLink).open(context)
                }
                R.id.tv_delete -> {
                    presenter.delete(item)
                }
            }
        }
        binding.rv.adapter = mAdapter
        MultiStateUtils.setEmptyAndErrorClick(binding.msv, SimpleListener {
            MultiStateUtils.toLoading(binding.msv)
            currPage = PAGE_START
            presenter.getMessageReadList(currPage)
        })
        val parent = rootView?.parent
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
    }

    override fun onVisible(isFirstVisible: Boolean) {
        super.onVisible(isFirstVisible)
        if (isFirstVisible) {
            MultiStateUtils.toLoading(binding.msv)
            currPage = PAGE_START
            presenter.getMessageReadList(currPage)
        }
    }

    override fun getMessageReadListSuccess(code: Int, data: ListBean<MessageBean>) {
        if (data.curPage == PAGE_START) {
            mAdapter.setNewData(data.datas)
            mAdapter.setEnableLoadMore(true)
            if (data.datas == null || data.datas.isEmpty()) {
                MultiStateUtils.toEmpty(binding.msv)
            } else {
                MultiStateUtils.toContent(binding.msv)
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

    override fun getMessageReadListFail(code: Int, msg: String) {
    }

    override fun deleteMessageSuccess(code: Int, data: MessageBean) {
        MessageDeleteEvent.post(data)
    }

    override fun deleteMessageFail(code: Int, msg: String) {
    }
}