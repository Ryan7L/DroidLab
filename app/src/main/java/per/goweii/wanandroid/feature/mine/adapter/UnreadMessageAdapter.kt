package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import per.goweii.wanandroid.databinding.ItemMessageUnreadBinding
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ext.removeAllBlank
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder

internal object MessageDiffCallback : DiffUtil.ItemCallback<MessageModel>() {
    override fun areItemsTheSame(oldItem: MessageModel, newItem: MessageModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: MessageModel, newItem: MessageModel): Boolean =
        oldItem == newItem
}

/**
 * 未读站内消息适配器（与 `m3_messages/screen.png` 一致：SurfaceContainerLow 底色 + 主色描边 + 头像未读圆点）。
 */
class UnreadMessageAdapter(
    private val onItemClick: (MessageModel) -> Unit,
) : BaseQuickAdapter<MessageModel, ViewBindingViewHolder<ItemMessageUnreadBinding>>(MessageDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemMessageUnreadBinding> =
        ViewBindingViewHolder(ItemMessageUnreadBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemMessageUnreadBinding>,
        position: Int,
        item: MessageModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.rlMessage.setCardBackgroundColor(
            b.rlMessage.themeColor(com.google.android.material.R.attr.colorSurfaceContainerLow),
        )
        b.rlMessage.strokeColor = b.rlMessage.themeColor(androidx.appcompat.R.attr.colorPrimary)
        b.vUnreadDot.isVisible = true
        b.tvAvatarChar.text = item.fromUser.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"
        b.tvTag.isVisible = item.tag.isNotEmpty()
        b.tvTag.text = item.tag
        b.tvUser.text = item.fromUser
        b.tvData.text = item.niceDate
        b.tvDetail.text = item.title
        val content = item.displayMessage.removeAllBlank(2)
        b.tvContent.isVisible = content.isNotEmpty()
        b.tvContent.text = content
        b.rlMessage.setOnClickListener { onItemClick(item) }
    }
}
