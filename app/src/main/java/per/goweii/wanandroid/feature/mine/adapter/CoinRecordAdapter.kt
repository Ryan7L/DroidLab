package per.goweii.wanandroid.feature.mine.adapter

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.domain.model.wan.CoinRecordModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemCoinRecordBinding

internal object CoinRecordDiffCallback : DiffUtil.ItemCallback<CoinRecordModel>() {
    override fun areItemsTheSame(oldItem: CoinRecordModel, newItem: CoinRecordModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: CoinRecordModel, newItem: CoinRecordModel): Boolean =
        oldItem == newItem
}

/**
 * 积分明细列表适配器（BRVAH 4 + ViewBinding，完整保留 `rv_item_coin_record.xml` 样式）。
 */
class CoinRecordAdapter :
    BaseQuickAdapter<CoinRecordModel, ViewBindingViewHolder<RvItemCoinRecordBinding>>(CoinRecordDiffCallback) {

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemCoinRecordBinding> =
        ViewBindingViewHolder(RvItemCoinRecordBinding.inflate(LayoutInflater.from(context), parent, false))

    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemCoinRecordBinding>,
        position: Int,
        item: CoinRecordModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.tvCoinCount.text = "+${item.coinCount}"
        b.tvTitle.text = item.title
        b.tvTime.text = item.time
    }
}
