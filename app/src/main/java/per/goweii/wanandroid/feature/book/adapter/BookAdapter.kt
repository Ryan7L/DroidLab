package per.goweii.wanandroid.feature.book.adapter

import per.goweii.wanandroid.core.image.ImageLoader
import android.content.Context
import per.goweii.wanandroid.databinding.ItemBookBinding
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.data.repository.TutorialRecentProgress
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.feature.book.viewmodel.BookUiState
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder

/**
 * 二楼书架网格卡片展示模型（封装封面元数据与本地实时阅读进度）。
 */
data class BookCardItem(
    val book: ChapterModel,
    val progress: TutorialRecentProgress? = null,
)

internal object BookCardDiffCallback : DiffUtil.ItemCallback<BookCardItem>() {
    override fun areItemsTheSame(oldItem: BookCardItem, newItem: BookCardItem): Boolean =
        oldItem.book.id == newItem.book.id

    override fun areContentsTheSame(oldItem: BookCardItem, newItem: BookCardItem): Boolean =
        oldItem == newItem
}

/**
 * 二楼教程书架 2 列封面卡片适配器（对齐 `M3_BookShelf` 设计：封面 + 书名 + 阅读进度与进度条）。
 */
class BookAdapter(
    private val onBookClick: (ChapterModel) -> Unit,
) : BaseQuickAdapter<BookCardItem, ViewBindingViewHolder<ItemBookBinding>>(BookCardDiffCallback) {

    fun submitBooks(
        books: List<ChapterModel>,
        progressByBookId: Map<Int, TutorialRecentProgress>,
    ) {
        submitList(
            books.map { book ->
                BookCardItem(
                    book = book,
                    progress = progressByBookId[book.id],
                )
            },
        )
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemBookBinding> =
        ViewBindingViewHolder(ItemBookBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemBookBinding>,
        position: Int,
        item: BookCardItem?,
    ) {
        item ?: return
        val binding = holder.binding
        val book = item.book
        val progress = item.progress

        ImageLoader.image(binding.pivImg, book.cover)
        binding.tvBookName.text = book.name

        when {
            BookUiState.isBookDone(progress) -> {
                binding.tvProgressLabel.setText(R.string.book_shelf_done)
                binding.tvProgressPct.text = context.getString(R.string.book_shelf_percent_fmt, 100)
                binding.lpiProgress.progress = 100
            }

            BookUiState.isBookReading(progress) && progress != null -> {
                val pct = resolveDisplayPercent(progress)
                binding.tvProgressLabel.text = context.getString(
                    R.string.book_shelf_read_to_fmt,
                    progress.chapterIndex.coerceAtLeast(1),
                )
                binding.tvProgressPct.text = context.getString(R.string.book_shelf_percent_fmt, pct)
                binding.lpiProgress.progress = pct
            }

            else -> {
                binding.tvProgressLabel.text = book.author.ifBlank {
                    context.getString(R.string.book_tutorials)
                }
                binding.tvProgressPct.setText(R.string.book_chapter_not_started)
                binding.lpiProgress.progress = 0
            }
        }

        holder.itemView.setOnClickListener { onBookClick(book) }
    }

    private fun resolveDisplayPercent(progress: TutorialRecentProgress): Int {
        if (progress.overallPercent > 0) return progress.overallPercent.coerceIn(1, 99)
        if (progress.totalChapters > 0 && progress.learnedChapters > 0) {
            return ((progress.learnedChapters * 100f) / progress.totalChapters).toInt().coerceIn(1, 99)
        }
        return if (progress.chapterIndex > 0) 1 else 0
    }
}
