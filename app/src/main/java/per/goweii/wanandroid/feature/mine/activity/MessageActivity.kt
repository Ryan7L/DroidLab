package per.goweii.wanandroid.feature.mine.activity

import per.goweii.wanandroid.ui.adapter.FixedFragmentPagerAdapter
import android.content.Context
import android.view.View
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.Config
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.ext.configureStandard
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.databinding.ActivityMessageBinding
import per.goweii.wanandroid.databinding.PageRefreshListBinding
import per.goweii.wanandroid.feature.mine.adapter.ReadMessageAdapter
import per.goweii.wanandroid.feature.mine.adapter.UnreadMessageAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.MessageListUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.MessageListUiState
import per.goweii.wanandroid.feature.mine.viewmodel.MessageListViewModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.ui.motion.SegmentMotion
import per.goweii.wanandroid.ui.motion.TwoPageMotion
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.ui.util.ScrollTopHelper
import per.goweii.wanandroid.ui.util.configurePagedRefresh
import per.goweii.wanandroid.ui.util.setupLinearList
import per.goweii.wanandroid.ui.util.syncLoadMoreState

/**
 * 消息中心页（纯 Activity + ViewPager2 视图分页：零 Fragment，保留左右跟手横滑、胶囊实时联动、动态 `新消息 (N)` 计数与历史消息侧滑删除）。
 */
class MessageActivity :
    BaseBindingActivity<ActivityMessageBinding>(ActivityMessageBinding::inflate) {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    private val unreadViewModel: MessageListViewModel by lazy {
        ViewModelProvider(
            this,
            viewModelFactory {
                MessageListViewModel(
                    unreadOnly = true,
                    messageRepository = appContainer.messageRepository,
                )
            },
        )[KEY_UNREAD_VM, MessageListViewModel::class.java]
    }

    private val readedViewModel: MessageListViewModel by lazy {
        ViewModelProvider(
            this,
            viewModelFactory {
                MessageListViewModel(
                    unreadOnly = false,
                    messageRepository = appContainer.messageRepository,
                )
            },
        )[KEY_READED_VM, MessageListViewModel::class.java]
    }

    private lateinit var segmentMotion: SegmentMotion
    private lateinit var unreadAdapter: UnreadMessageAdapter
    private lateinit var readedAdapter: ReadMessageAdapter

    private var unreadPageBinding: PageRefreshListBinding? = null
    private var readedPageBinding: PageRefreshListBinding? = null
    private val motion by lazy { UiMotion(this) }
    private var pageChangeCallback: ViewPager2.OnPageChangeCallback? = null
    private var lastTabClickTime: Long = 0L

    override fun initView(savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }

        segmentMotion = SegmentMotion(
            indicator = binding.vSegIndicator,
            first = binding.tvTabUnread,
            second = binding.tvTabReaded,
        )

        unreadAdapter = UnreadMessageAdapter { item ->
            UrlOpener.with(item.buildTargetLink()).open(this)
        }
        readedAdapter = ReadMessageAdapter(
            onItemClick = { item ->
                UrlOpener.with(item.buildTargetLink()).open(this)
            },
            onDelete = { item ->
                readedViewModel.deleteMessage(item)
            },
        )

        binding.vp.configureStandard()
        binding.vp.offscreenPageLimit = 1
        binding.vp.adapter = object : RecyclerView.Adapter<ViewBindingViewHolder<PageRefreshListBinding>>() {
            override fun getItemCount(): Int = 2
            override fun getItemViewType(position: Int): Int = position

            override fun onCreateViewHolder(
                parent: ViewGroup,
                viewType: Int,
            ): ViewBindingViewHolder<PageRefreshListBinding> {
                val pageBinding = PageRefreshListBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false,
                )
                setupMessagePage(pageBinding, isUnread = viewType == TAB_UNREAD)
                if (viewType == TAB_UNREAD) {
                    unreadPageBinding = pageBinding
                    renderPageState(pageBinding, unreadViewModel.uiState.value)
                } else {
                    readedPageBinding = pageBinding
                    renderPageState(pageBinding, readedViewModel.uiState.value)
                }
                return ViewBindingViewHolder(pageBinding)
            }

            override fun onBindViewHolder(
                holder: ViewBindingViewHolder<PageRefreshListBinding>,
                position: Int,
            ) = Unit
        }

        val callback = TwoPageMotion(
            pager = binding.vp,
            render = segmentMotion::render,
            onMoving = { readedAdapter.closeAll() },
            onSelected = { position ->
                if (position == TAB_READED) {
                    readedViewModel.loadInitialIfNeeded()
                } else {
                    unreadViewModel.loadInitialIfNeeded()
                }
            },
        )
        pageChangeCallback = callback
        binding.vp.registerOnPageChangeCallback(callback)
        binding.vSegIndicator.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (binding.vp.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
                segmentMotion.render(binding.vp.currentItem.toFloat())
            }
        }
        binding.tvTabUnread.setOnClickListener { onTabClicked(TAB_UNREAD) }
        binding.tvTabReaded.setOnClickListener { onTabClicked(TAB_READED) }
    }

    override fun observeState() {
        collectWhenStarted(unreadViewModel.uiState) { state ->
            if (state.hasLoadedOnce) {
                updateUnreadCount(state.totalCount)
            }
            unreadAdapter.submitList(state.items)
            unreadPageBinding?.let { renderPageState(it, state) }
        }
        collectWhenStarted(readedViewModel.uiState) { state ->
            readedAdapter.submitList(state.items)
            readedPageBinding?.let { renderPageState(it, state) }
        }
        collectWhenStarted(unreadViewModel.uiEvents) { event ->
            when (event) {
                is MessageListUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
        collectWhenStarted(readedViewModel.uiEvents) { event ->
            when (event) {
                is MessageListUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        unreadViewModel.loadInitialIfNeeded()
    }

    override fun onDestroy() {
        pageChangeCallback?.let { binding.vp.unregisterOnPageChangeCallback(it) }
        pageChangeCallback = null
        unreadPageBinding?.rv?.adapter = null
        readedPageBinding?.rv?.adapter = null
        unreadPageBinding = null
        readedPageBinding = null
        super.onDestroy()
    }

    private fun setupMessagePage(pageBinding: PageRefreshListBinding, isUnread: Boolean) {
        val vm = if (isUnread) unreadViewModel else readedViewModel
        pageBinding.srl.configurePagedRefresh(
            owner = this,
            onRefresh = vm::refreshForPageRequest,
            onLoadMore = vm::loadMoreForPageRequest,
        )
        pageBinding.rv.setupLinearList(if (isUnread) unreadAdapter else readedAdapter)
        MultiStateHelper.setEmptyAndErrorClick(pageBinding.msv) { vm.retry() }
    }

    private fun renderPageState(pageBinding: PageRefreshListBinding, state: MessageListUiState) {
        pageBinding.srl.syncLoadMoreState(
            hasItems = state.items.isNotEmpty(),
            hasMore = state.hasMore,
        )
        pageBinding.msv.renderPageState(state.viewState)
    }

    private fun onTabClicked(targetTab: Int) {
        if (binding.vp.currentItem == targetTab) {
            val now = System.currentTimeMillis()
            if (now - lastTabClickTime <= Config.SCROLL_TOP_DOUBLE_CLICK_DELAY) {
                val rv = if (targetTab == TAB_UNREAD) unreadPageBinding?.rv else readedPageBinding?.rv
                rv?.let(ScrollTopHelper::smoothScrollTop)
            }
            lastTabClickTime = now
            return
        }
        lastTabClickTime = 0L
        binding.vp.setCurrentItem(targetTab, motion.enabled)
    }

    private fun updateUnreadCount(count: Int) {
        binding.tvTabUnread.text = if (count > 0) {
            getString(R.string.msg_tab_unread_fmt, count)
        } else {
            getString(R.string.new_messages)
        }
    }

    companion object {
        private const val KEY_UNREAD_VM = "message_list_unread"
        private const val KEY_READED_VM = "message_list_readed"
        private const val TAB_UNREAD = 0
        private const val TAB_READED = 1

        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, MessageActivity::class.java))
        }
    }
}
