package per.goweii.wanandroid.feature.mine.adapter

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.chad.library.adapter4.BaseQuickAdapter
import per.goweii.wanandroid.R
import per.goweii.wanandroid.databinding.RvItemArticleBinding
import per.goweii.wanandroid.databinding.RvItemMineShareArticleBinding
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.adapter.ViewBindingViewHolder
import per.goweii.wanandroid.ui.adapter.bindArticleCard
import per.goweii.wanandroid.ui.adapter.bindArticleCardCollection
import per.goweii.wanandroid.core.router.UrlOpenUtils
import per.goweii.wanandroid.ui.widget.NestedSwipeLayout
import per.goweii.wanandroid.ui.widget.SwipeGroup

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
    private val swipeGroup = SwipeGroup()

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                closeAll()
            }
        }
    }

    fun closeAll(exclude: NestedSwipeLayout? = null) {
        swipeGroup.closeAll(except = exclude, smooth = true)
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
        swipeGroup.closeAll(smooth = false)
        super.onDetachedFromRecyclerView(recyclerView)
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): ViewBindingViewHolder<RvItemMineShareArticleBinding> {
        val binding = RvItemMineShareArticleBinding.inflate(LayoutInflater.from(context), parent, false)
        binding.sl.swipeGroup = swipeGroup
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
                    closeAll()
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
        holder.binding.sl.close(smooth = false)
        val articleBinding = RvItemArticleBinding.bind(holder.binding.root.findViewById(R.id.rl_article))
        bindArticleCard(
            binding = articleBinding,
            item = item,
            pendingTarget = pending[item.id],
            onRootClick = { ctx ->
                closeAll()
                UrlOpenUtils.with(item).open(ctx)
            },
            onCollect = { checked -> onCollect(item, checked) },
        )
        holder.binding.tvDelete.setOnClickListener {
            closeAll()
            onDelete(item)
        }
    }
}
