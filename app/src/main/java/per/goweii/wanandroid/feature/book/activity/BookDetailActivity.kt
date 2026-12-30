package per.goweii.wanandroid.feature.book.activity

import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.ui.toast.ToastMaker
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.R
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.ui.base.BaseBindingActivity
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
import com.google.android.material.appbar.AppBarLayout.OnOffsetChangedListener
import androidx.recyclerview.widget.SimpleItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import android.content.Context
import android.graphics.Color
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ConcatAdapter
import com.google.android.material.appbar.AppBarLayout
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlin.math.abs
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.ext.collectWhenStarted
import per.goweii.wanandroid.databinding.ActivityBookDetailBinding
import per.goweii.wanandroid.feature.book.adapter.BookChapterAdapter
import per.goweii.wanandroid.feature.book.adapter.BookDirectoryHeaderAdapter
import per.goweii.wanandroid.feature.book.viewmodel.BookChapterEntry
import per.goweii.wanandroid.feature.book.viewmodel.BookChapterFilter
import per.goweii.wanandroid.feature.book.viewmodel.BookDetailUiEvent
import per.goweii.wanandroid.feature.book.viewmodel.BookDetailUiState
import per.goweii.wanandroid.feature.book.viewmodel.BookDetailViewModel
import per.goweii.wanandroid.ui.state.MultiStateHelper
import per.goweii.wanandroid.ui.state.renderPageState
import per.goweii.wanandroid.ui.util.configurePagedRefresh
import per.goweii.wanandroid.ui.util.setupLinearList
import per.goweii.wanandroid.ui.util.syncLoadMoreState

/**
 * 教程详情页（M3 重构版，对齐 `m3_book/screen.png`）：
 * - 顶部折叠 Hero 进度卡（封面、作者、简介、版权链接、总体进度条与「继续阅读/开始阅读」胶囊）；
 * - 统一圆角目录卡片（「目录章节」+ 节数徽标 + 全部/已学/未读实时筛选 + Room Flow 实时进度同步）；
 * - 完整保留 0-based 正序分页加载与点击章节打开阅读页。
 */
class BookDetailActivity :
    BaseBindingActivity<ActivityBookDetailBinding>(ActivityBookDetailBinding::inflate) {

    private val bookId: Int
        get() = intent.getIntExtra(EXTRA_BOOK_ID, -1)

    private val bookName: String
        get() = intent.getStringExtra(EXTRA_BOOK_NAME).orEmpty()

    private val viewModel by viewModels<BookDetailViewModel> {
        viewModelFactory {
            BookDetailViewModel(
                bookId = bookId,
                tutorialRepository = appContainer.tutorialRepository,
                readRecordRepository = appContainer.readRecordRepository,
            )
        }
    }

    private lateinit var directoryHeaderAdapter: BookDirectoryHeaderAdapter
    private lateinit var chapterAdapter: BookChapterAdapter
    private var latestState: BookDetailUiState = BookDetailUiState()

    override fun initView(savedInstanceState: Bundle?) {
        val bookAuthor = intent.getStringExtra(EXTRA_BOOK_AUTHOR).orEmpty()
        val bookDesc = intent.getStringExtra(EXTRA_BOOK_DESC).orEmpty()
        val bookCover = intent.getStringExtra(EXTRA_BOOK_COVER).orEmpty()
        val bookLicense = intent.getStringExtra(EXTRA_BOOK_LICENSE).orEmpty()
        val bookLicenseLink = intent.getStringExtra(EXTRA_BOOK_LICENSE_LINK).orEmpty()

        binding.btnBack.setOnClickListener { finish() }
        binding.tvToolbarTitle.setText(R.string.book_tutorials)
        viewModel.bindBookTitle(bookName)

        ImageLoader.image(binding.ivBookCover, bookCover)
        binding.tvBookName.text = bookName
        binding.tvBookAuthor.isVisible = bookAuthor.isNotBlank()
        binding.tvBookAuthor.text = bookAuthor
        binding.tvBookDesc.isVisible = bookDesc.isNotBlank()
        binding.tvBookDesc.text = bookDesc
        binding.tvBookCopyright.isVisible = bookLicense.isNotBlank()
        binding.tvBookCopyright.text = bookLicense
        binding.tvBookCopyright.setOnClickListener {
            if (bookLicenseLink.isNotBlank()) {
                UrlOpener.with(bookLicenseLink).forceWeb().open(this)
            }
        }

        binding.btnContinueRead.setOnClickListener {
            val target = latestState.lastReadEntry
                ?: latestState.items.firstOrNull()?.let { BookChapterEntry(chapterNumber = 1, item = it) }
                ?: return@setOnClickListener
            openChapter(target)
        }

        directoryHeaderAdapter = BookDirectoryHeaderAdapter(onSelectFilter = viewModel::selectFilter)
        chapterAdapter = BookChapterAdapter(onChapterClick = ::openChapter)

        binding.rv.setupLinearList(
            ConcatAdapter(directoryHeaderAdapter, chapterAdapter),
            applyBottomInsets = true,
        )

        binding.srl.configurePagedRefresh(
            owner = this,
            onRefresh = { PageResult.Cancelled },
            onLoadMore = viewModel::loadMoreForPageRequest,
        )
        binding.srl.setEnableRefresh(false)

        MultiStateHelper.setEmptyAndErrorClick(binding.msv) {
            viewModel.retry()
        }

        binding.abl.addOnOffsetChangedListener(
            AppBarLayout.OnOffsetChangedListener { abl, verticalOffset ->
                val range = abl.totalScrollRange
                val collapsed = range > 0 && abs(verticalOffset) >= (range * 0.72f)
                val targetTitle = if (collapsed && bookName.isNotBlank()) {
                    bookName
                } else {
                    getString(R.string.book_tutorials)
                }
                if (binding.tvToolbarTitle.text != targetTitle) {
                    binding.tvToolbarTitle.text = targetTitle
                }
            },
        )
    }

    override fun observeState() {
        collectWhenStarted(viewModel.uiState) { state ->
            latestState = state
            renderHeroProgress(state)

            val entries = state.filteredEntries
            val hasItems = state.items.isNotEmpty()
            directoryHeaderAdapter.submitHeader(
                show = hasItems,
                newState = BookDirectoryHeaderAdapter.HeaderState(
                    totalCount = state.knownTotalCount,
                    hasMore = state.hasMore && !state.hasKnownTotal,
                    learnedCount = state.learnedCount,
                    unreadCount = state.unreadCount,
                    filter = state.filter,
                    filteredEmpty = hasItems && entries.isEmpty(),
                ),
            )
            chapterAdapter.submitList(entries)

            val canLoadMore = hasItems && state.filter == BookChapterFilter.ALL
            binding.srl.syncLoadMoreState(
                hasItems = canLoadMore,
                hasMore = state.hasMore,
            )
            binding.msv.renderPageState(state.viewState)
        }
        collectWhenStarted(viewModel.uiEvents) { event ->
            when (event) {
                is BookDetailUiEvent.Error -> ToastMaker.showShort(event.message)
            }
        }
    }

    override fun loadData() {
        viewModel.loadInitialIfNeeded()
    }

    private fun renderHeroProgress(state: BookDetailUiState) {
        val total = state.knownTotalCount
        val percent = state.overallProgressPercent
        binding.pbBookProgress.progress = percent

        if (total <= 0) {
            binding.tvBookProgressSummary.isVisible = false
            binding.btnContinueRead.isEnabled = false
            binding.btnContinueRead.alpha = 0.55f
            binding.btnContinueRead.setText(R.string.book_start_read)
            return
        }

        binding.tvBookProgressSummary.isVisible = true
        binding.btnContinueRead.isEnabled = true
        binding.btnContinueRead.alpha = 1f

        val lastRead = state.lastReadEntry
        binding.tvBookProgressSummary.text = if (lastRead != null) {
            getString(R.string.book_summary_last_read_fmt, total, lastRead.chapterNumber)
        } else {
            getString(R.string.book_summary_learned_fmt, total, state.learnedCount)
        }

        binding.btnContinueRead.text = when {
            percent > 0 -> getString(R.string.book_continue_read_fmt, percent)
            lastRead != null -> getString(R.string.book_continue_read)
            else -> getString(R.string.book_start_read)
        }
    }

    private fun openChapter(entry: BookChapterEntry) {
        viewModel.recordChapterOpen(bookName, entry)
        UrlOpener.with(entry.item.article).open(this)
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
                Intent(context, BookDetailActivity::class.java).apply {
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
