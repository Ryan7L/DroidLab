package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemOpenBinding

data class OpenProjectItem(
    val project: String,
    val description: String,
    val link: String,
)

/**
 * 开源项目致谢列表适配器（BRVAH 4 + ViewBinding）。
 */
class OpenAdapter(
    private val onItemClick: (OpenProjectItem) -> Unit,
) : BaseQuickAdapter<OpenProjectItem, ViewBindingViewHolder<RvItemOpenBinding>>(OpenDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemOpenBinding> {
        val binding = RvItemOpenBinding.inflate(LayoutInflater.from(context), parent, false)
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemOpenBinding>,
        position: Int,
        item: OpenProjectItem?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvProject.text = item.project
        b.tvDescription.isVisible = item.description.isNotEmpty()
        b.tvDescription.text = item.description
        b.root.setOnClickListener { onItemClick(item) }
    }

    private object OpenDiffCallback : DiffUtil.ItemCallback<OpenProjectItem>() {
        override fun areItemsTheSame(oldItem: OpenProjectItem, newItem: OpenProjectItem): Boolean =
            oldItem.project == newItem.project && oldItem.link == newItem.link

        override fun areContentsTheSame(oldItem: OpenProjectItem, newItem: OpenProjectItem): Boolean =
            oldItem == newItem
    }
}
