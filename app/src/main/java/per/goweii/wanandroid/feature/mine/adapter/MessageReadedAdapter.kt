package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.removeAllBank
import per.goweii.wanandroid.databinding.RvItemMessageReadedBinding
import per.goweii.wanandroid.databinding.RvItemMessageUnreadBinding
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.widget.NestedSwipeLayout
import per.goweii.wanandroid.ui.widget.SwipeGroup

/**
 * 历史站内消息侧滑删除适配器（BRVAH 4 + ViewBinding + [SwipeGroup] 单开协调）。
 */
class MessageReadedAdapter(
    private val onItemClick: (MessageModel) -> Unit,
    private val onDelete: (MessageModel) -> Unit,
) : BaseQuickAdapter<MessageModel, ViewBindingViewHolder<RvItemMessageReadedBinding>>(MessageDiffCallback) {

    private val swipeGroup = SwipeGroup()

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                closeAll()
            }
        }
    }

    fun closeAll(exclude: NestedSwipeLayout? = null) {
        swipeGroup.closeAll(except = exclude, smooth = true)
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        recyclerView.addOnScrollListener(scrollListener)
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        recyclerView.removeOnScrollListener(scrollListener)
        swipeGroup.closeAll(smooth = false)
        super.onDetachedFromRecyclerView(recyclerView)
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemMessageReadedBinding> {
        val binding = RvItemMessageReadedBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.swipeGroup = swipeGroup
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemMessageReadedBinding>,
        position: Int,
        item: MessageModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.sl.close(smooth = false)
        val contentBinding = RvItemMessageUnreadBinding.bind(b.root.findViewById(R.id.rl_message))
        contentBinding.tvTag.isVisible = item.tag.isNotEmpty()
        contentBinding.tvTag.text = item.tag
        contentBinding.tvUser.text = item.fromUser
        contentBinding.tvData.text = item.niceDate
        contentBinding.tvDetail.text = item.title
        val content = item.displayMessage.removeAllBank(2)
        contentBinding.tvContent.isVisible = content.isNotEmpty()
        contentBinding.tvContent.text = content
        contentBinding.rlMessage.setOnClickListener {
            closeAll()
            onItemClick(item)
        }
        b.tvDelete.setOnClickListener {
            closeAll()
            onDelete(item)
        }
    }
}
