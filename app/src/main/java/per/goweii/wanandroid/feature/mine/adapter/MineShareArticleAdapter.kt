package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import com.daimajia.swipe.SwipeLayout
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.adapter.bindArticleCard
import per.goweii.wanandroid.ui.adapter.bindArticleCardCollection
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.RvItemArticleBinding
import per.goweii.wanandroid.databinding.RvItemMineShareArticleBinding
import per.goweii.wanandroid.utils.UrlOpenUtils

private object ShareCollectPayload

internal object MineShareArticleDiffCallback : DiffUtil.ItemCallback<ArticleModel>() {
    override fun areItemsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean =
        oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: ArticleModel, newItem: ArticleModel): Boolean =
        oldItem == newItem

    override fun getChangePayload(oldItem: ArticleModel, newItem: ArticleModel): Any? =
        if (oldItem.isCollect != newItem.isCollect && oldItem.copy(isCollect = newItem.isCollect) == newItem) {
            ShareCollectPayload
        } else {
            null
        }
}

/**
 * 我的分享文章侧滑删除适配器（BRVAH 4 + ViewBinding，复用公共 `bindArticleCard` 渲染逻辑）。
 */
class MineShareArticleAdapter(
    private val onCollect: (ArticleModel, Boolean) -> Unit,
    private val onDelete: (ArticleModel) -> Unit,
) : BaseQuickAdapter<ArticleModel, ViewBindingViewHolder<RvItemMineShareArticleBinding>>(MineShareArticleDiffCallback) {

    private var pending: Map<Int, Boolean> = emptyMap()
    private val openSwipes = linkedSetOf<SwipeLayout>()

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                closeAll(null)
            }
        }
    }

    fun closeAll(exclude: SwipeLayout? = null) {
        val snapshot = openSwipes.toList()
        for (layout in snapshot) {
            if (layout === exclude) continue
            if (layout.openStatus == SwipeLayout.Status.Open) {
                layout.close()
            }
        }
    }

    fun restoreCollection(articleId: Int) {
        val index = items.indexOfFirst { it.id == articleId }
        if (index >= 0) notifyItemChanged(index, ShareCollectPayload)
    }

    fun submitArticles(articles: List<ArticleModel>, collecting: Map<Int, Boolean>) {
        submitList(articles) {
            if (pending == collecting) return@submitList
            val changedIds = (pending.keys + collecting.keys).filterTo(mutableSetOf()) {
                pending[it] != collecting[it]
            }
            pending = collecting
            items.forEachIndexed { index, item ->
                if (item.id in changedIds) notifyItemChanged(index, ShareCollectPayload)
            }
        }
    }

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        super.onAttachedToRecyclerView(recyclerView)
        recyclerView.addOnScrollListener(scrollListener)
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        recyclerView.removeOnScrollListener(scrollListener)
        openSwipes.clear()
        super.onDetachedFromRecyclerView(recyclerView)
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemMineShareArticleBinding> {
        val binding = RvItemMineShareArticleBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.addSwipeListener(object : SwipeLayout.SwipeListener {
            override fun onStartOpen(layout: SwipeLayout) = closeAll(layout)
            override fun onOpen(layout: SwipeLayout) {
                openSwipes.add(layout)
            }

            override fun onStartClose(layout: SwipeLayout) = Unit
            override fun onClose(layout: SwipeLayout) {
                openSwipes.remove(layout)
            }

            override fun onUpdate(layout: SwipeLayout, leftOffset: Int, topOffset: Int) = Unit
            override fun onHandRelease(layout: SwipeLayout, xvel: Float, yvel: Float) = Unit
        })
        return ViewBindingViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemMineShareArticleBinding>,
        position: Int,
        item: ArticleModel?,
        payloads: List<Any>,
    ) {
        if (item != null && payloads.isNotEmpty() && payloads.all { it === ShareCollectPayload }) {
            val articleBinding = RvItemArticleBinding.bind(holder.binding.root.findViewById(R.id.rl_article))
            bindArticleCardCollection(
                binding = articleBinding,
                item = item,
                pendingTarget = pending[item.id],
                onRootClick = { ctx ->
                    closeAll(null)
                    UrlOpenUtils.with(item).open(ctx)
                },
                onCollect = { checked -> onCollect(item, checked) },
            )
            return
        }
        super.onBindViewHolder(holder, position, item, payloads)
    }

    override fun onBindViewHolder(
        holder: ViewBindingViewHolder<RvItemMineShareArticleBinding>,
        position: Int,
        item: ArticleModel?,
    ) {
        item ?: return
        val articleBinding = RvItemArticleBinding.bind(holder.binding.root.findViewById(R.id.rl_article))
        bindArticleCard(
            binding = articleBinding,
            item = item,
            pendingTarget = pending[item.id],
            onRootClick = { ctx ->
                closeAll(null)
                UrlOpenUtils.with(item).open(ctx)
            },
            onCollect = { checked -> onCollect(item, checked) },
        )
        holder.binding.tvDelete.setOnClickListener {
            closeAll(null)
            onDelete(item)
        }
    }
}
