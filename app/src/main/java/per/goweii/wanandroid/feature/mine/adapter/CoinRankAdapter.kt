package per.goweii.wanandroid.feature.mine.adapter

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ProgressBar
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.domain.model.wan.UserCoinModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.RvItemCoinRankBinding

internal object CoinRankDiffCallback : DiffUtil.ItemCallback<UserCoinModel>() {
    override fun areItemsTheSame(oldItem: UserCoinModel, newItem: UserCoinModel): Boolean =
        oldItem.userId == newItem.userId

    override fun areContentsTheSame(oldItem: UserCoinModel, newItem: UserCoinModel): Boolean =
        oldItem == newItem
}

/**
 * 积分排行榜适配器（BRVAH 4 + ViewBinding，完整保留前三名奖牌图标、字号颜色与 1000ms 进度条动画）。
 */
class CoinRankAdapter(
    private val onItemClick: (UserCoinModel) -> Unit,
) : BaseQuickAdapter<UserCoinModel, ViewBindingViewHolder<RvItemCoinRankBinding>>(CoinRankDiffCallback) {

    var maxCoinCount: Int = 0
    private val animatedUserIds = hashSetOf<Int>()

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemCoinRankBinding> =
        ViewBindingViewHolder(RvItemCoinRankBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemCoinRankBinding>,
        position: Int,
        item: UserCoinModel?,
    ) {
        item ?: return
        val b = holder.binding
        val maxVal = maxCoinCount.coerceAtLeast(item.coinCount).coerceAtLeast(1)
        b.pb.max = maxVal * PROGRESS_SCALE
        cancelProgressAnim(b.pb)
        if (animatedUserIds.add(item.userId)) {
            startProgressAnim(b.pb, item.coinCount)
        } else {
            b.pb.progress = item.coinCount * PROGRESS_SCALE
        }

        val rankIndex = position + 1
        val ctx = b.tvIndex.context
        b.tvIndex.text = rankIndex.toString()
        b.tvUserName.text = item.username
        b.tvCoinCount.text = item.coinCount.toString()

        when (rankIndex) {
            1 -> {
                b.ivIndex.setImageResource(R.drawable.ic_rank_1)
                b.tvIndex.setTextColor(ContextCompat.getColor(ctx, R.color.rank_gold))
                b.tvIndex.setTextSize(TypedValue.COMPLEX_UNIT_PX, ctx.resources.getDimension(R.dimen.text_auxiliary))
            }

            2 -> {
                b.ivIndex.setImageResource(R.drawable.ic_rank_2)
                b.tvIndex.setTextColor(ContextCompat.getColor(ctx, R.color.rank_silver))
                b.tvIndex.setTextSize(TypedValue.COMPLEX_UNIT_PX, ctx.resources.getDimension(R.dimen.text_auxiliary))
            }

            3 -> {
                b.ivIndex.setImageResource(R.drawable.ic_rank_3)
                b.tvIndex.setTextColor(ContextCompat.getColor(ctx, R.color.rank_bronze))
                b.tvIndex.setTextSize(TypedValue.COMPLEX_UNIT_PX, ctx.resources.getDimension(R.dimen.text_auxiliary))
            }

            else -> {
                b.ivIndex.setImageDrawable(ColorDrawable(Color.TRANSPARENT))
                b.tvIndex.setTextColor(b.tvIndex.themeColor(R.attr.colorTextSecondary))
                b.tvIndex.setTextSize(TypedValue.COMPLEX_UNIT_PX, ctx.resources.getDimension(R.dimen.text_content))
            }
        }

        holder.itemView.setOnClickListener { onItemClick(item) }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        @Suppress("UNCHECKED_CAST")
        val vbHolder = holder as? ViewBindingViewHolder<RvItemCoinRankBinding>
        vbHolder?.binding?.pb?.let(::cancelProgressAnim)
        super.onViewRecycled(holder)
    }

    private fun startProgressAnim(pb: ProgressBar, target: Int) {
        val animator = ValueAnimator.ofInt(0, target).apply {
            duration = 1000L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                pb.progress = (anim.animatedValue as Int) * PROGRESS_SCALE
            }
        }
        pb.tag = animator
        animator.start()
    }

    private fun cancelProgressAnim(pb: ProgressBar) {
        (pb.tag as? Animator)?.cancel()
        pb.tag = null
    }

    private companion object {
        const val PROGRESS_SCALE = 1000
    }
}
