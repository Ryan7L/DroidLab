package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.domain.model.wan.CollectedArticleModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.adapter.bindArticleCard
import per.goweii.wanandroid.ui.adapter.bindArticleCardCollection
import per.goweii.wanandroid.databinding.RvItemArticleBinding
import per.goweii.wanandroid.core.router.UrlOpenUtils

private object UncollectPayload

internal object CollectedArticleDiffCallback : DiffUtil.ItemCallback<CollectedArticleModel>() {
    override fun areItemsTheSame(oldItem: CollectedArticleModel, newItem: CollectedArticleModel): Boolean =
        oldItem.collectId == newItem.collectId

    override fun areContentsTheSame(oldItem: CollectedArticleModel, newItem: CollectedArticleModel): Boolean =
        oldItem == newItem
}

/**
 * 我的收藏-文章列表适配器（BRVAH 4 + ViewBinding，复用公共 `bindArticleCard` 渲染逻辑）。
 */
class CollectedArticleAdapter(
    private val onUncollect: (CollectedArticleModel) -> Unit,
) : BaseQuickAdapter<CollectedArticleModel, ViewBindingViewHolder<RvItemArticleBinding>>(CollectedArticleDiffCallback) {

    private var pendingUncollectIds: Set<Int> = emptySet()

    fun restoreCollection(collectId: Int) {
        val index = items.indexOfFirst { it.collectId == collectId }
        if (index >= 0) notifyItemChanged(index, UncollectPayload)
    }

    fun submitCollected(list: List<CollectedArticleModel>, uncollectingIds: Set<Int>) {
        submitList(list) {
            if (pendingUncollectIds == uncollectingIds) return@submitList
            val changed = (pendingUncollectIds + uncollectingIds) - (pendingUncollectIds intersect uncollectingIds)
            pendingUncollectIds = uncollectingIds
            items.forEachIndexed { index, item ->
                if (item.collectId in changed) notifyItemChanged(index, UncollectPayload)
            }
        }
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemArticleBinding> =
        ViewBindingViewHolder(RvItemArticleBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemArticleBinding>,
        position: Int,
        item: CollectedArticleModel?,
        payloads: List<Any>,
    ) {
        if (item != null && payloads.isNotEmpty() && payloads.all { it === UncollectPayload }) {
            bindArticleCardCollection(
                binding = holder.binding,
                item = item.article,
                pendingTarget = if (item.collectId in pendingUncollectIds) false else null,
                onRootClick = { ctx -> openCollectedArticle(ctx, item) },
                onCollect = { onUncollect(item) },
            )
            return
        }
        super.onBindViewHolder(holder, position, item, payloads)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemArticleBinding>,
        position: Int,
        item: CollectedArticleModel?,
    ) {
        item ?: return
        bindArticleCard(
            binding = holder.binding,
            item = item.article,
            pendingTarget = if (item.collectId in pendingUncollectIds) false else null,
            onRootClick = { ctx -> openCollectedArticle(ctx, item) },
            onCollect = { onUncollect(item) },
        )
    }

    private fun openCollectedArticle(context: Context, item: CollectedArticleModel) {
        UrlOpenUtils.with(item.article.url)
            .articleId(item.originId)
            .collectId(item.collectId)
            .title(item.article.title)
            .collected(true)
            .author(item.article.author.orEmpty())
            .userId(item.article.userId)
            .open(context)
    }
}
