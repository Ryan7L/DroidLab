package per.goweii.wanandroid.feature.mine.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import androidx.viewpager.widget.ViewPager
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentMessageReadedBinding
import per.goweii.wanandroid.feature.mine.adapter.MessageReadedAdapter
import per.goweii.wanandroid.feature.mine.viewmodel.MessageListUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.MessageListViewModel
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.core.router.UrlOpenUtils

/**
 * 历史站内消息 Fragment（Kotlin + MVVM + BRVAH 4 + 侧滑删除 + 本地刷新分页）。
 */
class MessageReadedFragment :
    BaseBindingFragment<FragmentMessageReadedBinding>(FragmentMessageReadedBinding::inflate) {

    private val viewModel by viewModels<MessageListViewModel> {
        viewModelFactory {
            MessageListViewModel(
                unreadOnly = false,
                messageRepository = appContainer.messageRepository,
            )
        }
    }

    private var pageVisible: Boolean = false
    private var parentPager: ViewPager? = null
    private var pagerListener: ViewPager.OnPageChangeListener? = null

    override fun initView(savedInstanceState: Bundle?) {
        with(binding.srl) {
            setEnablePureScrollMode(false)
            setEnableRefresh(true)
            setEnableLoadMore(false)
            setEnableAutoLoadMore(true)
            setEnableLoadMoreWhenContentNotFull(false)
            setEnableFooterFollowWhenNoMoreData(true)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            bindPageRequests(viewLifecycleOwner) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    viewModel.loadMoreForPageRequest()
                }
            }
        }

        val readedAdapter = MessageReadedAdapter(
            onItemClick = { item ->
                UrlOpenUtils.with(item.buildTargetLink()).open(requireContext())
            },
            onDelete = { item ->
                viewModel.deleteMessage(item)
            },
        )
        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = readedAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }

        val vp = binding.root.parent as? ViewPager
        if (vp != null) {
            val listener = object : ViewPager.SimpleOnPageChangeListener() {
                override fun onPageScrollStateChanged(state: Int) {
                    if (state != ViewPager.SCROLL_STATE_IDLE) {
                        readedAdapter.closeAll(null)
                    }
                }
            }
            parentPager = vp
            pagerListener = listener
            vp.addOnPageChangeListener(listener)
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as MessageReadedAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitList(state.items)
            val hasItems = state.items.isNotEmpty()
            binding.srl.setEnableLoadMore(hasItems)
            if (binding.srl.currentSnapshot().isFullyIdle) {
                binding.srl.setNoMoreData(hasItems && !state.hasMore)
            }
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is MessageListUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        if (pageVisible) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        pageVisible = menuVisible
        if (menuVisible && view != null) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun onDestroyView() {
        pagerListener?.let { parentPager?.removeOnPageChangeListener(it) }
        pagerListener = null
        parentPager = null
        binding.rv.adapter = null
        super.onDestroyView()
    }

    companion object {
        @JvmStatic
        fun create(): MessageReadedFragment = MessageReadedFragment()
    }
}
