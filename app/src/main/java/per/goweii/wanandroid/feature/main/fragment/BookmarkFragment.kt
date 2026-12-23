package per.goweii.wanandroid.feature.main.fragment

import android.os.Bundle
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import per.goweii.refactory.base.BaseBindingFragment
import per.goweii.refactory.di.appContainer
import per.goweii.refactory.di.viewModelFactory
import per.goweii.refactory.event.AppEvent
import per.goweii.refactory.event.AppEventBus
import per.goweii.refactory.ext.collectWhenStarted
import per.goweii.refactory.ui.state.PageViewState
import per.goweii.wanandroid.databinding.FragmentBookmarkBinding
import per.goweii.wanandroid.feature.main.adapter.BookmarkAdapter
import per.goweii.wanandroid.feature.main.viewmodel.BookmarkViewModel
import per.goweii.wanandroid.utils.MultiStateUtils
import per.goweii.wanandroid.utils.UrlOpenUtils

/**
 * 书签（稍后阅读）Fragment：Room `Flow` 实时驱动 + BRVAH 4，保留上拉关闭二楼手势。
 */
class BookmarkFragment :
    BaseBindingFragment<FragmentBookmarkBinding>(FragmentBookmarkBinding::inflate) {

    private val viewModel by viewModels<BookmarkViewModel> {
        viewModelFactory { BookmarkViewModel(appContainer.readLaterRepository) }
    }

    override fun initView(savedInstanceState: Bundle?) {
        with(binding.srl) {
            setEnableRefresh(false)
            setEnableLoadMore(false)
            setEnablePureScrollMode(true)
            setEnableOverScrollBounce(true)
            setEnableOverScrollDrag(true)
            setEnableNestedScroll(true)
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

        binding.rv.layoutManager = LinearLayoutManager(requireContext())
        binding.rv.adapter = BookmarkAdapter { item ->
            UrlOpenUtils.with(item.link).open(requireContext())
        }

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as BookmarkAdapter
        collectWhenStarted(viewModel.uiState) { state ->
            adapter.submitList(state.items)
            when (state.viewState) {
                PageViewState.CONTENT -> MultiStateUtils.toContent(binding.msv)
                PageViewState.LOADING -> MultiStateUtils.toLoading(binding.msv)
                PageViewState.ERROR -> MultiStateUtils.toError(binding.msv, force = true)
                PageViewState.EMPTY -> MultiStateUtils.toEmpty(binding.msv, force = true)
            }
        }
    }
}
