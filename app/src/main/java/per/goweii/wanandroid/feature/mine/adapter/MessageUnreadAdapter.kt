package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.core.util.StringUtils
import per.goweii.wanandroid.databinding.RvItemMessageUnreadBinding

internal object MessageDiffCallback : DiffUtil.ItemCallback<MessageModel>() {
    override fun areItemsTheSame(oldItem: MessageModel, newItem: MessageModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: MessageModel, newItem: MessageModel): Boolean =
        oldItem == newItem
}

/**
 * 未读站内消息适配器（BRVAH 4 + ViewBinding）。
 */
class MessageUnreadAdapter(
    private val onItemClick: (MessageModel) -> Unit,
) : BaseQuickAdapter<MessageModel, ViewBindingViewHolder<RvItemMessageUnreadBinding>>(MessageDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemMessageUnreadBinding> =
        ViewBindingViewHolder(RvItemMessageUnreadBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemMessageUnreadBinding>,
        position: Int,
        item: MessageModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvTag.isVisible = item.tag.isNotEmpty()
        b.tvTag.text = item.tag
        b.tvUser.text = item.fromUser
        b.tvData.text = item.niceDate
        b.tvDetail.text = item.title
        val content = StringUtils.removeAllBank(item.displayMessage, 2)
        b.tvContent.isVisible = content.isNotEmpty()
        b.tvContent.text = content
        holder.itemView.setOnClickListener { onItemClick(item) }
    }
}
