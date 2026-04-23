package com.ryan.wanandroid.ui.module.mine.ui.fragment

import android.os.Bundle
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager.widget.ViewPager
import com.chad.library.adapter.base.BaseQuickAdapter
import com.chad.library.adapter.base.BaseViewHolder
import com.ryan.droidlab.core.base.mvvm.ui.BaseMvvmFragment
import com.ryan.droidlab.core.utils.SmartRefreshUtils
import com.ryan.droidlab.core.utils.ext.collectIn
import com.ryan.droidlab.core.utils.ext.viewBinding
import com.ryan.droidlab.utils.listener.SimpleListener
import com.ryan.wanandroid.R
import com.ryan.wanandroid.databinding.FragmentMessageUnreadBinding
import com.ryan.wanandroid.event.MessageDeleteEvent
import com.ryan.wanandroid.event.MessageUpdateEvent
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.model.MessageModel
import com.ryan.wanandroid.model.model.PageModel
import com.ryan.wanandroid.ui.adapter.MessageReadedAdapter
import com.ryan.wanandroid.ui.adapter.MessageUnreadAdapter
import com.ryan.wanandroid.ui.module.mine.ui.fragment.MessageFragment.Companion.create
import com.ryan.wanandroid.ui.module.mine.vm.MessageViewModel
import com.ryan.wanandroid.utils.MultiStateUtils
import com.ryan.wanandroid.utils.UrlOpenUtils
import kotlinx.coroutines.CoroutineScope
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode

/**
 * 消息列表页（已读 / 未读通用）
 * 通过 [Mode] 区分两种模式，对外用 [create] 工厂方法构造。
 */
class MessageFragment : BaseMvvmFragment() {

    // ── 模式枚举 ──────────────────────────────────────────────────────────────

    enum class Mode { UNREAD, READ }

    // ── 伴生 & 工厂 ──────────────────────────────────────────────────────────

    companion object {
        private const val PAGE_START = 1
        private const val ARG_MODE  = "arg_mode"

        fun create(mode: Mode) = MessageFragment().apply {
            arguments = Bundle().apply { putSerializable(ARG_MODE, mode) }
        }
    }

    // ── 绑定 & ViewModel ─────────────────────────────────────────────────────

    override val vb: FragmentMessageUnreadBinding by viewBinding(FragmentMessageUnreadBinding::inflate)
    override val vm: MessageViewModel by activityViewModels()

    // ── 私有属性 ──────────────────────────────────────────────────────────────

    private val mode: Mode by lazy {
        @Suppress("DEPRECATION")
        arguments?.getSerializable(ARG_MODE) as? Mode ?: Mode.UNREAD
    }

    private lateinit var mSmartRefreshUtils: SmartRefreshUtils
    private lateinit var mAdapter: BaseQuickAdapter<MessageModel, BaseViewHolder>

    private var currPage = PAGE_START

    // ── EventBus ─────────────────────────────────────────────────────────────

    override val isRegisterEventBus: Boolean get() = true

    @Subscribe(threadMode = ThreadMode.MAIN)
    fun onMessageDeleteEvent(event: MessageDeleteEvent) {
        if (isDetached) return
        val index = mAdapter.data.indexOfFirst { it.id == event.messageBean.id }
        if (index != -1) mAdapter.remove(index)
        if (mAdapter.data.isEmpty()) {
            currPage = PAGE_START
            loadPage()
        }
    }

    // ── 生命周期 ──────────────────────────────────────────────────────────────

    override fun initViews() {
        // 下拉刷新
        mSmartRefreshUtils = SmartRefreshUtils.with(vb.srl).also { it.pureScrollMode() }
        mSmartRefreshUtils.setRefreshListener {
            currPage = PAGE_START
            loadPage()
        }

        // 列表 & 适配器
        vb.rv.layoutManager = LinearLayoutManager(context)
        mAdapter = buildAdapter()
        mAdapter.setEnableLoadMore(false)
        mAdapter.setOnLoadMoreListener({ loadPage() }, vb.rv)
        vb.rv.adapter = mAdapter

        // 空/错误状态点击重试
        MultiStateUtils.setEmptyAndErrorClick(vb.msv, SimpleListener {
            MultiStateUtils.toLoading(vb.msv)
            currPage = PAGE_START
            loadPage()
        })

        // 已读模式：ViewPager 滑动时收起侧滑菜单
        if (mode == Mode.READ) {
            (vb.root.parent as? ViewPager)?.addOnPageChangeListener(
                object : ViewPager.OnPageChangeListener {
                    override fun onPageScrolled(i: Int, v: Float, i1: Int) {}
                    override fun onPageSelected(i: Int) {}
                    override fun onPageScrollStateChanged(i: Int) {
                        if (i != ViewPager.SCROLL_STATE_IDLE) {
                            (mAdapter as? MessageReadedAdapter)?.closeAll(null)
                        }
                    }
                }
            )
        }
    }

    override fun loadData() {
        MultiStateUtils.toLoading(vb.msv)
        currPage = PAGE_START
        loadPage()
    }

    override fun addObserver(scope: CoroutineScope) {
        super.addObserver(scope)

        when (mode) {
            Mode.UNREAD -> vm.unReadMsgState.collectIn(scope) {
                it?.onSuccess { data -> onListLoaded(data) }
            }
            Mode.READ -> {
                vm.msgState.collectIn(scope) {
                    it?.onSuccess { data -> onListLoaded(data) }
                }
                vm.msgDeleteEvent.collectIn(scope) {
                    it.onSuccess { data -> MessageDeleteEvent.post(data) }
                }
            }
        }
    }

    // ── 私有方法 ──────────────────────────────────────────────────────────────

    /** 根据模式构建对应适配器，并配置点击事件 */
    private fun buildAdapter(): BaseQuickAdapter<MessageModel, BaseViewHolder> =
        when (mode) {
            Mode.UNREAD -> MessageUnreadAdapter().apply {
                onItemClickListener = BaseQuickAdapter.OnItemClickListener { _, _, position ->
                    getItem(position)?.let { UrlOpenUtils.with(it.realLink).open(context) }
                }
            }
            Mode.READ -> MessageReadedAdapter().apply {
                onItemChildClickListener = BaseQuickAdapter.OnItemChildClickListener { _, view, position ->
                    closeAll(null)
                    val item = getItem(position) ?: return@OnItemChildClickListener
                    when (view.id) {
                        R.id.rl_message -> UrlOpenUtils.with(item.realLink).open(context)
                        R.id.tv_delete  -> vm.delete(item)
                    }
                }
            }
        }

    /** 分页加载：根据模式调用不同 ViewModel 方法 */
    private fun loadPage() = when (mode) {
        Mode.UNREAD -> vm.getMessageUnreadList(currPage)
        Mode.READ   -> vm.getMessageReadList(currPage)
    }

    /** 列表数据到达后的统一处理 */
    private fun onListLoaded(data: PageModel<MessageModel>) {
        if (data.curPage == PAGE_START) {
            mAdapter.setNewData(data.data)
            mAdapter.setEnableLoadMore(true)
            if (data.data.isNullOrEmpty()) MultiStateUtils.toEmpty(vb.msv)
            else MultiStateUtils.toContent(vb.msv)
        } else {
            mAdapter.addData(data.data)
            mAdapter.loadMoreComplete()
        }
        if (data.over) mAdapter.loadMoreEnd()
        mSmartRefreshUtils.success()
        currPage++

        // 未读模式加载完成后通知角标更新
        if (mode == Mode.UNREAD) MessageUpdateEvent().post()
    }
}