package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.daimajia.swipe.SwipeLayout
import per.goweii.wanandroid.domain.model.wan.CollectWebsiteModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemCollectionLinkBinding

internal object CollectWebsiteDiffCallback : DiffUtil.ItemCallback<CollectWebsiteModel>() {
    override fun areItemsTheSame(oldItem: CollectWebsiteModel, newItem: CollectWebsiteModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: CollectWebsiteModel, newItem: CollectWebsiteModel): Boolean =
        oldItem == newItem
}

/**
 * 收藏网址侧滑列表适配器（BRVAH 4 + ViewBinding + `SwipeLayout` 单实例监听，杜绝复用叠加监听泄漏）。
 */
class CollectionLinkAdapter(
    private val onOpenDetail: (CollectWebsiteModel) -> Unit,
    private val onCopyLink: (CollectWebsiteModel) -> Unit,
    private val onOpenBrowser: (CollectWebsiteModel) -> Unit,
    private val onEdit: (CollectWebsiteModel) -> Unit,
    private val onDelete: (CollectWebsiteModel) -> Unit,
) : BaseQuickAdapter<CollectWebsiteModel, ViewBindingViewHolder<RvItemCollectionLinkBinding>>(CollectWebsiteDiffCallback) {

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
    ): ViewBindingViewHolder<RvItemCollectionLinkBinding> {
        val binding = RvItemCollectionLinkBinding.inflate(LayoutInflater.from(context), parent, false)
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
        holder: ViewBindingViewHolder<RvItemCollectionLinkBinding>,
        position: Int,
        item: CollectWebsiteModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvTitle.text = item.name
        b.tvUrl.text = item.link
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
        b.tvEdit.setOnClickListener {
            closeAll(null)
            onEdit(item)
        }
        b.tvDelete.setOnClickListener {
            closeAll(null)
            onDelete(item)
        }
    }
}
