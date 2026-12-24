package per.goweii.wanandroid.feature.explore.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.domain.model.trending.DailyNewsModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.databinding.RvItemArticleBinding
import per.goweii.wanandroid.feature.explore.DailyNewsPlatform

internal object DailyNewsDiffCallback : DiffUtil.ItemCallback<DailyNewsModel>() {
    override fun areItemsTheSame(oldItem: DailyNewsModel, newItem: DailyNewsModel): Boolean =
        oldItem.url == newItem.url

    override fun areContentsTheSame(oldItem: DailyNewsModel, newItem: DailyNewsModel): Boolean =
        oldItem == newItem
}

/**
 * 发现页每日热榜列表适配器（BRVAH 4 + ViewBinding，100% 保留 `rv_item_article.xml` 样式与控件显隐）。
 */
class DailyNewsAdapter(
    private val onItemClick: (DailyNewsModel) -> Unit,
) : BaseQuickAdapter<DailyNewsModel, ViewBindingViewHolder<RvItemArticleBinding>>(DailyNewsDiffCallback) {

    var currentPlatform: DailyNewsPlatform = DailyNewsPlatform.JUEJIN

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemArticleBinding> =
        ViewBindingViewHolder(RvItemArticleBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemArticleBinding>,
        position: Int,
        item: DailyNewsModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.llChapter.isVisible = false
        b.llTop.isVisible = false
        b.tvChapterName.isVisible = false
        b.cvCollect.isVisible = false
        b.tvTop.isVisible = true
        b.tvNew.isVisible = true
        b.tvTag.isVisible = false
        b.ivImg.isVisible = false
        b.tvDesc.isVisible = false

        val platform = DailyNewsPlatform.fromCodeOrNull(item.source)
        b.tvAuthor.text = when {
            platform != null -> platform.platformName
            item.source.isNotBlank() -> item.source
            else -> currentPlatform.platformName
        }

        b.tvTime.isVisible = true
        b.tvTime.text = item.publishTime
        b.tvTitle.text = item.title

        holder.itemView.setOnClickListener { onItemClick(item) }
    }
}
