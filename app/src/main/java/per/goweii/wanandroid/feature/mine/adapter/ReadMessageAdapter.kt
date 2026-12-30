package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ext.removeAllBlank
import per.goweii.wanandroid.databinding.ItemMessageReadBinding
import per.goweii.wanandroid.databinding.ItemMessageUnreadBinding
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.ui.widget.NestedSwipeLayout
import per.goweii.wanandroid.ui.widget.SwipeGroup

/**
 * 历史站内消息侧滑删除适配器（SurfaceContainerLowest 底色 + OutlineVariant 描边 + 无未读圆点；
 * 内嵌内容 Binding 在 ViewHolder 创建时一次性绑定，避免滚动期间重复 findViewById）。
 */
class ReadMessageAdapter(
    private val onItemClick: (MessageModel) -> Unit,
    private val onDelete: (MessageModel) -> Unit,
) : BaseQuickAdapter<MessageModel, ReadMessageAdapter.ReadedViewHolder>(MessageDiffCallback) {

    class ReadedViewHolder(
        val binding: ItemMessageReadBinding,
        val contentBinding: ItemMessageUnreadBinding,
    ) : RecyclerView.ViewHolder(binding.root)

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
    ): ReadedViewHolder {
        val binding = ItemMessageReadBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.swipeGroup = swipeGroup
        val contentBinding = ItemMessageUnreadBinding.bind(binding.root.findViewById(R.id.rl_message))
        contentBinding.rlMessage.setCardBackgroundColor(
            contentBinding.rlMessage.themeColor(com.google.android.material.R.attr.colorSurfaceContainerLowest),
        )
        contentBinding.rlMessage.strokeColor =
            contentBinding.rlMessage.themeColor(com.google.android.material.R.attr.colorOutlineVariant)
        contentBinding.vUnreadDot.isVisible = false
        return ReadedViewHolder(binding, contentBinding)
    }

    override fun onBindViewHolder(
        holder: ReadedViewHolder,
        position: Int,
        item: MessageModel?,
    ) {
        item ?: return
        val b = holder.binding
        val c = holder.contentBinding
        b.sl.close(smooth = false)
        c.tvAvatarChar.text =
            item.fromUser.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"
        c.tvTag.isVisible = item.tag.isNotEmpty()
        c.tvTag.text = item.tag
        c.tvUser.text = item.fromUser
        c.tvData.text = item.niceDate
        c.tvDetail.text = item.title
        val content = item.displayMessage.removeAllBlank(2)
        c.tvContent.isVisible = content.isNotEmpty()
        c.tvContent.text = content
        c.rlMessage.setOnClickListener {
            closeAll()
            onItemClick(item)
        }
        b.tvDelete.setOnClickListener {
            closeAll()
            onDelete(item)
        }
    }
}
