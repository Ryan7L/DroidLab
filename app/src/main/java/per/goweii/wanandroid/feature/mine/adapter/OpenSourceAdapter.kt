package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.databinding.ItemOpenSourceBinding
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder

data class OpenProjectItem(
    val project: String,
    val description: String,
    val link: String,
    val artifact: String,
    val version: String,
    val license: String,
)

/**
 * 开源项目致谢列表适配器（M3 设计对齐版：项目名 + 协议徽章 + 说明 + 等宽 Artifact 坐标与版本号）。
 */
class OpenSourceAdapter(
    private val onItemClick: (OpenProjectItem) -> Unit,
) : BaseQuickAdapter<OpenProjectItem, ViewBindingViewHolder<ItemOpenSourceBinding>>(OpenDiffCallback) {
    
    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemOpenSourceBinding> {
        val binding = ItemOpenSourceBinding.inflate(LayoutInflater.from(context), parent, false)
        return ViewBindingViewHolder(binding)
    }
    
    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemOpenSourceBinding>,
        position: Int,
        item: OpenProjectItem?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvProject.text = item.project
        b.tvLicense.isVisible = item.license.isNotBlank()
        b.tvLicense.text = item.license
        b.tvDescription.isVisible = item.description.isNotBlank()
        b.tvDescription.text = item.description
        b.tvArtifact.text = item.artifact
        b.tvVersion.isVisible = item.version.isNotBlank()
        b.tvVersion.text = item.version
        b.root.setOnClickListener { onItemClick(item) }
    }
    
    private object OpenDiffCallback : DiffUtil.ItemCallback<OpenProjectItem>() {
        override fun areItemsTheSame(oldItem: OpenProjectItem, newItem: OpenProjectItem): Boolean =
            oldItem.project == newItem.project && oldItem.link == newItem.link
        
        override fun areContentsTheSame(
            oldItem: OpenProjectItem,
            newItem: OpenProjectItem
        ): Boolean =
            oldItem == newItem
    }
}
