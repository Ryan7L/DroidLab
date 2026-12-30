package per.goweii.wanandroid.ui.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import coil3.dispose
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.image.ImageLoader
import per.goweii.wanandroid.core.router.ArticleCardRouter
import per.goweii.wanandroid.core.theme.themeColor
import per.goweii.wanandroid.core.ext.removeAllBlank
import per.goweii.wanandroid.databinding.ItemArticleBinding
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.feature.knowledge.activity.KnowledgeArticleActivity
import per.goweii.wanandroid.ui.motion.renderArticleCollect
import kotlin.math.roundToInt

private object M3ArticleCollectPayload

internal object ArticleDiffCallback : DiffUtil.ItemCallback<ArticleModel>() {
    override fun areItemsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean =
        oldItem.id == newItem.id && oldItem.isTop == newItem.isTop

    override fun areContentsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean =
        oldItem == newItem

    override fun getChangePayload(oldItem: ArticleModel, newItem: ArticleModel): Any? =
        ArticleCollectPayloadHelper.collectChangePayload(oldItem, newItem, M3ArticleCollectPayload)
}

/**
 * 跨模块共享的 M3 通用文章卡片适配器（基于 `item_article.xml`）：
 * - 统一承载首页、广场、体系文章、分享人主页（以及后续迁移的探索、搜索等）的文章列表；
 * - 支持置顶主色描边高亮、可选封面缩略图与摘要、纯文字作者热区、去重分类/标签胶囊及防闭包错位的收藏局部刷新动效。
 */
class ArticleAdapter(
    private val showAuthor: Boolean = true,
    private val enableCategoryClick: Boolean = true,
    private val onCollect: (ArticleModel, Boolean) -> Unit,
) : BaseQuickAdapter<ArticleModel, ViewBindingViewHolder<ItemArticleBinding>>(
    ArticleDiffCallback,
) {

    private data class ChipEntry(
        val label: String,
        val onClick: ((Context) -> Unit)?,
    )

    private val collectHelper = ArticleCollectPayloadHelper(M3ArticleCollectPayload)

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

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<ItemArticleBinding> =
        ViewBindingViewHolder(
            ItemArticleBinding.inflate(LayoutInflater.from(parent.context), parent, false),
        )

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemArticleBinding>,
        position: Int,
        item: ArticleModel?,
        payloads: List<Any>,
    ) {
        if (item != null && collectHelper.isCollectPayloadOnly(payloads)) {
            bindCollectState(holder.binding, item, animate = true)
            bindOpenDetail(holder.binding, item)
            return
        }
        super.onBindViewHolder(holder, position, item, payloads)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemArticleBinding>,
        position: Int,
        item: ArticleModel?,
    ) {
        item ?: return
        val b = holder.binding
        val ctx = b.root.context
        val density = ctx.resources.displayMetrics.density

        // 置顶文章突出主色细描边，其余保持 outlineVariant。
        b.cardArticle.strokeColor = b.cardArticle.themeColor(
            if (item.isTop) {
                androidx.appcompat.R.attr.colorPrimary
            } else {
                com.google.android.material.R.attr.colorOutlineVariant
            },
        )
        b.cardArticle.strokeWidth = (if (item.isTop) 1.25f else 1f).let { (it * density).roundToInt().coerceAtLeast(1) }

        val author = if (showAuthor) item.author?.trim()?.takeIf(String::isNotEmpty) else null
        val time = item.publishDate?.trim().orEmpty()
        b.tvAuthor.isVisible = author != null
        b.tvAuthor.text = author.orEmpty()
        val canOpenAuthor = author != null && item.userId > 0
        b.tvAuthor.setOnClickListener(
            if (canOpenAuthor) {
                { ArticleCardRouter.openAuthor(ctx, item) }
            } else {
                null
            },
        )
        b.tvAuthor.isClickable = canOpenAuthor
        b.tvMetaDot.isVisible = author != null && time.isNotEmpty()
        b.tvTime.text = time

        b.tvBadgeTop.isVisible = item.isTop
        b.tvBadgeFresh.isVisible = item.isFresh

        val cover = item.coverImg?.trim().orEmpty()
        b.ivCover.isVisible = cover.isNotEmpty()
        if (cover.isEmpty()) {
            b.ivCover.dispose()
            b.ivCover.setImageDrawable(null)
        } else {
            ImageLoader.image(b.ivCover, cover)
        }

        b.tvTitle.text = item.title.trim()
        val desc = item.desc?.takeIf(String::isNotBlank)?.removeAllBlank(2)?.trim().orEmpty()
        b.tvDesc.isVisible = desc.isNotEmpty()
        b.tvDesc.text = desc

        bindChips(b, item)
        bindCollectState(b, item, animate = false)
        bindOpenDetail(b, item)
    }

    private fun bindOpenDetail(b: ItemArticleBinding, item: ArticleModel) {
        b.cardArticle.setOnClickListener { ArticleCardRouter.openArticle(b.root.context, item) }
    }

    private fun bindChips(b: ItemArticleBinding, item: ArticleModel) {
        val chips = buildList(2) {
            val seen = mutableSetOf<String>()
            val canOpenCategory = enableCategoryClick && (item.superChapterId > 0 || item.chapterId > 0)
            val openCategory: ((Context) -> Unit)? = if (canOpenCategory) {
                { ctx -> ArticleCardRouter.openCategory(ctx, item) }
            } else {
                null
            }

            // 优先展示有效业务标签（如「公众号」「项目」「问答」），再补充一级/二级分类并去重。
            for (tag in item.tags) {
                val label = tag.name.trim()
                if (label.isEmpty() || !seen.add(label)) continue
                val canOpenTag = KnowledgeArticleActivity.parseChapterIdFromTagUrl(tag.url) > 0
                val openTag: ((Context) -> Unit)? = if (canOpenTag) {
                    { ctx -> KnowledgeArticleActivity.start(ctx, tag) }
                } else {
                    null
                }
                add(ChipEntry(label, openTag))
                if (size >= 2) break
            }

            item.superChapterName?.trim()?.takeIf(String::isNotEmpty)?.let { name ->
                if (size < 2 && seen.add(name)) add(ChipEntry(name, openCategory))
            }
            item.chapterName?.trim()?.takeIf(String::isNotEmpty)?.let { name ->
                if (size < 2 && seen.add(name)) add(ChipEntry(name, openCategory))
            }
        }

        bindChip(b.tvChip1, chips.getOrNull(0))
        bindChip(b.tvChip2, chips.getOrNull(1))
    }

    private fun bindChip(view: TextView, entry: ChipEntry?) {
        view.isVisible = entry != null
        if (entry == null) {
            view.setOnClickListener(null)
            view.isClickable = false
            return
        }
        view.text = entry.label
        val action = entry.onClick
        view.setOnClickListener(if (action != null) { v -> action(v.context) } else null)
        view.isClickable = action != null
    }

    private fun bindCollectState(b: ItemArticleBinding, item: ArticleModel, animate: Boolean) {
        val pendingTarget = collectHelper.pendingTarget(item.id)
        b.btnCollect.renderArticleCollect(item.isCollect, pendingTarget, animate)
        b.btnCollect.setOnClickListener { v ->
            if (!LoginGate.requireLogin(v.context)) return@setOnClickListener
            onCollect(item, !item.isCollect)
        }
    }
}
