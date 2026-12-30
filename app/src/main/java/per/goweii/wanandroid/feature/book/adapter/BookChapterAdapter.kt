package per.goweii.wanandroid.feature.book.adapter

import per.goweii.wanandroid.feature.book.viewmodel.BookChapterItem
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import android.view.View
import android.content.Context
import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.ItemBookChapterBinding
import per.goweii.wanandroid.feature.book.viewmodel.BookChapterEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object BookChapterEntryDiffCallback : DiffUtil.ItemCallback<BookChapterEntry>() {
    override fun areItemsTheSame(oldItem: BookChapterEntry, newItem: BookChapterEntry): Boolean =
        oldItem.item.article.id == newItem.item.article.id

    override fun areContentsTheSame(oldItem: BookChapterEntry, newItem: BookChapterEntry): Boolean =
        oldItem == newItem
}

/**
 * 教程章节列表适配器（M3 分组卡片风格，对齐 `m3_book/screen.png`）：
 * 左侧序号方徽 + 章节标题 + 阅读状态/时间行 + M3 圆角细进度条 + 右侧完成对勾/箭头。
 */
class BookChapterAdapter(
    private val onChapterClick: (BookChapterEntry) -> Unit,
) : BaseQuickAdapter<BookChapterEntry, ViewBindingViewHolder<ItemBookChapterBinding>>(BookChapterEntryDiffCallback) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemBookChapterBinding> =
        ViewBindingViewHolder(
            ItemBookChapterBinding.inflate(LayoutInflater.from(context), parent, false),
        )

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemBookChapterBinding>,
        position: Int,
        item: BookChapterEntry?,
    ) {
        item ?: return
        val binding = holder.binding
        val chapter = item.item
        val isLast = position == itemCount - 1

        binding.llItemRoot.setBackgroundResource(
            if (isLast) R.drawable.bg_group_card_bottom else R.drawable.bg_group_card_mid,
        )
        binding.vDivider.isVisible = !isLast

        val colorPrimary = binding.root.themeColor(androidx.appcompat.R.attr.colorPrimary)
        val colorOnPrimaryContainer = binding.root.themeColor(
            com.google.android.material.R.attr.colorOnPrimaryContainer,
        )
        val colorOnSurfaceVariant = binding.root.themeColor(
            com.google.android.material.R.attr.colorOnSurfaceVariant,
        )

        binding.tvIndex.text = item.chapterNumber.toString()
        val hasProgress = chapter.lastReadTime > 0L
        binding.tvIndex.setBackgroundResource(
            if (hasProgress) R.drawable.bg_primary_container_10 else R.drawable.bg_book_chapter_index_idle,
        )
        binding.tvIndex.setTextColor(if (hasProgress) colorOnPrimaryContainer else colorOnSurfaceVariant)

        binding.tvTitle.text = chapter.article.title

        when {
            chapter.isLearned -> {
                binding.tvState.setText(R.string.book_chapter_status_learned)
                binding.tvState.setTextColor(colorOnSurfaceVariant)
                binding.tvState.setTypeface(binding.tvState.typeface, Typeface.NORMAL)
                binding.tvTime.text = dateFormat.format(Date(chapter.lastReadTime))
                binding.pbPercent.progress = PROGRESS_MAX
                binding.ivStatus.setImageResource(R.drawable.ic_check)
                binding.ivStatus.imageTintList = ColorStateList.valueOf(colorPrimary)
            }

            chapter.isInProgress -> {
                val percentInt = (chapter.readPercent * 100).toInt().coerceIn(1, 99)
                binding.tvState.text = context.getString(R.string.book_chapter_status_progress_fmt, percentInt)
                binding.tvState.setTextColor(colorPrimary)
                binding.tvState.setTypeface(binding.tvState.typeface, Typeface.BOLD)
                binding.tvTime.text = dateFormat.format(Date(chapter.lastReadTime))
                binding.pbPercent.progress = (chapter.readPercent * PROGRESS_MAX).toInt().coerceIn(0, PROGRESS_MAX)
                binding.ivStatus.setImageResource(R.drawable.ic_chevron_right)
                binding.ivStatus.imageTintList = ColorStateList.valueOf(colorPrimary)
            }

            else -> {
                binding.tvState.setText(R.string.book_chapter_status_unread)
                binding.tvState.setTextColor(colorOnSurfaceVariant)
                binding.tvState.setTypeface(binding.tvState.typeface, Typeface.NORMAL)
                binding.tvTime.setText(R.string.book_chapter_not_started)
                binding.pbPercent.progress = 0
                binding.ivStatus.setImageResource(R.drawable.ic_chevron_right)
                binding.ivStatus.imageTintList = ColorStateList.valueOf(colorOnSurfaceVariant)
            }
        }

        holder.itemView.setOnClickListener { onChapterClick(item) }
    }

    private companion object {
        const val PROGRESS_MAX = 10000
    }
}
