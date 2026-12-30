package per.goweii.wanandroid.feature.mine.adapter

import per.goweii.wanandroid.core.router.UrlOpener
import android.content.Context
import per.goweii.wanandroid.databinding.ItemArticleBinding
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.databinding.ItemMyShareArticleBinding
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.adapter.ArticleCollectPayloadHelper
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.widget.NestedSwipeLayout
import per.goweii.wanandroid.ui.widget.SwipeGroup

private object ShareCollectPayload

internal object MineShareArticleDiffCallback : DiffUtil.ItemCallback<ArticleModel>() {
    override fun areItemsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean =
        oldItem == newItem

    override fun getChangePayload(oldItem: ArticleModel, newItem: ArticleModel): Any? =
        ArticleCollectPayloadHelper.collectChangePayload(oldItem, newItem, ShareCollectPayload)
}

/**
 * 我的分享文章适配器（M3 设计对齐版：审核状态徽章 + 等宽 URL + 内联删除胶囊 + 侧滑删除 + 收藏切换）。
 */
class MyShareAdapter(
    private val onCollect: (ArticleModel, Boolean) -> Unit,
    private val onDelete: (ArticleModel) -> Unit,
) : BaseQuickAdapter<ArticleModel, ViewBindingViewHolder<ItemMyShareArticleBinding>>(MineShareArticleDiffCallback) {

    private val collectHelper = ArticleCollectPayloadHelper(ShareCollectPayload)
    private val swipeGroup = SwipeGroup()

    fun closeAll(exclude: NestedSwipeLayout? = null) {
        swipeGroup.closeAll(except = exclude, smooth = true)
    }

    fun restoreCollection(articleId: Int) {
        collectHelper.positionsOf(items, articleId).forEach { index ->
            notifyItemChanged(index, collectHelper.payload)
        }
    }

    fun submitArticles(articles: List<ArticleModel>, collecting: Map<Int, Boolean>) {
        submitList(articles) {
            collectHelper.diffPendingPositions(items, collecting).forEach { index ->
                notifyItemChanged(index, collectHelper.payload)
            }
        }
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        swipeGroup.attachToRecyclerView(recyclerView)
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        swipeGroup.detachFromRecyclerView(recyclerView)
        super.onDetachedFromRecyclerView(recyclerView)
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemMyShareArticleBinding> {
        val binding = ItemMyShareArticleBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.swipeGroup = swipeGroup
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemMyShareArticleBinding>,
        position: Int,
        item: ArticleModel?,
        payloads: List<Any>,
    ) {
        if (item != null && collectHelper.isCollectPayloadOnly(payloads)) {
            bindCollectState(holder.binding, item)
            return
        }
        super.onBindViewHolder(holder, position, item, payloads)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemMyShareArticleBinding>,
        position: Int,
        item: ArticleModel?,
    ) {
        item ?: return
        val b = holder.binding
        b.sl.close(smooth = false)

        val isPassed = item.audit != 0
        b.tvStatusBadge.setText(if (isPassed) R.string.share_badge_passed else R.string.share_badge_pending)
        b.tvStatusBadge.setBackgroundResource(
            if (isPassed) R.drawable.bg_chip_tonal else R.drawable.bg_chip_neutral,
        )
        b.tvStatusBadge.setTextColor(
            b.tvStatusBadge.themeColor(
                if (isPassed) {
                    com.google.android.material.R.attr.colorOnPrimaryContainer
                } else {
                    com.google.android.material.R.attr.colorOnSurfaceVariant
                },
            ),
        )

        b.tvTime.text = item.publishDate
        b.tvTitle.text = item.title
        b.tvLink.isVisible = item.url.isNotBlank()
        b.tvLink.text = item.url

        val chapterText = listOfNotNull(item.superChapterName, item.chapterName)
            .filter(String::isNotBlank)
            .joinToString(" · ")
        b.tvMeta.text = chapterText.ifBlank { item.author.orEmpty() }

        bindCollectState(b, item)

        val deleteAction: (android.view.View) -> Unit = {
            closeAll()
            onDelete(item)
        }
        b.tvDelete.setOnClickListener(deleteAction)
        b.btnDeletePill.setOnClickListener(deleteAction)
    }

    private fun bindCollectState(b: ItemMyShareArticleBinding, item: ArticleModel) {
        val pendingTarget = collectHelper.pendingTarget(item.id)
        val checked = pendingTarget ?: item.isCollect
        b.btnCollect.isEnabled = pendingTarget == null
        b.btnCollect.setImageResource(
            if (checked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border,
        )
        val tintColor = b.btnCollect.themeColor(
            if (checked) {
                androidx.appcompat.R.attr.colorPrimary
            } else {
                com.google.android.material.R.attr.colorOnSurfaceVariant
            },
        )
        b.btnCollect.imageTintList = ColorStateList.valueOf(tintColor)
        b.btnCollect.setOnClickListener { onCollect(item, !checked) }
        b.cardArticle.setOnClickListener { v ->
            closeAll()
            UrlOpener.with(item).open(v.context)
        }
    }
}
