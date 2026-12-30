package per.goweii.wanandroid.feature.home.adapter

import androidx.core.view.isVisible
import android.content.Context
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.ScaleAnimation
import androidx.core.view.isInvisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.databinding.ItemSearchHistoryBinding

internal object SearchHistoryDiffCallback : DiffUtil.ItemCallback<String>() {
    override fun areItemsTheSame(oldItem: String, newItem: String): Boolean = oldItem == newItem
    override fun areContentsTheSame(oldItem: String, newItem: String): Boolean = oldItem == newItem
}

private object RemoveModePayload

/**
 * 搜索历史流式标签适配器（M3 描边芯片 + 长按切换删除模式与 300ms 缩放角标动效）。
 */
class SearchHistoryAdapter(
    private val onItemClick: (String) -> Unit,
    private val onItemLongClick: () -> Unit,
    private val onRemoveClick: (String) -> Unit,
) : BaseQuickAdapter<String, ViewBindingViewHolder<ItemSearchHistoryBinding>>(SearchHistoryDiffCallback) {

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
    ): ViewBindingViewHolder<ItemSearchHistoryBinding> =
        ViewBindingViewHolder(
            ItemSearchHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false),
        )

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemSearchHistoryBinding>,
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
        holder: ViewBindingViewHolder<ItemSearchHistoryBinding>,
        position: Int,
        item: String?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvKey.text = item
        bindRemoveBadge(holder, animate = animateRemoveModeTransition)

        b.tvKey.setOnClickListener {
            if (!removeMode) {
                onItemClick(item)
            }
        }
        b.tvKey.setOnLongClickListener {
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
        holder: ViewBindingViewHolder<ItemSearchHistoryBinding>,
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
                    if (removeMode) ivRemove.isVisible = true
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
