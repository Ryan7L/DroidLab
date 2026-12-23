package per.goweii.refactory.ui.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import com.bumptech.glide.Glide
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.refactory.domain.model.wan.ArticleModel
import per.goweii.wanandroid.core.util.StringUtils
import per.goweii.wanandroid.core.util.listener.OnClickListener2
import per.goweii.wanandroid.databinding.RvItemArticleBinding
import per.goweii.wanandroid.feature.home.activity.UserPageActivity
import per.goweii.wanandroid.feature.knowledge.activity.KnowledgeArticleActivity
import per.goweii.wanandroid.utils.ImageLoader
import per.goweii.wanandroid.utils.UrlOpenUtils
import per.goweii.wanandroid.widget.CollectView

private object CollectPayload

internal object ArticleDiffCallback : DiffUtil.ItemCallback<ArticleModel>() {
    override fun areItemsTheSame(oldItem: ArticleModel, newItem: ArticleModel) =
        oldItem.id == newItem.id && oldItem.isTop == newItem.isTop

    override fun areContentsTheSame(oldItem: ArticleModel, newItem: ArticleModel) = oldItem == newItem

    override fun getChangePayload(oldItem: ArticleModel, newItem: ArticleModel): Any? =
        if (oldItem.isCollect != newItem.isCollect && oldItem.copy(isCollect = newItem.isCollect) == newItem) {
            CollectPayload
        } else null
}

/** 只负责列表内容。分页由页面的 SmartRefreshLayout 处理。 */
class ArticleListAdapter(
    private val onCollect: (ArticleModel, Boolean) -> Unit,
) : BaseQuickAdapter<ArticleModel, ViewBindingViewHolder<RvItemArticleBinding>>(ArticleDiffCallback) {

    private var pending = emptyMap<Int, Boolean>()

    /** 快速失败时 StateFlow 可能合并掉中间态，仍需还原控件自行切换的选中状态。 */
    fun restoreCollection(articleId: Int) {
        val index = items.indexOfFirst { it.id == articleId }
        if (index >= 0) notifyItemChanged(index, CollectPayload)
    }

    /** CollectView 会先自行翻转。即使请求失败、列表内容没变，也要重新绑定按钮。 */
    fun submitArticles(articles: List<ArticleModel>, collecting: Map<Int, Boolean>) {
        submitList(articles) {
            if (pending == collecting) return@submitList
            val changedIds = (pending.keys + collecting.keys).filterTo(mutableSetOf()) {
                pending[it] != collecting[it]
            }
            pending = collecting
            items.forEachIndexed { index, item ->
                if (item.id in changedIds) notifyItemChanged(index, CollectPayload)
            }
        }
    }

    override fun onCreateViewHolder(context: Context, parent: ViewGroup, viewType: Int) =
        ViewBindingViewHolder(RvItemArticleBinding.inflate(LayoutInflater.from(context), parent, false))

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemArticleBinding>,
        position: Int,
        item: ArticleModel?,
        payloads: List<Any>,
    ) {
        if (item != null && payloads.isNotEmpty() && payloads.all { it === CollectPayload }) {
            holder.binding.bindCollection(item)
        } else {
            onBindViewHolder(holder, position, item)
        }
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemArticleBinding>,
        position: Int,
        item: ArticleModel?,
    ) {
        item ?: return
        with(holder.binding) {
            tvTop.isVisible = item.isTop
            tvNew.isVisible = item.isFresh
            tvAuthor.text = item.author
            tvTime.text = item.publishDate
            val tag = item.tags.firstOrNull()
            tvTag.isVisible = tag != null
            tvTag.text = tag?.name
            val cover = item.coverImg
            ivImg.isVisible = !cover.isNullOrBlank()
            if (cover.isNullOrBlank()) {
                Glide.with(ivImg).clear(ivImg)
                ivImg.setImageDrawable(null)
            } else {
                ImageLoader.image(ivImg, cover)
            }
            // HTML 实体和标签已在 WanMappers 处理。
            tvTitle.text = item.title
            val hasDesc = !item.desc.isNullOrBlank()
            tvTitle.setSingleLine(hasDesc)
            tvDesc.isVisible = hasDesc
            tvDesc.text = if (hasDesc) StringUtils.removeAllBank(item.desc, 2) else null
            tvChapterName.text = listOfNotNull(item.superChapterName, item.chapterName)
                .filter(String::isNotBlank).joinToString("·")
            tvAuthor.onTap { UserPageActivity.start(it, item.userId) }
            tvChapterName.onTap {
                KnowledgeArticleActivity.start(it, item.superChapterId, item.superChapterName, item.chapterId)
            }
            tvTag.onTap { if (tag != null) KnowledgeArticleActivity.startTag(it, tag.url) }
            bindCollection(item)
        }
    }

    private fun RvItemArticleBinding.bindCollection(item: ArticleModel) {
        val target = pending[item.id]
        cvCollect.isEnabled = target == null
        val checked = target ?: item.isCollect
        if (cvCollect.isChecked != checked) cvCollect.setChecked(checked, false)
        cvCollect.setOnClickListener(CollectView.OnClickListener { view ->
            onCollect(item, view.isChecked)
        })
        // 局部刷新后打开详情也必须传递最新收藏状态。
        root.onTap { UrlOpenUtils.with(item).open(it) }
    }

    private fun View.onTap(action: (Context) -> Unit) {
        setOnClickListener(object : OnClickListener2() {
            override fun onClick2(v: View) = action(v.context)
        })
    }
}
