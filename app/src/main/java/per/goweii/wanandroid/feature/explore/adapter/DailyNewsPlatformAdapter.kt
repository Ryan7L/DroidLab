package per.goweii.wanandroid.feature.explore.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.config.DailyNewsPlatform
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.ItemExplorePlatformBinding
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder

/**
 * 发现页平台选择弹窗两列网格多选适配器（支持勾选切换、全选/取消全选与对勾高亮反馈）。
 */
class DailyNewsPlatformAdapter(
    platforms: List<DailyNewsPlatform>,
    initialSelected: Collection<DailyNewsPlatform>,
    private val onSelectionChanged: (Set<DailyNewsPlatform>) -> Unit,
) : BaseQuickAdapter<DailyNewsPlatform, ViewBindingViewHolder<ItemExplorePlatformBinding>>(
    platforms,
) {
    
    private val selectedSet = LinkedHashSet<DailyNewsPlatform>(initialSelected)
    
    fun currentSelection(): List<DailyNewsPlatform> =
        items.filter { it in selectedSet }
    
    fun isAllSelected(): Boolean =
        items.isNotEmpty() && selectedSet.size == items.size
    
    fun selectAll() {
        selectedSet.clear()
        selectedSet.addAll(items)
        notifyItemRangeChanged(0, items.size)
        onSelectionChanged(selectedSet)
    }
    
    fun clearSelection() {
        selectedSet.clear()
        notifyItemRangeChanged(0, items.size)
        onSelectionChanged(selectedSet)
    }
    
    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemExplorePlatformBinding> =
        ViewBindingViewHolder(
            ItemExplorePlatformBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false,
            ),
        )
    
    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemExplorePlatformBinding>,
        position: Int,
        item: DailyNewsPlatform?,
    ) {
        item ?: return
        val b = holder.binding
        val isSelected = item in selectedSet
        
        b.llTile.setBackgroundResource(
            if (isSelected) R.drawable.bg_platform_tile_selected else R.drawable.bg_platform_tile_normal,
        )
        b.tvName.text = item.platformName
        b.tvName.setTextColor(
            b.tvName.themeColor(
                if (isSelected) {
                    com.google.android.material.R.attr.colorOnPrimaryContainer
                } else {
                    com.google.android.material.R.attr.colorOnSurface
                },
            ),
        )
        b.tvCategory.text = item.contentCategory
        b.ivCheck.isVisible = isSelected
        
        b.llTile.setOnClickListener {
            if (!selectedSet.add(item)) {
                selectedSet.remove(item)
            }
            val pos = holder.bindingAdapterPosition
            if (pos in items.indices) {
                notifyItemChanged(pos)
            }
            onSelectionChanged(selectedSet)
        }
    }
}
