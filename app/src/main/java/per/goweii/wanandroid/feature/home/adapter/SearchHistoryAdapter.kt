package per.goweii.wanandroid.feature.home.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.ScaleAnimation
import androidx.core.view.isInvisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemSearchHistoryBinding

internal object SearchHistoryDiffCallback : DiffUtil.ItemCallback<String>() {
    override fun areItemsTheSame(oldItem: String, newItem: String): Boolean = oldItem == newItem
    override fun areContentsTheSame(oldItem: String, newItem: String): Boolean = oldItem == newItem
}

private object RemoveModePayload

/**
 * 搜索历史流式标签适配器（BRVAH 4 + ViewBinding，完整保留原版长按切换删除模式及 300ms 缩放角标动效）。
 */
class SearchHistoryAdapter(
    private val onItemClick: (String) -> Unit,
    private val onItemLongClick: () -> Unit,
    private val onRemoveClick: (String) -> Unit,
) : BaseQuickAdapter<String, ViewBindingViewHolder<RvItemSearchHistoryBinding>>(SearchHistoryDiffCallback) {

    private var removeMode: Boolean = false
    private var animateRemoveModeTransition: Boolean = false

    fun updateRemoveMode(enabled: Boolean) {
        if (removeMode == enabled) return
        removeMode = enabled
        animateRemoveModeTransition = true
        if (itemCount > 0) {
            notifyItemRangeChanged(0, itemCount, RemoveModePayload)
        } else {
            animateRemoveModeTransition = false
        }
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemSearchHistoryBinding> =
        ViewBindingViewHolder(RvItemSearchHistoryBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemSearchHistoryBinding>,
        position: Int,
        item: String?,
        payloads: List<Any>,
    ) {
        if (payloads.isNotEmpty() && item != null) {
            bindRemoveBadge(holder, animate = animateRemoveModeTransition)
            return
        }
        super.onBindViewHolder(holder, position, item, payloads)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemSearchHistoryBinding>,
        position: Int,
        item: String?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvKey.text = item
        bindRemoveBadge(holder, animate = animateRemoveModeTransition)

        holder.itemView.setOnClickListener {
            if (!removeMode) {
                onItemClick(item)
            }
        }
        holder.itemView.setOnLongClickListener {
            onItemLongClick()
            true
        }
        b.ivRemove.setOnClickListener {
            if (removeMode) {
                onRemoveClick(item)
            }
        }
    }

    private fun bindRemoveBadge(
        holder: ViewBindingViewHolder<RvItemSearchHistoryBinding>,
        animate: Boolean,
    ) {
        val ivRemove = holder.binding.ivRemove
        ivRemove.clearAnimation()
        if (!animate) {
            ivRemove.isInvisible = !removeMode
            return
        }
        val from = if (removeMode) 0f else 1f
        val to = if (removeMode) 1f else 0f
        val anim = ScaleAnimation(
            from, to, from, to,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f,
        ).apply {
            duration = 300L
            setAnimationListener(object : Animation.AnimationListener {
                override fun onAnimationStart(animation: Animation?) {
                    if (removeMode) ivRemove.visibility = View.VISIBLE
                }

                override fun onAnimationEnd(animation: Animation?) {
                    animateRemoveModeTransition = false
                    ivRemove.isInvisible = !removeMode
                }

                override fun onAnimationRepeat(animation: Animation?) = Unit
            })
        }
        ivRemove.startAnimation(anim)
    }
}
