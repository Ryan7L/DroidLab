package per.goweii.wanandroid.feature.book.adapter

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.RvItemBookChapterBinding
import per.goweii.wanandroid.feature.book.viewmodel.BookChapterItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object BookChapterDiffCallback : DiffUtil.ItemCallback<BookChapterItem>() {
    override fun areItemsTheSame(oldItem: BookChapterItem, newItem: BookChapterItem): Boolean =
        oldItem.article.id == newItem.article.id

    override fun areContentsTheSame(oldItem: BookChapterItem, newItem: BookChapterItem): Boolean =
        oldItem == newItem
}

/**
 * 教程章节列表适配器（BRVAH 4 + ViewBinding，完整保留 `rv_item_book_chapter.xml` 样式与学习状态展示）。
 */
class BookChapterAdapter(
    private val onChapterClick: (BookChapterItem) -> Unit,
) : BaseQuickAdapter<BookChapterItem, ViewBindingViewHolder<RvItemBookChapterBinding>>(BookChapterDiffCallback) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemBookChapterBinding> =
        ViewBindingViewHolder(RvItemBookChapterBinding.inflate(LayoutInflater.from(context), parent, false))

    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemBookChapterBinding>,
        position: Int,
        item: BookChapterItem?,
    ) {
        item ?: return
        val binding = holder.binding
        binding.tvTitle.text = "${position + 1}. ${item.article.title}"
        binding.llState.visibility = View.VISIBLE

        if (item.lastReadTime == 0L) {
            binding.tvState.setText(R.string.not_learned)
            binding.tvState.setTextColor(binding.tvState.themeColor(R.attr.colorTextTertiary))
            binding.pbPercent.visibility = View.INVISIBLE
            binding.tvTime.visibility = View.INVISIBLE
        } else {
            binding.tvTime.visibility = View.VISIBLE
            binding.tvTime.text = dateFormat.format(Date(item.lastReadTime))
            if (item.readPercent >= LEARNED_THRESHOLD) {
                binding.tvState.setText(R.string.already_learned)
                binding.tvState.setTextColor(binding.tvState.themeColor(R.attr.colorEmphasis))
                binding.pbPercent.visibility = View.INVISIBLE
            } else {
                val percentInt = (item.readPercent * 100).toInt()
                binding.tvState.text = context.getString(R.string.learned_n_percent, percentInt)
                binding.tvState.setTextColor(binding.tvState.themeColor(R.attr.colorTextBrand))
                binding.pbPercent.visibility = View.VISIBLE
            }
        }
        binding.pbPercent.max = PROGRESS_MAX
        binding.pbPercent.progress = (item.readPercent * PROGRESS_MAX).toInt().coerceIn(0, PROGRESS_MAX)
        holder.itemView.setOnClickListener { onChapterClick(item) }
    }

    private companion object {
        const val LEARNED_THRESHOLD = 0.98f
        const val PROGRESS_MAX = 10000
    }
}
