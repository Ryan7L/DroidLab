package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.databinding.ItemCollectionLinkBinding
import per.goweii.wanandroid.domain.model.wan.CollectWebsiteModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.widget.NestedSwipeLayout
import per.goweii.wanandroid.ui.widget.SwipeGroup

internal object CollectWebsiteDiffCallback : DiffUtil.ItemCallback<CollectWebsiteModel>() {
    override fun areItemsTheSame(
        oldItem: CollectWebsiteModel,
        newItem: CollectWebsiteModel
    ): Boolean =
        oldItem.id == newItem.id
    
    override fun areContentsTheSame(
        oldItem: CollectWebsiteModel,
        newItem: CollectWebsiteModel
    ): Boolean =
        oldItem == newItem
}

/**
 * 收藏网址侧滑列表适配器（M3 卡片样式 + 4 键侧滑协调）。
 */
class CollectionLinkAdapter(
    private val onOpenDetail: (CollectWebsiteModel) -> Unit,
    private val onCopyLink: (CollectWebsiteModel) -> Unit,
    private val onOpenBrowser: (CollectWebsiteModel) -> Unit,
    private val onEdit: (CollectWebsiteModel) -> Unit,
    private val onDelete: (CollectWebsiteModel) -> Unit,
) : BaseQuickAdapter<CollectWebsiteModel, ViewBindingViewHolder<ItemCollectionLinkBinding>>(
    CollectWebsiteDiffCallback
) {
    
    private val swipeGroup = SwipeGroup()
    
    fun closeAll(exclude: NestedSwipeLayout? = null) {
        swipeGroup.closeAll(except = exclude, smooth = true)
    }
    
    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        swipeGroup.attachToRecyclerView(recyclerView)
    }
    
    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        swipeGroup.detachFromRecyclerView(recyclerView)
        super.onDetachedFromRecyclerView(recyclerView)
    }
    
    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemCollectionLinkBinding> {
        val binding = ItemCollectionLinkBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.swipeGroup = swipeGroup
        return ViewBindingViewHolder(binding)
    }
    
    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemCollectionLinkBinding>,
        position: Int,
        item: CollectWebsiteModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.sl.close(smooth = false)
        b.tvTitle.text = item.name
        b.tvUrl.text = item.link
        b.rlTop.setOnClickListener {
            closeAll()
            onOpenDetail(item)
        }
        b.tvCopy.setOnClickListener {
            closeAll()
            onCopyLink(item)
        }
        b.tvOpen.setOnClickListener {
            closeAll()
            onOpenBrowser(item)
        }
        b.tvEdit.setOnClickListener {
            closeAll()
            onEdit(item)
        }
        b.tvDelete.setOnClickListener {
            closeAll()
            onDelete(item)
        }
        b.btnPillEdit.setOnClickListener {
            closeAll()
            onEdit(item)
        }
        b.btnPillCopy.setOnClickListener {
            closeAll()
            onCopyLink(item)
        }
        b.btnPillDelete.setOnClickListener {
            closeAll()
            onDelete(item)
        }
    }
}
