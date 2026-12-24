package per.goweii.wanandroid.feature.book.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.databinding.FragmentBookBinding
import per.goweii.wanandroid.feature.book.activity.BookDetailsActivity
import per.goweii.wanandroid.feature.book.adapter.BookAdapter
import per.goweii.wanandroid.feature.book.viewmodel.BookUiEvent
import per.goweii.wanandroid.feature.book.viewmodel.BookViewModel
import per.goweii.wanandroid.ui.state.MultiStateUtils

/**
 * 教程列表页（首页二楼，Kotlin + MVVM + BRVAH 4，完整保留上拉关闭二楼手势与封面网格样式）。
 */
class BookFragment :
    BaseBindingFragment<FragmentBookBinding>(FragmentBookBinding::inflate) {

    private val viewModel by viewModels<BookViewModel> {
        viewModelFactory { BookViewModel(appContainer.tutorialRepository) }
    }

    override fun initView(savedInstanceState: Bundle?) {
        with(binding.srl) {
            setEnableAutoLoadMore(false)
            setEnableOverScrollBounce(true)
            setEnableRefresh(false)
            setEnableLoadMore(false)
            setEnablePureScrollMode(true)
            setEnableNestedScroll(true)
            setEnableOverScrollDrag(true)
            setOnMultiListener(object : SimpleMultiListener() {
                override fun onFooterMoving(
                    footer: RefreshFooter,
                    isDragging: Boolean,
                    percent: Float,
                    offset: Int,
                    footerHeight: Int,
                    maxDragHeight: Int,
                ) {
                    if (getState() != RefreshState.PullUpCanceled && isDragging && percent > 1.2f) {
                        closeHeaderOrFooter()
                        AppEventBus.tryPost(AppEvent.CloseSecondFloor)
                    }
                }
            })
        }

        binding.rv.layoutManager = GridLayoutManager(requireContext(), 3)
        binding.rv.adapter = BookAdapter { book ->
            BookDetailsActivity.start(requireContext(), book)
        }
        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as BookAdapter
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
                is BookUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        if (!isHidden) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && view != null) {
            viewModel.loadInitialIfNeeded()
        }
    }

    override fun onDestroyView() {
        binding.rv.adapter = null
        super.onDestroyView()
    }
}
