package per.goweii.wanandroid.feature.book.activity

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.SimpleItemAnimator
import com.google.android.material.appbar.AppBarLayout.OnOffsetChangedListener
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import kotlin.math.abs
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.ActivityBookDetailsBinding
import per.goweii.wanandroid.feature.book.adapter.BookChapterAdapter
import per.goweii.wanandroid.feature.book.viewmodel.BookDetailsUiEvent
import per.goweii.wanandroid.feature.book.viewmodel.BookDetailsViewModel
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.ui.state.MultiStateUtils
import per.goweii.wanandroid.core.router.UrlOpenUtils

/**
 * 教程详情页（Kotlin + MVVM + BRVAH 4 + Room Flow 实时进度同步 + 本地刷新分页）。
 */
class BookDetailsActivity :
    BaseBindingActivity<ActivityBookDetailsBinding>(ActivityBookDetailsBinding::inflate) {

    private val bookId: Int
        get() = intent.getIntExtra(EXTRA_BOOK_ID, -1)

    private val viewModel by viewModels<BookDetailsViewModel> {
        viewModelFactory {
            BookDetailsViewModel(
                bookId = bookId,
                tutorialRepository = appContainer.tutorialRepository,
                readRecordRepository = appContainer.readRecordRepository,
            )
        }
    }

    override fun initView(savedInstanceState: Bundle?) {
        val bookName = intent.getStringExtra(EXTRA_BOOK_NAME).orEmpty()
        val bookAuthor = intent.getStringExtra(EXTRA_BOOK_AUTHOR).orEmpty()
        val bookDesc = intent.getStringExtra(EXTRA_BOOK_DESC).orEmpty()
        val bookCover = intent.getStringExtra(EXTRA_BOOK_COVER).orEmpty()
        val bookLicense = intent.getStringExtra(EXTRA_BOOK_LICENSE).orEmpty()
        val bookLicenseLink = intent.getStringExtra(EXTRA_BOOK_LICENSE_LINK).orEmpty()

        ImageLoader.userIcon(binding.rivBookImg, bookCover)
        EdgeToEdgeUtils.applyTopSpacer(binding.sbv)
        binding.abc.titleView.text = bookName
        binding.tvBookName.text = bookName
        binding.tvBookAuthor.text = bookAuthor
        binding.tvBookDesc.text = bookDesc
        binding.tvBookCopyright.text = bookLicense
        binding.tvBookCopyright.setOnClickListener {
            if (bookLicenseLink.isNotBlank()) {
                UrlOpenUtils.with(bookLicenseLink).open(this)
            }
        }

        binding.rv.layoutManager = LinearLayoutManager(this)
        (binding.rv.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        binding.rv.adapter = BookChapterAdapter { item ->
            UrlOpenUtils.with(item.article).open(this)
        }

        with(binding.srl) {
            setEnableRefresh(false)
            setEnableLoadMore(false)
            setEnableAutoLoadMore(true)
            setEnableLoadMoreWhenContentNotFull(false)
            setEnableFooterFollowWhenNoMoreData(true)
            bindPageRequests(this@BookDetailsActivity) { request ->
                if (request.isRefresh) {
                    viewModel.retry()
                    com.scwang.smart.refresh.layout.ktx.PageResult.Cancelled
                } else {
                    viewModel.loadMoreForPageRequest()
                }
            }
        }

        MultiStateUtils.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }

        binding.abl.addOnOffsetChangedListener(OnOffsetChangedListener { abl, offset ->
            val range = abl.totalScrollRange
            if (range > 0 && abs(offset) == range) {
                binding.abc.titleView.alpha = 1f
                binding.topBar.setBackgroundColor(binding.abc.themeColor(R.attr.colorHeaderBackground))
                binding.llTop.alpha = 1f
            } else {
                binding.abc.titleView.alpha = 0f
                binding.topBar.setBackgroundColor(Color.TRANSPARENT)
                binding.llTop.alpha = if (range > 0) 1f - (abs(offset).toFloat() / range.toFloat()) else 1f
            }
        })
        binding.topBar.addOnLayoutChangeListener { bar, _, _, _, _, _, _, _, _ ->
            binding.ctbl.minimumHeight = bar.height
            binding.ctbl.scrimVisibleHeightTrigger = bar.height
        }
    }

    override fun observeState() {
        val adapter = binding.rv.adapter as BookChapterAdapter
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
                is BookDetailsUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        viewModel.loadInitialIfNeeded()
    }

    companion object {
        private const val EXTRA_BOOK_ID = "book_id"
        private const val EXTRA_BOOK_NAME = "book_name"
        private const val EXTRA_BOOK_AUTHOR = "book_author"
        private const val EXTRA_BOOK_DESC = "book_desc"
        private const val EXTRA_BOOK_COVER = "book_cover"
        private const val EXTRA_BOOK_LICENSE = "book_license"
        private const val EXTRA_BOOK_LICENSE_LINK = "book_license_link"

        @JvmStatic
        fun start(context: Context, book: ChapterModel) {
            context.startActivity(
                Intent(context, BookDetailsActivity::class.java).apply {
                    putExtra(EXTRA_BOOK_ID, book.id)
                    putExtra(EXTRA_BOOK_NAME, book.name)
                    putExtra(EXTRA_BOOK_AUTHOR, book.author)
                    putExtra(EXTRA_BOOK_DESC, book.desc)
                    putExtra(EXTRA_BOOK_COVER, book.cover)
                    putExtra(EXTRA_BOOK_LICENSE, book.lisense)
                    putExtra(EXTRA_BOOK_LICENSE_LINK, book.lisenseLink)
                },
            )
        }
    }
}
