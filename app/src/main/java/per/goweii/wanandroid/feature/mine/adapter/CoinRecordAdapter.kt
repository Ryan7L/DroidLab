package per.goweii.wanandroid.feature.mine.adapter

import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.domain.model.wan.CoinRecordModel
import com.chad.library.adapter4.BaseQuickAdapter
import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.ItemCoinRecordBinding

data class CoinRecordRow(
    val record: CoinRecordModel,
    val isFirstInGroup: Boolean,
    val isLastInGroup: Boolean,
)

private object CoinRecordRowDiff : DiffUtil.ItemCallback<CoinRecordRow>() {
    override fun areItemsTheSame(oldItem: CoinRecordRow, newItem: CoinRecordRow): Boolean =
        oldItem.record.id == newItem.record.id

    override fun areContentsTheSame(oldItem: CoinRecordRow, newItem: CoinRecordRow): Boolean =
        oldItem == newItem
}

/**
 * 积分明细列表适配器（分组圆角卡片 + TertiaryContainer `+N` 胶囊，与 `m3_coin` / `m3_coin_rank_svg` 一致）。
 */
class CoinRecordAdapter :
    ListAdapter<CoinRecordRow, CoinRecordAdapter.RecordViewHolder>(CoinRecordRowDiff) {

    fun submitRecords(records: List<CoinRecordModel>) {
        if (records.isEmpty()) {
            submitList(emptyList())
            return
        }
        val rows = records.mapIndexed { idx, record ->
            CoinRecordRow(
                record = record,
                isFirstInGroup = idx == 0,
                isLastInGroup = idx == records.lastIndex,
            )
        }
        submitList(rows)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecordViewHolder =
        RecordViewHolder(
            ItemCoinRecordBinding.inflate(LayoutInflater.from(parent.context), parent, false),
        )

    override fun onBindViewHolder(holder: RecordViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class RecordViewHolder(
        private val b: ItemCoinRecordBinding,
    ) : RecyclerView.ViewHolder(b.root) {

        @SuppressLint("SetTextI18n")
        fun bind(row: CoinRecordRow) {
            val bgRes = when {
                row.isFirstInGroup && row.isLastInGroup -> R.drawable.bg_group_card_single
                row.isFirstInGroup -> R.drawable.bg_group_card_top
                row.isLastInGroup -> R.drawable.bg_group_card_bottom
                else -> R.drawable.bg_group_card_mid
            }
            b.llRowRoot.setBackgroundResource(bgRes)
            b.vDivider.isVisible = !row.isLastInGroup
            b.tvCoinCount.text = "+${row.record.coinCount}"
            b.tvTitle.text = row.record.title
            b.tvTime.text = row.record.time
        }
    }
}
