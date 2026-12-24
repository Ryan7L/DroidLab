package per.goweii.wanandroid.feature.main.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.text.HtmlCompat
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.databinding.RvItemBookmarkBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 书签（稍后阅读）卡片列表适配器（BRVAH 4 + ViewBinding）。
 */
class BookmarkAdapter(
    private val onItemClick: (ReadLaterModel) -> Unit,
) : BaseQuickAdapter<ReadLaterModel, ViewBindingViewHolder<RvItemBookmarkBinding>>(BookmarkDiffCallback) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemBookmarkBinding> {
        val binding = RvItemBookmarkBinding.inflate(LayoutInflater.from(context), parent, false)
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemBookmarkBinding>,
        position: Int,
        item: ReadLaterModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvTitle.text = if (item.title.isBlank()) {
            item.link
        } else {
            HtmlCompat.fromHtml(item.title, HtmlCompat.FROM_HTML_MODE_LEGACY)
        }
        b.tvTime.text = dateFormat.format(Date(item.time))
        b.root.setOnClickListener { onItemClick(item) }
    }

    private object BookmarkDiffCallback : DiffUtil.ItemCallback<ReadLaterModel>() {
        override fun areItemsTheSame(oldItem: ReadLaterModel, newItem: ReadLaterModel): Boolean =
            oldItem.link == newItem.link

        override fun areContentsTheSame(oldItem: ReadLaterModel, newItem: ReadLaterModel): Boolean =
            oldItem == newItem
    }
}
