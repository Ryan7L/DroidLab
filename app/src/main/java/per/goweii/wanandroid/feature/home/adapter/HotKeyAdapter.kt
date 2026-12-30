package per.goweii.wanandroid.feature.home.adapter

import android.content.Context
import per.goweii.wanandroid.databinding.ItemSearchHotBinding
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.domain.model.wan.HotKeyModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder

internal object HotKeyDiffCallback : DiffUtil.ItemCallback<HotKeyModel>() {
    override fun areItemsTheSame(oldItem: HotKeyModel, newItem: HotKeyModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: HotKeyModel, newItem: HotKeyModel): Boolean =
        oldItem == newItem
}

/**
 * 搜索热词流式标签适配器（M3 风格：前两条采用暖色 `colorTertiaryContainer` 突出热门，其余为描边芯片）。
 */
class HotKeyAdapter(
    private val onKeyClick: (HotKeyModel) -> Unit,
) : BaseQuickAdapter<HotKeyModel, ViewBindingViewHolder<ItemSearchHotBinding>>(HotKeyDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemSearchHotBinding> =
        ViewBindingViewHolder(ItemSearchHotBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemSearchHotBinding>,
        position: Int,
        item: HotKeyModel?,
    ) {
        item ?: return
        val tv = holder.binding.tvKey
        tv.text = item.name
        val featured = position < FEATURED_COUNT
        tv.setBackgroundResource(
            if (featured) R.drawable.bg_search_chip_hot else R.drawable.bg_search_chip_outlined,
        )
        tv.setTextColor(
            tv.themeColor(
                if (featured) {
                    com.google.android.material.R.attr.colorOnTertiaryContainer
                } else {
                    com.google.android.material.R.attr.colorOnSurface
                },
            ),
        )
        tv.setOnClickListener { onKeyClick(item) }
    }

    private companion object {
        const val FEATURED_COUNT = 2
    }
}
