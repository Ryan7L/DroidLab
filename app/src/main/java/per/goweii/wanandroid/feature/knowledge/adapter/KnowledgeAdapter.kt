package per.goweii.wanandroid.feature.knowledge.adapter

import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import com.google.android.flexbox.FlexboxLayout
import android.content.Context
import android.widget.TextView
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ItemKnowledgeBinding
import per.goweii.wanandroid.ui.adapter.ChipGroupBinder

internal object KnowledgeDiffCallback : DiffUtil.ItemCallback<ChapterModel>() {
    override fun areItemsTheSame(oldItem: ChapterModel, newItem: ChapterModel): Boolean =
        oldItem.id == newItem.id && oldItem.name == newItem.name

    override fun areContentsTheSame(oldItem: ChapterModel, newItem: ChapterModel): Boolean =
        oldItem == newItem
}

/**
 * 知识体系两级树 M3 卡片流式标签适配器（BRVAH 4 + ViewBinding + 共享 [ChipGroupBinder]）。
 */
class KnowledgeAdapter(
    private val onChapterClick: (chapter: ChapterModel, childIndex: Int) -> Unit,
) : BaseQuickAdapter<ChapterModel, ViewBindingViewHolder<ItemKnowledgeBinding>>(KnowledgeDiffCallback) {

    private val chipBinder = ChipGroupBinder()

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemKnowledgeBinding> =
        ViewBindingViewHolder(ItemKnowledgeBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemKnowledgeBinding>,
        position: Int,
        item: ChapterModel?,
    ) {
        item ?: return
        val binding = holder.binding
        binding.tvName.text = item.name
        val count = item.children.size
        binding.tvCount.isVisible = count > 0
        if (count > 0) {
            binding.tvCount.text = binding.root.context.getString(R.string.knowledge_chapter_count_fmt, count)
        }

        chipBinder.bind(
            flexbox = binding.fbl,
            items = item.children,
            labelOf = { it.name },
            isFeatured = { index, _ -> position == 0 && index == 0 },
            onClick = { index, _ -> onChapterClick(item, index) },
        )
        binding.cardGroup.setOnClickListener { onChapterClick(item, 0) }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        val binding = (holder as? ViewBindingViewHolder<*>)?.binding as? ItemKnowledgeBinding ?: return
        chipBinder.recycle(binding.fbl)
    }
}
