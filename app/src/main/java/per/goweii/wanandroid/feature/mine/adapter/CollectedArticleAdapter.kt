package per.goweii.wanandroid.feature.mine.adapter

import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.databinding.ItemArticleBinding
import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.DiffUtil
import coil3.dispose
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ext.removeAllBlank
import per.goweii.wanandroid.databinding.ItemCollectedArticleBinding
import per.goweii.wanandroid.domain.model.wan.CollectedArticleModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder

private object UncollectPayload

internal object CollectedArticleDiffCallback : DiffUtil.ItemCallback<CollectedArticleModel>() {
    override fun areItemsTheSame(oldItem: CollectedArticleModel, newItem: CollectedArticleModel): Boolean =
        oldItem.collectId == newItem.collectId

    override fun areContentsTheSame(oldItem: CollectedArticleModel, newItem: CollectedArticleModel): Boolean =
        oldItem == newItem
}

/**
 * 我的收藏-文章列表适配器（M3 独立卡片样式，不影响未迁移页面的公共文章卡片）。
 */
class CollectedArticleAdapter(
    private val onUncollect: (CollectedArticleModel) -> Unit,
) : BaseQuickAdapter<CollectedArticleModel, ViewBindingViewHolder<ItemCollectedArticleBinding>>(
    CollectedArticleDiffCallback,
) {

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
    ): ViewBindingViewHolder<ItemCollectedArticleBinding> =
        ViewBindingViewHolder(
            ItemCollectedArticleBinding.inflate(LayoutInflater.from(context), parent, false),
        )

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemCollectedArticleBinding>,
        position: Int,
        item: CollectedArticleModel?,
        payloads: List<Any>,
    ) {
        if (item != null && payloads.isNotEmpty() && payloads.all { it === UncollectPayload }) {
            bindCollectState(holder.binding, item)
            return
        }
        super.onBindViewHolder(holder, position, item, payloads)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemCollectedArticleBinding>,
        position: Int,
        item: CollectedArticleModel?,
    ) {
        item ?: return
        val b = holder.binding
        val article = item.article
        val cover = article.coverImg
        b.ivImg.isVisible = !cover.isNullOrBlank()
        if (cover.isNullOrBlank()) {
            b.ivImg.dispose()
            b.ivImg.setImageDrawable(null)
        } else {
            ImageLoader.image(b.ivImg, cover)
        }
        b.tvTitle.text = article.title
        val desc = article.desc?.removeAllBlank(2).orEmpty()
        b.tvDesc.isVisible = desc.isNotBlank()
        b.tvDesc.text = desc

        val meta = listOfNotNull(
            article.author?.takeIf(String::isNotBlank),
            article.publishDate?.takeIf(String::isNotBlank),
        ).joinToString(" · ")
        b.tvMeta.isVisible = meta.isNotBlank()
        b.tvMeta.text = meta

        val chapter = listOfNotNull(article.superChapterName, article.chapterName)
            .filter(String::isNotBlank)
            .joinToString(" · ")
        b.tvChapter.isVisible = chapter.isNotBlank()
        b.tvChapter.text = chapter

        bindCollectState(b, item)
    }

    private fun bindCollectState(b: ItemCollectedArticleBinding, item: CollectedArticleModel) {
        val uncollecting = item.collectId in pendingUncollectIds
        b.btnCollect.isEnabled = !uncollecting
        b.btnCollect.alpha = if (uncollecting) 0.45f else 1f
        val iconRes = if (uncollecting) R.drawable.ic_favorite_border else R.drawable.ic_favorite_filled
        val sizePx = (14f * b.btnCollect.resources.displayMetrics.density).toInt()
        val drawable = ContextCompat.getDrawable(b.btnCollect.context, iconRes)?.mutate()?.apply {
            setBounds(0, 0, sizePx, sizePx)
        }
        b.btnCollect.setCompoundDrawablesRelative(drawable, null, null, null)
        val tintColor = b.btnCollect.themeColor(
            if (uncollecting) {
                com.google.android.material.R.attr.colorOnSurfaceVariant
            } else {
                androidx.appcompat.R.attr.colorError
            },
        )
        TextViewCompat.setCompoundDrawableTintList(b.btnCollect, ColorStateList.valueOf(tintColor))
        b.btnCollect.setTextColor(tintColor)
        b.btnCollect.setOnClickListener { onUncollect(item) }
        b.cardArticle.setOnClickListener { v -> openCollectedArticle(v.context, item) }
    }

    private fun openCollectedArticle(context: Context, item: CollectedArticleModel) {
        UrlOpener.with(item.article)
            .articleId(item.originId)
            .collectId(item.collectId)
            .collected(true)
            .open(context)
    }
}
