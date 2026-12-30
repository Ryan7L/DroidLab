package per.goweii.wanandroid.feature.mine.adapter

import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat
import android.content.Context
import per.goweii.wanandroid.databinding.ItemReadLaterBinding
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.net.toUri
import androidx.core.text.HtmlCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.data.local.model.ReadRecordModel
import per.goweii.wanandroid.databinding.ItemReadRecordBinding
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.widget.NestedSwipeLayout
import per.goweii.wanandroid.ui.widget.SwipeGroup

internal object ReadRecordDiffCallback : DiffUtil.ItemCallback<ReadRecordModel>() {
    override fun areItemsTheSame(oldItem: ReadRecordModel, newItem: ReadRecordModel): Boolean =
        oldItem.link == newItem.link

    override fun areContentsTheSame(oldItem: ReadRecordModel, newItem: ReadRecordModel): Boolean =
        oldItem == newItem
}

/**
 * 阅读历史侧滑列表适配器（M3 设计对齐版：来源域名标签 + 再次打开胶囊 + 3 键侧滑协调）。
 */
class ReadRecordAdapter(
    private val onOpenDetail: (ReadRecordModel) -> Unit,
    private val onCopyLink: (ReadRecordModel) -> Unit,
    private val onOpenBrowser: (ReadRecordModel) -> Unit,
    private val onDelete: (ReadRecordModel) -> Unit,
) : BaseQuickAdapter<ReadRecordModel, ViewBindingViewHolder<ItemReadRecordBinding>>(ReadRecordDiffCallback) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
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
    ): ViewBindingViewHolder<ItemReadRecordBinding> {
        val binding = ItemReadRecordBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.swipeGroup = swipeGroup
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemReadRecordBinding>,
        position: Int,
        item: ReadRecordModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.sl.close(smooth = false)
        b.tvTitle.text = if (item.title.isBlank()) {
            item.link
        } else {
            HtmlCompat.fromHtml(item.title, HtmlCompat.FROM_HTML_MODE_LEGACY)
        }
        b.tvTime.text = dateFormat.format(Date(item.lastTime))

        val host = runCatching { item.link.toUri().host }
            .getOrNull()
            ?.removePrefix("www.")
            .orEmpty()
        b.tvHost.isVisible = host.isNotBlank()
        b.tvHost.text = host

        val openAction: (android.view.View) -> Unit = {
            closeAll()
            onOpenDetail(item)
        }
        b.rlTop.setOnClickListener(openAction)
        b.btnReopen.setOnClickListener(openAction)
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
