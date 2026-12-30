package per.goweii.wanandroid.feature.mine.adapter

import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.domain.model.wan.UserCoinModel
import com.chad.library.adapter4.BaseQuickAdapter
import androidx.core.content.ContextCompat
import android.widget.ProgressBar
import android.view.animation.DecelerateInterpolator
import android.util.TypedValue
import android.graphics.drawable.ColorDrawable
import android.graphics.Color
import android.content.Context
import android.animation.ValueAnimator
import android.view.LayoutInflater
import android.animation.Animator
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ItemCoinPodiumBinding
import per.goweii.wanandroid.databinding.ItemCoinRankBinding
import per.goweii.wanandroid.feature.mine.viewmodel.CoinStatsCalculator

sealed interface CoinRankRow {
    data class Podium(
        val first: UserCoinModel,
        val second: UserCoinModel?,
        val third: UserCoinModel?,
    ) : CoinRankRow

    data class Entry(
        val rankIndex: Int,
        val user: UserCoinModel,
        val isFirstInGroup: Boolean,
        val isLastInGroup: Boolean,
    ) : CoinRankRow
}

private object CoinRankRowDiff : DiffUtil.ItemCallback<CoinRankRow>() {
    override fun areItemsTheSame(oldItem: CoinRankRow, newItem: CoinRankRow): Boolean =
        when {
            oldItem is CoinRankRow.Podium && newItem is CoinRankRow.Podium -> true
            oldItem is CoinRankRow.Entry && newItem is CoinRankRow.Entry ->
                oldItem.user.userId == newItem.user.userId
            else -> false
        }

    override fun areContentsTheSame(oldItem: CoinRankRow, newItem: CoinRankRow): Boolean =
        oldItem == newItem
}

/**
 * 积分排行榜适配器（完全匹配 `m3_coin/screen.png`：前 3 名三列领奖台 + 第 4 名起分组圆角卡片）。
 */
class CoinRankAdapter(
    private val onItemClick: (UserCoinModel) -> Unit,
) : ListAdapter<CoinRankRow, RecyclerView.ViewHolder>(CoinRankRowDiff) {

    fun submitRankUsers(users: List<UserCoinModel>) {
        if (users.isEmpty()) {
            submitList(emptyList())
            return
        }
        val rows = ArrayList<CoinRankRow>(users.size)
        rows.add(
            CoinRankRow.Podium(
                first = users[0],
                second = users.getOrNull(1),
                third = users.getOrNull(2),
            ),
        )
        if (users.size > 3) {
            val rest = users.subList(3, users.size)
            rest.forEachIndexed { idx, user ->
                rows.add(
                    CoinRankRow.Entry(
                        rankIndex = idx + 4,
                        user = user,
                        isFirstInGroup = idx == 0,
                        isLastInGroup = idx == rest.lastIndex,
                    ),
                )
            }
        }
        submitList(rows)
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position) as CoinRankRow) {
        is CoinRankRow.Podium -> VIEW_TYPE_PODIUM
        is CoinRankRow.Entry -> VIEW_TYPE_ENTRY
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_PODIUM -> PodiumViewHolder(ItemCoinPodiumBinding.inflate(inflater, parent, false))
            else -> EntryViewHolder(ItemCoinRankBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row: CoinRankRow = getItem(position)) {
            is CoinRankRow.Podium -> (holder as PodiumViewHolder).bind(row, onItemClick)
            is CoinRankRow.Entry -> (holder as EntryViewHolder).bind(row, onItemClick)
        }
    }

    private class PodiumViewHolder(
        private val b: ItemCoinPodiumBinding,
    ) : RecyclerView.ViewHolder(b.root) {
        fun bind(row: CoinRankRow.Podium, onClick: (UserCoinModel) -> Unit) {
            b.tvFirstName.text = row.first.username
            b.tvFirstCoin.text = CoinStatsCalculator.formatNumber(row.first.coinCount)
            b.cardFirst.setOnClickListener { onClick(row.first) }

            val second = row.second
            b.cardSecond.isVisible = second != null
            if (second != null) {
                b.tvSecondName.text = second.username
                b.tvSecondCoin.text = CoinStatsCalculator.formatNumber(second.coinCount)
                b.cardSecond.setOnClickListener { onClick(second) }
            }

            val third = row.third
            b.cardThird.isVisible = third != null
            if (third != null) {
                b.tvThirdName.text = third.username
                b.tvThirdCoin.text = CoinStatsCalculator.formatNumber(third.coinCount)
                b.cardThird.setOnClickListener { onClick(third) }
            }
        }
    }

    private class EntryViewHolder(
        private val b: ItemCoinRankBinding,
    ) : RecyclerView.ViewHolder(b.root) {
        fun bind(row: CoinRankRow.Entry, onClick: (UserCoinModel) -> Unit) {
            val bgRes = when {
                row.isFirstInGroup && row.isLastInGroup -> R.drawable.bg_group_card_single
                row.isFirstInGroup -> R.drawable.bg_group_card_top
                row.isLastInGroup -> R.drawable.bg_group_card_bottom
                else -> R.drawable.bg_group_card_mid
            }
            b.llRowRoot.setBackgroundResource(bgRes)
            b.vDivider.isVisible = !row.isLastInGroup
            b.tvIndex.text = row.rankIndex.toString()
            b.tvUserName.text = row.user.username
            b.tvCoinCount.text = CoinStatsCalculator.formatNumber(row.user.coinCount)
            b.llRowContent.setOnClickListener { onClick(row.user) }
        }
    }

    private companion object {
        const val VIEW_TYPE_PODIUM = 0
        const val VIEW_TYPE_ENTRY = 1
    }
}
