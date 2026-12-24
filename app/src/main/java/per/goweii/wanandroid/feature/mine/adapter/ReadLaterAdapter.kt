package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.text.HtmlCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.databinding.RvItemReadLaterBinding
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.widget.NestedSwipeLayout
import per.goweii.wanandroid.ui.widget.SwipeGroup
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object ReadLaterDiffCallback : DiffUtil.ItemCallback<ReadLaterModel>() {
    override fun areItemsTheSame(oldItem: ReadLaterModel, newItem: ReadLaterModel): Boolean =
        oldItem.link == newItem.link

    override fun areContentsTheSame(oldItem: ReadLaterModel, newItem: ReadLaterModel): Boolean =
        oldItem == newItem
}

/**
 * 稍后阅读侧滑列表适配器（BRVAH 4 + ViewBinding + [SwipeGroup] 单开协调）。
 */
class ReadLaterAdapter(
    private val onOpenDetail: (ReadLaterModel) -> Unit,
    private val onCopyLink: (ReadLaterModel) -> Unit,
    private val onOpenBrowser: (ReadLaterModel) -> Unit,
    private val onDelete: (ReadLaterModel) -> Unit,
) : BaseQuickAdapter<ReadLaterModel, ViewBindingViewHolder<RvItemReadLaterBinding>>(ReadLaterDiffCallback) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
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
    ): ViewBindingViewHolder<RvItemReadLaterBinding> {
        val binding = RvItemReadLaterBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.swipeGroup = swipeGroup
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemReadLaterBinding>,
        position: Int,
        item: ReadLaterModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.sl.close(smooth = false)
        b.tvTitle.text = if (item.title.isBlank()) {
            item.link
        } else {
            HtmlCompat.fromHtml(item.title, HtmlCompat.FROM_HTML_MODE_LEGACY)
        }
        b.tvTime.text = dateFormat.format(Date(item.time))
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
        b.tvDelete.setOnClickListener {
            closeAll()
            onDelete(item)
        }
    }
}
