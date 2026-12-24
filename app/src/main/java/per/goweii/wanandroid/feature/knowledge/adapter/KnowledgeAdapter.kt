package per.goweii.wanandroid.feature.knowledge.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.google.android.flexbox.FlexboxLayout
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.RvItemKnowledgeBinding

internal object KnowledgeDiffCallback : DiffUtil.ItemCallback<ChapterModel>() {
    override fun areItemsTheSame(oldItem: ChapterModel, newItem: ChapterModel): Boolean =
        oldItem.id == newItem.id && oldItem.name == newItem.name

    override fun areContentsTheSame(oldItem: ChapterModel, newItem: ChapterModel): Boolean =
        oldItem == newItem
}

/**
 * 知识体系两级树流式标签适配器（BRVAH 4 + ViewBinding + 有界标签 View 复用池）。
 *
 * 严格沿用现有 `rv_item_knowledge.xml` 与 `rv_item_knowledge_child.xml` 样式。
 */
class KnowledgeAdapter(
    private val onChapterClick: (chapter: ChapterModel, childIndex: Int) -> Unit,
) : BaseQuickAdapter<ChapterModel, ViewBindingViewHolder<RvItemKnowledgeBinding>>(KnowledgeDiffCallback) {

    private val chipPool = ArrayDeque<TextView>()

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemKnowledgeBinding> =
        ViewBindingViewHolder(RvItemKnowledgeBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemKnowledgeBinding>,
        position: Int,
        item: ChapterModel?,
    ) {
        item ?: return
        val binding = holder.binding
        binding.tvName.text = item.name

        val flexbox = binding.fbl
        recycleChildren(flexbox)

        val inflater = LayoutInflater.from(flexbox.context)
        item.children.forEachIndexed { index, childChapter ->
            val chip = obtainChip(inflater, flexbox)
            chip.text = childChapter.name
            chip.setOnClickListener { onChapterClick(item, index) }
            flexbox.addView(chip)
        }
        holder.itemView.setOnClickListener { onChapterClick(item, 0) }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        val binding = (holder as? ViewBindingViewHolder<*>)?.binding as? RvItemKnowledgeBinding ?: return
        recycleChildren(binding.fbl)
    }

    private fun obtainChip(inflater: LayoutInflater, parent: FlexboxLayout): TextView =
        chipPool.removeFirstOrNull()
            ?: (inflater.inflate(R.layout.rv_item_knowledge_child, parent, false) as TextView)

    private fun recycleChildren(flexbox: FlexboxLayout) {
        for (i in 0 until flexbox.childCount) {
            val child = flexbox.getChildAt(i) as? TextView ?: continue
            child.setOnClickListener(null)
            if (chipPool.size < MAX_CHIP_POOL_SIZE) {
                chipPool.addLast(child)
            }
        }
        flexbox.removeAllViews()
    }

    private companion object {
        const val MAX_CHIP_POOL_SIZE = 64
    }
}
