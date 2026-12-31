package per.goweii.wanandroid.feature.question.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.databinding.ItemQuestionBinding
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.TagModel
import per.goweii.wanandroid.feature.home.activity.UserPageActivity
import per.goweii.wanandroid.feature.knowledge.activity.KnowledgeArticleActivity
import per.goweii.wanandroid.ui.adapter.ArticleCollectPayloadHelper
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.motion.renderArticleCollect

private object QuestionCollectPayload

private object QuestionDiffCallback : DiffUtil.ItemCallback<ArticleModel>() {
    override fun areItemsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean =
        oldItem.id == newItem.id
    
    override fun areContentsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean =
        oldItem == newItem
    
    override fun getChangePayload(oldItem: ArticleModel, newItem: ArticleModel): Any? =
        ArticleCollectPayloadHelper.collectChangePayload(oldItem, newItem, QuestionCollectPayload)
}

/**
 * 问答列表专用 M3 卡片适配器（对齐 `m3_question/screen.png`，与未迁移页的共享 `ArticleListAdapter` 隔离）。
 */
class QuestionAdapter(
    private val onCollect: (ArticleModel, Boolean) -> Unit,
) : BaseQuickAdapter<ArticleModel, ViewBindingViewHolder<ItemQuestionBinding>>(QuestionDiffCallback) {
    
    private val collectHelper = ArticleCollectPayloadHelper(QuestionCollectPayload)
    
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
    ): ViewBindingViewHolder<ItemQuestionBinding> =
        ViewBindingViewHolder(
            ItemQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false),
        )
    
    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<ItemQuestionBinding>,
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
        holder: ViewBindingViewHolder<ItemQuestionBinding>,
        position: Int,
        item: ArticleModel?,
    ) {
        item ?: return
        val b = holder.binding
        val ctx = b.root.context
        
        val author = item.author?.takeIf(String::isNotBlank) ?: ctx.getString(R.string.qa_title)
        b.tvAuthor.text = author
        b.llAuthor.setOnClickListener(
            if (item.userId > 0) {
                { UserPageActivity.start(ctx, item.userId) }
            } else {
                null
            },
        )
        b.llAuthor.isClickable = item.userId > 0
        
        b.tvTime.text = item.publishDate.orEmpty()
        b.tvTitle.text = formatQuestionTitle(item.title)
        
        val summary = item.desc.orEmpty().replace(WHITESPACE_REGEX, " ").trim()
        b.tvDesc.isVisible = summary.isNotEmpty()
        if (summary.isNotEmpty()) {
            b.tvDesc.text = summary
        }
        
        bindBadges(b, item)
        bindCollectState(b, item)
        bindOpenDetail(b, item)
    }
    
    private fun bindOpenDetail(b: ItemQuestionBinding, item: ArticleModel) {
        val openDetail = { UrlOpener.with(item).open(b.root.context) }
        b.cardQuestion.setOnClickListener { openDetail() }
        b.tvViewAnswers.setOnClickListener { openDetail() }
    }
    
    private fun bindBadges(b: ItemQuestionBinding, item: ArticleModel) {
        val ctx = b.root.context
        val tags = item.tags.filter { it.name.isNotBlank() }
        
        val accentTag: TagModel?
        val accentText: String?
        val secondaryTag: TagModel?
        val secondaryText: String?
        
        if (item.isFresh) {
            accentTag = null
            accentText = ctx.getString(R.string.qa_badge_fresh)
            secondaryTag = tags.firstOrNull()
            secondaryText = secondaryTag?.name
                ?: item.chapterName?.takeIf(String::isNotBlank)
                        ?: item.superChapterName?.takeIf(String::isNotBlank)
        } else {
            val firstTag = tags.firstOrNull()
            accentTag = firstTag
            accentText = firstTag?.name
            secondaryTag = tags.getOrNull(1)
            secondaryText = secondaryTag?.name
                ?: item.chapterName?.takeIf { it.isNotBlank() && it != accentText }
                        ?: item.superChapterName?.takeIf { it.isNotBlank() && it != accentText }
        }
        
        bindTagChip(b.tvBadgeAccent, accentText, accentTag)
        bindTagChip(b.tvBadgeTag, secondaryText, secondaryTag)
    }
    
    private fun bindTagChip(chip: TextView, text: String?, tag: TagModel?) {
        val visible = !text.isNullOrBlank()
        chip.isVisible = visible
        if (!visible) {
            chip.setOnClickListener(null)
            chip.isClickable = false
            return
        }
        chip.text = text
        val canOpenTag = tag != null &&
                KnowledgeArticleActivity.parseChapterIdFromTagUrl(tag.url) > 0
        chip.setOnClickListener(
            if (canOpenTag) {
                { KnowledgeArticleActivity.start(chip.context, tag) }
            } else {
                null
            },
        )
        chip.isClickable = canOpenTag
    }
    
    private fun bindCollectState(
        b: ItemQuestionBinding,
        item: ArticleModel,
        animate: Boolean = false
    ) {
        val pendingTarget = collectHelper.pendingTarget(item.id)
        b.btnCollect.renderArticleCollect(item.isCollect, pendingTarget, animate)
        b.btnCollect.setOnClickListener { v ->
            if (!LoginGate.requireLogin(v.context)) return@setOnClickListener
            onCollect(item, !item.isCollect)
        }
    }
    
    private fun formatQuestionTitle(rawTitle: String): String {
        val trimmed = rawTitle.trim()
        if (!trimmed.startsWith(DAILY_QA_PREFIX)) return trimmed
        return trimmed.removePrefix(DAILY_QA_PREFIX)
            .trimStart(' ', '\u00A0', '|', '｜', '：', ':', '-', '—', '·')
            .ifBlank { trimmed }
    }
    
    private companion object {
        const val DAILY_QA_PREFIX = "每日一问"
        val WHITESPACE_REGEX = Regex("\\s+")
    }
}
