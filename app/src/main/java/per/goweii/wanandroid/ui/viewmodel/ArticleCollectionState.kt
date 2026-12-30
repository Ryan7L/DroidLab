package per.goweii.wanandroid.ui.viewmodel

import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.domain.model.wan.ArticleModel

/** 解析收藏变更事件对应的目标文章 ID（优先使用有效 `originId`）。 */
fun AppEvent.ArticleCollectChanged.targetArticleId(): Int =
    (originId?.takeIf { it > 0 } ?: articleId).toInt()

/**
 * 将请求在途期间发生的收藏变更合并到服务端返回的文章列表。
 * 若 [pendingChanges] 为空或没有任何条目状态发生变化，直接返回原列表引用以减少无谓分配。
 */
fun applyCollectChanges(
    items: List<ArticleModel>,
    pendingChanges: Map<Int, Boolean>,
): List<ArticleModel> {
    if (items.isEmpty() || pendingChanges.isEmpty()) return items
    var changed = false
    for (item in items) {
        val target = pendingChanges[item.id]
        if (target != null && target != item.isCollect) {
            changed = true
            break
        }
    }
    if (!changed) return items
    return items.map { item ->
        val target = pendingChanges[item.id]
        if (target != null && target != item.isCollect) {
            item.copy(isCollect = target)
        } else {
            item
        }
    }
}

/**
 * 更新列表中所有匹配 [articleId] 的条目收藏态（覆盖同一 ID 同时存在于多个展示位的情况）。
 * 若无任何条目需要变更，返回原列表引用。
 */
fun updateArticleCollectState(
    items: List<ArticleModel>,
    articleId: Int,
    collected: Boolean,
): List<ArticleModel> {
    if (items.none { it.id == articleId && it.isCollect != collected }) return items
    return items.map { item ->
        if (item.id == articleId && item.isCollect != collected) {
            item.copy(isCollect = collected)
        } else {
            item
        }
    }
}

/**
 * 清空列表中已收藏标记（用于登出/切换账号时即时清除旧收藏态）。
 * 若列表已无已收藏条目，返回原列表引用。
 */
fun clearArticleCollectFlags(items: List<ArticleModel>): List<ArticleModel> {
    if (items.none { it.isCollect }) return items
    return items.map { item ->
        if (item.isCollect) item.copy(isCollect = false) else item
    }
}
