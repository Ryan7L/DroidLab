package per.goweii.wanandroid.feature.knowledge.viewmodel

import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.KnowledgeRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.viewmodel.PagedArticleViewModel

/**
 * 知识体系二级分类文章分页 ViewModel（`article/list/{page}/json?cid=...`，页码 0-based）。
 */
class KnowledgeArticleViewModel(
    private val chapterId: Int,
    private val knowledgeRepository: KnowledgeRepository,
    articleRepository: ArticleRepository,
    eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : PagedArticleViewModel(
    firstPage = FIRST_PAGE,
    articleRepository = articleRepository,
    eventBus = eventBus,
) {
    override fun validateBeforeLoad(): String? =
        if (chapterId <= 0) "无效的知识体系分类 ID" else null

    override suspend fun fetchPage(page: Int): AppResult<PageModel<ArticleModel>> =
        knowledgeRepository.getArticlesByChapter(chapterId = chapterId, page = page)

    private companion object {
        const val FIRST_PAGE = 0
    }
}
