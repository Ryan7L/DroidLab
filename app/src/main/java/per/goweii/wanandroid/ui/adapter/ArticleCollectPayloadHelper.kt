package per.goweii.wanandroid.ui.adapter

import per.goweii.wanandroid.domain.model.wan.ArticleModel

/**
 * 列表适配器收藏局部刷新辅助（按 Adapter 实例持有）：
 * - 统一计算 `pending` 映射中状态发生变化的文章 ID 集合；
 * - 查找列表内所有匹配位置（支持同一文章同时出现在置顶与普通列表）；
 * - 提供纯函数 [collectChangePayload] 与 [isCollectPayloadOnly]，保留各适配器的 DiffUtil 与动效语义。
 */
class ArticleCollectPayloadHelper(
    val payload: Any = Any(),
) {
    private var pending: Map<Int, Boolean> = emptyMap()
    
    fun pendingTarget(articleId: Int): Boolean? = pending[articleId]
    
    fun isCollectPayloadOnly(payloads: List<Any>): Boolean =
        payloads.isNotEmpty() && payloads.all { it === payload }
    
    /**
     * 在列表真正提交完成后更新 [pending]，返回需要局部刷新的条目索引列表。
     */
    fun diffPendingPositions(
        currentItems: List<ArticleModel>,
        nextCollecting: Map<Int, Boolean>,
    ): List<Int> {
        if (pending == nextCollecting) return emptyList()
        val changedIds = changedArticleIds(pending, nextCollecting)
        pending = nextCollecting
        if (changedIds.isEmpty() || currentItems.isEmpty()) return emptyList()
        return buildList {
            currentItems.forEachIndexed { index, item ->
                if (item.id in changedIds) add(index)
            }
        }
    }
    
    /** 查找当前列表中所有匹配 [articleId] 的条目索引（用于收藏失败恢复）。 */
    fun positionsOf(currentItems: List<ArticleModel>, articleId: Int): List<Int> = buildList {
        currentItems.forEachIndexed { index, item ->
            if (item.id == articleId) add(index)
        }
    }
    
    companion object {
        fun changedArticleIds(
            previous: Map<Int, Boolean>,
            next: Map<Int, Boolean>,
        ): Set<Int> {
            if (previous == next) return emptySet()
            val result = mutableSetOf<Int>()
            for ((id, value) in previous) {
                if (next[id] != value) result += id
            }
            for ((id, value) in next) {
                if (previous[id] != value) result += id
            }
            return result
        }
        
        fun collectChangePayload(
            oldItem: ArticleModel,
            newItem: ArticleModel,
            payload: Any,
        ): Any? = if (
            oldItem.isCollect != newItem.isCollect &&
            oldItem.copy(isCollect = newItem.isCollect) == newItem
        ) {
            payload
        } else {
            null
        }
    }
}
