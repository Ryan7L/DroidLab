package per.goweii.wanandroid.feature.explore.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.config.DailyNewsPlatform
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.ItemDailyNewsBinding
import per.goweii.wanandroid.domain.model.trending.DailyNewsModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import java.text.NumberFormat
import java.util.Locale

internal object DailyNewsDiffCallback : DiffUtil.ItemCallback<DailyNewsModel>() {
    override fun areItemsTheSame(oldItem: DailyNewsModel, newItem: DailyNewsModel): Boolean =
        oldItem.url == newItem.url && oldItem.title == newItem.title
    
    override fun areContentsTheSame(oldItem: DailyNewsModel, newItem: DailyNewsModel): Boolean =
        oldItem == newItem
}

/**
 * 发现页每日热榜列表适配器（M3 聚合分组卡片 + Top 1~3 暖色排名徽章 + 热度展示）。
 */
class DailyNewsAdapter(
    private val onItemClick: (DailyNewsModel) -> Unit,
) : BaseQuickAdapter<DailyNewsModel, ViewBindingViewHolder<ItemDailyNewsBinding>>(
    DailyNewsDiffCallback
) {
    
    var currentPlatform: DailyNewsPlatform = DailyNewsPlatform.JUEJIN
    
    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemDailyNewsBinding> =
        ViewBindingViewHolder(
            ItemDailyNewsBinding.inflate(LayoutInflater.from(parent.context), parent, false),
        )
    
    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemDailyNewsBinding>,
        position: Int,
        item: DailyNewsModel?,
    ) {
        item ?: return
        val b = holder.binding
        val ctx = b.root.context
        val total = items.size
        
        // 聚合卡片圆角背景（单条 / 首条 / 中间 / 末条）
        val bgRes = when {
            total <= 1 -> R.drawable.bg_group_card_single
            position == 0 -> R.drawable.bg_group_card_top
            position == total - 1 -> R.drawable.bg_group_card_bottom
            else -> R.drawable.bg_group_card_mid
        }
        b.llCardRoot.setBackgroundResource(bgRes)
        b.vDivider.isVisible = position < total - 1
        
        // 排名徽章（优先使用接口 rank，缺省按列表序号 1-based）
        val rankNum = item.rank ?: (position + 1)
        b.tvRank.text = rankNum.toString()
        val isTopThree = rankNum in 1..3
        b.tvRank.setBackgroundResource(
            if (isTopThree) R.drawable.bg_qa_chip_tertiary else R.drawable.bg_chip_neutral,
        )
        b.tvRank.setTextColor(
            b.tvRank.themeColor(
                if (isTopThree) {
                    com.google.android.material.R.attr.colorOnTertiaryContainer
                } else {
                    com.google.android.material.R.attr.colorOnSurfaceVariant
                },
            ),
        )
        
        b.tvTitle.text = item.title
        
        val summary = item.content.trim()
        val showSummary = summary.isNotEmpty() && summary != item.title.trim()
        b.tvSummary.isVisible = showSummary
        if (showSummary) {
            b.tvSummary.text = summary
        }
        
        val platform = DailyNewsPlatform.fromCodeOrNull(item.source)
        val sourceLabel = when {
            platform != null -> platform.platformName
            item.source.isNotBlank() -> item.source
            else -> currentPlatform.platformName
        }
        val shortTime = formatShortTime(item.publishTime)
        b.tvMeta.text = if (shortTime.isNotEmpty()) "$sourceLabel · $shortTime" else sourceLabel
        
        val formattedHeat = formatHeat(item.score)
        b.tvHeat.isVisible = formattedHeat.isNotEmpty()
        if (formattedHeat.isNotEmpty()) {
            b.tvHeat.text = ctx.getString(R.string.explore_heat_fmt, formattedHeat)
        }
        
        b.llRow.setOnClickListener { onItemClick(item) }
    }
    
    private fun formatShortTime(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        // 形如 "2026-12-29 07:31:47" 时简化为 "12-29 07:31"
        val match = ISO_DATETIME_REGEX.matchEntire(trimmed)
        if (match != null) {
            return "${match.groupValues[1]} ${match.groupValues[2]}"
        }
        return trimmed
    }
    
    private fun formatHeat(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val num = trimmed.toLongOrNull() ?: return trimmed
        return when {
            num >= 100_000 -> String.format(Locale.US, "%.1fk", num / 1000.0)
            num >= 10_000 -> String.format(Locale.US, "%.1fk", num / 1000.0)
            else -> NumberFormat.getIntegerInstance(Locale.US).format(num)
        }
    }
    
    private companion object {
        val ISO_DATETIME_REGEX = Regex("^\\d{4}-(\\d{2}-\\d{2})\\s+(\\d{2}:\\d{2})(?::\\d{2})?$")
    }
}
