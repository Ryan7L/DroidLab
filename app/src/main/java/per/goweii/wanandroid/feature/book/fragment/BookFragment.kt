package per.goweii.wanandroid.feature.book.fragment

import android.graphics.Typeface
import android.os.Bundle
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.scwang.smart.refresh.layout.api.RefreshFooter
import com.scwang.smart.refresh.layout.constant.RefreshState
import com.scwang.smart.refresh.layout.simple.SimpleMultiListener
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.FragmentBookBinding
import per.goweii.wanandroid.feature.book.activity.BookDetailActivity
import per.goweii.wanandroid.feature.book.adapter.BookAdapter
import per.goweii.wanandroid.feature.book.viewmodel.BookShelfFilter
import per.goweii.wanandroid.feature.book.viewmodel.BookUiEvent
import per.goweii.wanandroid.feature.book.viewmodel.BookViewModel
import per.goweii.wanandroid.ui.base.BaseBindingFragment
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.toast.ToastMaker

/**
 * 教程书架页（首页二楼，对齐 `M3_BookShelf` 设计）：
 * - `?attr/colorSurface` M3 表面背景 + 顶栏「教程书架」与「二楼精选 · N 本」胶囊；
 * - 顶部「全部 / 在读 / 已读完」实时阅读状态筛选；
 * - 2 列封面进度网格卡 + 底部固定「上滑或点击左上角返回首页」提示条 + 上拉关闭二楼手势。
 */
class BookFragment :
    BaseBindingFragment<FragmentBookBinding>(FragmentBookBinding::inflate) {
    
    private val viewModel by viewModels<BookViewModel> {
        viewModelFactory { BookViewModel(appContainer.tutorialRepository) }
    }
    
    private var bookAdapter: BookAdapter? = null
    private var hasRenderedBooks = false
    private var lastFilter: BookShelfFilter = BookShelfFilter.ALL
    
    override fun initView(savedInstanceState: Bundle?) {
        val closeSecondFloor = { AppEventBus.tryPost(AppEvent.CloseSecondFloor); Unit }
        binding.btnClose.setOnClickListener { closeSecondFloor() }
        binding.llFloorHint.setOnClickListener { closeSecondFloor() }
        binding.chipAll.setOnClickListener { viewModel.selectFilter(BookShelfFilter.ALL) }
        binding.chipReading.setOnClickListener { viewModel.selectFilter(BookShelfFilter.READING) }
        binding.chipDone.setOnClickListener { viewModel.selectFilter(BookShelfFilter.DONE) }
        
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
        
        val books = BookAdapter { book ->
            BookDetailActivity.start(requireContext(), book)
        }
        bookAdapter = books
        binding.rv.layoutManager = GridLayoutManager(requireContext(), SPAN_COUNT)
        binding.rv.adapter = books
        
        MultiStateHelper.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }
    }
    
    override fun observeState() {
        val books = bookAdapter ?: return
        
        collectWhenStarted(viewModel.uiState) { state ->
            val hasBooks = state.items.isNotEmpty()
            binding.tvFloorBadge.isVisible = hasBooks
            binding.llBookFilter.isVisible = hasBooks
            if (hasBooks) {
                binding.tvFloorBadge.text =
                    getString(R.string.book_floor_badge_fmt, state.items.size)
                binding.chipAll.text =
                    getString(R.string.book_shelf_filter_all_fmt, state.items.size)
                binding.chipReading.text =
                    getString(R.string.book_shelf_filter_reading_fmt, state.readingCount)
                binding.chipDone.text =
                    getString(R.string.book_shelf_filter_done_fmt, state.doneCount)
                styleFilterChip(binding.chipAll, state.filter == BookShelfFilter.ALL)
                styleFilterChip(binding.chipReading, state.filter == BookShelfFilter.READING)
                styleFilterChip(binding.chipDone, state.filter == BookShelfFilter.DONE)
            }
            
            val displayed = state.filteredItems
            val shouldResetToTop =
                (!hasRenderedBooks && displayed.isNotEmpty()) || lastFilter != state.filter
            lastFilter = state.filter
            if (displayed.isNotEmpty()) {
                hasRenderedBooks = true
            }
            
            books.submitBooks(displayed, state.progressByBookId)
            if (shouldResetToTop) {
                binding.rv.post {
                    if (view != null) {
                        binding.rv.scrollToPosition(0)
                    }
                }
            }
            
            val showFilterEmpty = hasBooks && displayed.isEmpty()
            binding.tvFilterEmpty.isVisible = showFilterEmpty
            if (showFilterEmpty) {
                binding.tvFilterEmpty.setText(
                    when (state.filter) {
                        BookShelfFilter.READING -> R.string.book_shelf_empty_reading
                        BookShelfFilter.DONE -> R.string.book_shelf_empty_done
                        BookShelfFilter.ALL -> R.string.nothing
                    },
                )
            }
            binding.msv.renderPageState(state.viewState)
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
    
    override fun onResume() {
        super.onResume()
        if (!isHidden) {
            viewModel.refreshProgress()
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
        bookAdapter = null
        hasRenderedBooks = false
        super.onDestroyView()
    }
    
    private fun styleFilterChip(chip: TextView, active: Boolean) {
        chip.setBackgroundResource(
            if (active) R.drawable.bg_pill_primary else R.drawable.bg_filter_chip_normal,
        )
        chip.setTextColor(
            chip.themeColor(
                if (active) {
                    com.google.android.material.R.attr.colorOnPrimary
                } else {
                    com.google.android.material.R.attr.colorOnSurfaceVariant
                },
            ),
        )
        chip.setTypeface(chip.typeface, if (active) Typeface.BOLD else Typeface.NORMAL)
    }
    
    private companion object {
        const val SPAN_COUNT = 2
    }
}
