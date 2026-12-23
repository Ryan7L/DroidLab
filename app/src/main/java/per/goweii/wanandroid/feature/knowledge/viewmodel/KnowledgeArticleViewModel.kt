package per.goweii.wanandroid.feature.knowledge.viewmodel

import per.goweii.refactory.data.repository.ArticleRepository
import per.goweii.refactory.data.repository.KnowledgeRepository
import per.goweii.refactory.domain.model.wan.ArticleModel
import per.goweii.refactory.domain.model.wan.PageModel
import per.goweii.refactory.event.AppEvent
import per.goweii.refactory.event.AppEventBus
import per.goweii.refactory.event.FlowEventBus
import per.goweii.refactory.result.AppResult
import per.goweii.refactory.ui.viewmodel.PagedArticleViewModel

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
