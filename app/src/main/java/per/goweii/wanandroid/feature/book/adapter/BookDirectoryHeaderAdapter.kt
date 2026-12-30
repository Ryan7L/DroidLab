package per.goweii.wanandroid.feature.book.adapter

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.ItemBookDirectoryHeaderBinding
import per.goweii.wanandroid.feature.book.viewmodel.BookChapterFilter

/**
 * 书籍详情目录卡片头部（单条适配器，配合 `ConcatAdapter` 与 [BookChapterAdapter] 组成无缝一体化 M3 分组卡片）：
 * 展示「目录章节」标题、总节数胶囊与「全部 / 已学 / 未读」筛选胶囊。
 */
class BookDirectoryHeaderAdapter(
    private val onSelectFilter: (BookChapterFilter) -> Unit,
) : RecyclerView.Adapter<BookDirectoryHeaderAdapter.HeaderViewHolder>() {

    data class HeaderState(
        val totalCount: Int = 0,
        val hasMore: Boolean = false,
        val learnedCount: Int = 0,
        val unreadCount: Int = 0,
        val filter: BookChapterFilter = BookChapterFilter.ALL,
        val filteredEmpty: Boolean = false,
    )

    private var visible: Boolean = false
    private var state: HeaderState = HeaderState()

    fun submitHeader(show: Boolean, newState: HeaderState) {
        val wasVisible = visible
        val stateChanged = state != newState
        visible = show
        state = newState
        when {
            !wasVisible && visible -> notifyItemInserted(0)
            wasVisible && !visible -> notifyItemRemoved(0)
            visible && stateChanged -> notifyItemChanged(0)
        }
    }

    override fun getItemCount(): Int = if (visible) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HeaderViewHolder =
        HeaderViewHolder(
            ItemBookDirectoryHeaderBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            ),
        )

    override fun onBindViewHolder(holder: HeaderViewHolder, position: Int) {
        holder.bind(state)
    }

    inner class HeaderViewHolder(
        private val binding: ItemBookDirectoryHeaderBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        init {
            binding.chipFilterAll.setOnClickListener { onSelectFilter(BookChapterFilter.ALL) }
            binding.chipFilterLearned.setOnClickListener { onSelectFilter(BookChapterFilter.LEARNED) }
            binding.chipFilterUnread.setOnClickListener { onSelectFilter(BookChapterFilter.UNREAD) }
        }

        fun bind(data: HeaderState) {
            val ctx = binding.root.context
            binding.llDirectoryHeaderRoot.setBackgroundResource(
                if (data.filteredEmpty) R.drawable.bg_group_card_single else R.drawable.bg_group_card_top,
            )
            binding.tvTotalBadge.text = if (data.hasMore) {
                ctx.getString(R.string.book_chapters_more_count_fmt, data.totalCount)
            } else {
                ctx.getString(R.string.book_chapters_count_fmt, data.totalCount)
            }
            binding.chipFilterAll.setText(R.string.book_filter_all)
            binding.chipFilterLearned.text = ctx.getString(R.string.book_filter_learned_fmt, data.learnedCount)
            binding.chipFilterUnread.text = ctx.getString(R.string.book_filter_unread_fmt, data.unreadCount)

            styleChip(binding.chipFilterAll, data.filter == BookChapterFilter.ALL)
            styleChip(binding.chipFilterLearned, data.filter == BookChapterFilter.LEARNED)
            styleChip(binding.chipFilterUnread, data.filter == BookChapterFilter.UNREAD)

            binding.tvFilterEmpty.isVisible = data.filteredEmpty
            if (data.filteredEmpty) {
                binding.tvFilterEmpty.setText(
                    when (data.filter) {
                        BookChapterFilter.LEARNED -> R.string.book_filter_empty_learned
                        BookChapterFilter.UNREAD -> R.string.book_filter_empty_unread
                        BookChapterFilter.ALL -> R.string.nothing
                    },
                )
            }
        }

        private fun styleChip(chip: TextView, active: Boolean) {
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
    }
}
