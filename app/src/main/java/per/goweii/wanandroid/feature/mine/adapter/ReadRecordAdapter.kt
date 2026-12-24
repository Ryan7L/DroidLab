package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.text.HtmlCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.daimajia.swipe.SwipeLayout
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.databinding.RvItemReadRecordBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object ReadRecordDiffCallback : DiffUtil.ItemCallback<ReadRecordModel>() {
    override fun areItemsTheSame(oldItem: ReadRecordModel, newItem: ReadRecordModel): Boolean =
        oldItem.link == newItem.link

    override fun areContentsTheSame(oldItem: ReadRecordModel, newItem: ReadRecordModel): Boolean =
        oldItem == newItem
}

/**
 * 阅读历史侧滑列表适配器（BRVAH 4 + ViewBinding + 单实例 `SwipeListener`）。
 */
class ReadRecordAdapter(
    private val onOpenDetail: (ReadRecordModel) -> Unit,
    private val onCopyLink: (ReadRecordModel) -> Unit,
    private val onOpenBrowser: (ReadRecordModel) -> Unit,
    private val onDelete: (ReadRecordModel) -> Unit,
) : BaseQuickAdapter<ReadRecordModel, ViewBindingViewHolder<RvItemReadRecordBinding>>(ReadRecordDiffCallback) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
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
    ): ViewBindingViewHolder<RvItemReadRecordBinding> {
        val binding = RvItemReadRecordBinding.inflate(LayoutInflater.from(context), parent, false)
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
        holder: ViewBindingViewHolder<RvItemReadRecordBinding>,
        position: Int,
        item: ReadRecordModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvTitle.text = if (item.title.isBlank()) {
            item.link
        } else {
            HtmlCompat.fromHtml(item.title, HtmlCompat.FROM_HTML_MODE_LEGACY)
        }
        b.tvTime.text = dateFormat.format(Date(item.lastTime))
        b.rlTop.setOnClickListener {
            closeAll(null)
            onOpenDetail(item)
        }
        b.tvCopy.setOnClickListener {
            closeAll(null)
            onCopyLink(item)
        }
        b.tvOpen.setOnClickListener {
            closeAll(null)
            onOpenBrowser(item)
        }
        b.tvDelete.setOnClickListener {
            closeAll(null)
            onDelete(item)
        }
    }
}
