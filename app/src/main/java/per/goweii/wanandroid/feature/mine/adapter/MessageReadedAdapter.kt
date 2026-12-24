package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.daimajia.swipe.SwipeLayout
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.StringUtils
import per.goweii.wanandroid.databinding.RvItemMessageReadedBinding
import per.goweii.wanandroid.databinding.RvItemMessageUnreadBinding

/**
 * 历史站内消息侧滑删除适配器（BRVAH 4 + ViewBinding + 单实例 `SwipeListener`）。
 */
class MessageReadedAdapter(
    private val onItemClick: (MessageModel) -> Unit,
    private val onDelete: (MessageModel) -> Unit,
) : BaseQuickAdapter<MessageModel, ViewBindingViewHolder<RvItemMessageReadedBinding>>(MessageDiffCallback) {

    private val openSwipes = linkedSetOf<SwipeLayout>()

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                closeAll(null)
            }
        }
    }

    fun closeAll(exclude: SwipeLayout? = null) {
        val snapshot = openSwipes.toList()
        for (layout in snapshot) {
            if (layout === exclude) continue
            if (layout.openStatus == SwipeLayout.Status.Open) {
                layout.close()
            }
        }
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        recyclerView.addOnScrollListener(scrollListener)
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        recyclerView.removeOnScrollListener(scrollListener)
        openSwipes.clear()
        super.onDetachedFromRecyclerView(recyclerView)
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemMessageReadedBinding> {
        val binding = RvItemMessageReadedBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.addSwipeListener(object : SwipeLayout.SwipeListener {
            override fun onStartOpen(layout: SwipeLayout) = closeAll(layout)
            override fun onOpen(layout: SwipeLayout) {
                openSwipes.add(layout)
            }

            override fun onStartClose(layout: SwipeLayout) = Unit
            override fun onClose(layout: SwipeLayout) {
                openSwipes.remove(layout)
            }

            override fun onUpdate(layout: SwipeLayout, leftOffset: Int, topOffset: Int) = Unit
            override fun onHandRelease(layout: SwipeLayout, xvel: Float, yvel: Float) = Unit
        })
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemMessageReadedBinding>,
        position: Int,
        item: MessageModel?,
    ) {
        item ?: return
        val b = holder.binding
        val contentBinding = RvItemMessageUnreadBinding.bind(b.root.findViewById(R.id.rl_message))
        contentBinding.tvTag.isVisible = item.tag.isNotEmpty()
        contentBinding.tvTag.text = item.tag
        contentBinding.tvUser.text = item.fromUser
        contentBinding.tvData.text = item.niceDate
        contentBinding.tvDetail.text = item.title
        val content = StringUtils.removeAllBank(item.displayMessage, 2)
        contentBinding.tvContent.isVisible = content.isNotEmpty()
        contentBinding.tvContent.text = content
        contentBinding.rlMessage.setOnClickListener {
            closeAll(null)
            onItemClick(item)
        }
        b.tvDelete.setOnClickListener {
            closeAll(null)
            onDelete(item)
        }
    }
}
