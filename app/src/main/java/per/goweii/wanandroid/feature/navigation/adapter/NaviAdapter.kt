package per.goweii.wanandroid.feature.navigation.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.google.android.flexbox.FlexboxLayout
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.NaviModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.RvItemKnowledgeBinding

internal object NaviDiffCallback : DiffUtil.ItemCallback<NaviModel>() {
    override fun areItemsTheSame(oldItem: NaviModel, newItem: NaviModel): Boolean =
        oldItem.cid == newItem.cid && oldItem.name == newItem.name

    override fun areContentsTheSame(oldItem: NaviModel, newItem: NaviModel): Boolean =
        oldItem == newItem
}

/**
 * 导航分组流式标签适配器（BRVAH 4 + ViewBinding + 有界标签 View 复用池）。
 *
 * 严格沿用现有 `rv_item_knowledge.xml` 与 `rv_item_knowledge_child.xml` 样式。
 */
class NaviAdapter(
    private val onArticleClick: (ArticleModel) -> Unit,
) : BaseQuickAdapter<NaviModel, ViewBindingViewHolder<RvItemKnowledgeBinding>>(NaviDiffCallback) {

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
        item: NaviModel?,
    ) {
        item ?: return
        val binding = holder.binding
        binding.tvName.text = item.name

        val flexbox = binding.fbl
        // 绑定前先回收已有子标签，防止 DiffUtil 原地重绑时重复叠加子视图。
        recycleChildren(flexbox)

        val inflater = LayoutInflater.from(flexbox.context)
        for (article in item.articles) {
            val chip = obtainChip(inflater, flexbox)
            chip.text = article.title
            chip.setOnClickListener { onArticleClick(article) }
            flexbox.addView(chip)
        }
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
