package per.goweii.wanandroid.feature.navigation.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ItemKnowledgeBinding
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.NavigationModel
import per.goweii.wanandroid.ui.adapter.ChipGroupBinder
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder

internal object NaviDiffCallback : DiffUtil.ItemCallback<NavigationModel>() {
    override fun areItemsTheSame(oldItem: NavigationModel, newItem: NavigationModel): Boolean =
        oldItem.cid == newItem.cid && oldItem.name == newItem.name
    
    override fun areContentsTheSame(oldItem: NavigationModel, newItem: NavigationModel): Boolean =
        oldItem == newItem
}

/**
 * 导航分组 M3 卡片流式标签适配器（BRVAH 4 + ViewBinding + 共享 [ChipGroupBinder]）。
 */
class NavigationAdapter(
    private val onArticleClick: (ArticleModel) -> Unit,
) : BaseQuickAdapter<NavigationModel, ViewBindingViewHolder<ItemKnowledgeBinding>>(NaviDiffCallback) {
    
    private val chipBinder = ChipGroupBinder()
    
    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemKnowledgeBinding> =
        ViewBindingViewHolder(
            ItemKnowledgeBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
        )
    
    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemKnowledgeBinding>,
        position: Int,
        item: NavigationModel?,
    ) {
        item ?: return
        val binding = holder.binding
        binding.tvName.text = item.name
        val count = item.articles.size
        binding.tvCount.isVisible = count > 0
        if (count > 0) {
            binding.tvCount.text =
                binding.root.context.getString(R.string.navi_site_count_fmt, count)
        }
        
        chipBinder.bind(
            flexbox = binding.fbl,
            items = item.articles,
            labelOf = { it.title },
            isFeatured = { index, _ -> position == 0 && index == 0 },
            onClick = { _, article -> onArticleClick(article) },
        )
    }
    
    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        val binding =
            (holder as? ViewBindingViewHolder<*>)?.binding as? ItemKnowledgeBinding ?: return
        chipBinder.recycle(binding.fbl)
    }
}
