package per.goweii.wanandroid.feature.mine.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import androidx.viewpager.widget.ViewPager
import com.scwang.smart.refresh.layout.ktx.PageResult
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import per.goweii.wanandroid.base.BaseBindingFragment
import per.goweii.wanandroid.di.appContainer
import per.goweii.wanandroid.di.viewModelFactory
import per.goweii.wanandroid.ext.collectWhenStarted
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.CopyUtils
import per.goweii.wanandroid.core.util.IntentUtils
import per.goweii.wanandroid.databinding.FragmentCollectionLinkBinding
import per.goweii.wanandroid.feature.mine.adapter.CollectionLinkAdapter
import per.goweii.wanandroid.feature.mine.dialog.EditCollectLinkDialog
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionLinkUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.CollectionLinkViewModel
import per.goweii.wanandroid.utils.MultiStateUtils
import per.goweii.wanandroid.utils.RvScrollTopUtils
import per.goweii.wanandroid.utils.UrlOpenUtils

/**
 * 我的收藏-网址列表 Fragment（Kotlin + MVVM + BRVAH 4 + 本地刷新）。
 */
class CollectionLinkFragment :
    BaseBindingFragment<FragmentCollectionLinkBinding>(FragmentCollectionLinkBinding::inflate),
    RvScrollTopUtils.ScrollTop {

    private val viewModel by viewModels<CollectionLinkViewModel> {
        viewModelFactory { CollectionLinkViewModel(appContainer.collectionRepository) }
    }

    private var pageVisible: Boolean = false
    private var parentPager: ViewPager? = null
    private var pagerListener: ViewPager.OnPageChangeListener? = null

    override fun initView(savedInstanceState: Bundle?) {
        with(binding.srl) {
            setEnablePureScrollMode(false)
            setEnableRefresh(true)
            setEnableLoadMore(false)
            setEnableAutoLoadMore(false)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
            bindPageRequests(viewLifecycleOwner) { request ->
                if (request.isRefresh) {
                    viewModel.refreshForPageRequest()
                } else {
                    PageResult.Cancelled
                }
            }
        }

        val linkAdapter = CollectionLinkAdapter(
            onOpenDetail = { item ->
                UrlOpenUtils.with(item.link)
                    .collectId(item.id)
                    .title(item.name)
                    .collected(true)
                    .open(requireContext())
            },
            onCopyLink = { item ->
                CopyUtils.copyText(item.link)
                ToastMaker.showShort(getString(R.string.copied))
            },
            onOpenBrowser = { item ->
                if (item.link.isBlank()) {
                    ToastMaker.showShort(getString(R.string.the_link_is_empty))
                } else {
                    IntentUtils.openBrowser(requireContext(), item.link)
                }
            },
            onEdit = { item ->
                EditCollectLinkDialog.show(requireContext(), item) { name, link ->
                    viewModel.updateWebsite(id = item.id, name = name, link = link)
                }
            },
            onDelete = { item ->
                viewModel.deleteWebsite(id = item.id)
            },
        )
        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = linkAdapter

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }

        val vp = binding.root.parent as? ViewPager
        if (vp != null) {
            val listener = object : ViewPager.SimpleOnPageChangeListener() {
                override fun onPageScrollStateChanged(state: Int) {
                    if (state != ViewPager.SCROLL_STATE_IDLE) {
                        linkAdapter.closeAll(null)
                    }
                }
            }
            parentPager = vp
            pagerListener = listener
            vp.addOnPageChangeListener(listener)
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as CollectionLinkAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitList(state.items)
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is CollectionLinkUiEvent.Error -> ToastMaker.showShort(event.message)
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

    override fun scrollTop() {
        if (view != null) {
            RvScrollTopUtils.smoothScrollTop(binding.rv)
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
        fun create(): CollectionLinkFragment = CollectionLinkFragment()
    }
}
