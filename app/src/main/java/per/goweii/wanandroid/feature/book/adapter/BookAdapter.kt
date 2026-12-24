package per.goweii.wanandroid.feature.book.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemBookBinding
import per.goweii.wanandroid.core.image.ImageLoader

internal object BookDiffCallback : DiffUtil.ItemCallback<ChapterModel>() {
    override fun areItemsTheSame(oldItem: ChapterModel, newItem: ChapterModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: ChapterModel, newItem: ChapterModel): Boolean =
        oldItem == newItem
}

/**
 * 教程封面网格适配器（BRVAH 4 + ViewBinding，完整保留 `rv_item_book.xml` 样式）。
 */
class BookAdapter(
    private val onBookClick: (ChapterModel) -> Unit,
) : BaseQuickAdapter<ChapterModel, ViewBindingViewHolder<RvItemBookBinding>>(BookDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemBookBinding> =
        ViewBindingViewHolder(RvItemBookBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemBookBinding>,
        position: Int,
        item: ChapterModel?,
    ) {
        item ?: return
        ImageLoader.image(holder.binding.pivImg, item.cover)
        holder.itemView.setOnClickListener { onBookClick(item) }
    }
}
