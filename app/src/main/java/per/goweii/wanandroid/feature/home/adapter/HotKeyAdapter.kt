package per.goweii.wanandroid.feature.home.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.domain.model.wan.HotKeyModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemSearchHotBinding

internal object HotKeyDiffCallback : DiffUtil.ItemCallback<HotKeyModel>() {
    override fun areItemsTheSame(oldItem: HotKeyModel, newItem: HotKeyModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: HotKeyModel, newItem: HotKeyModel): Boolean =
        oldItem == newItem
}

/**
 * 搜索热词流式标签适配器（BRVAH 4 + ViewBinding，完整保留 `rv_item_search_hot.xml` 样式）。
 */
class HotKeyAdapter(
    private val onKeyClick: (HotKeyModel) -> Unit,
) : BaseQuickAdapter<HotKeyModel, ViewBindingViewHolder<RvItemSearchHotBinding>>(HotKeyDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemSearchHotBinding> =
        ViewBindingViewHolder(RvItemSearchHotBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemSearchHotBinding>,
        position: Int,
        item: HotKeyModel?,
    ) {
        item ?: return
        holder.binding.tvKey.text = item.name
        holder.itemView.setOnClickListener { onKeyClick(item) }
    }
}
