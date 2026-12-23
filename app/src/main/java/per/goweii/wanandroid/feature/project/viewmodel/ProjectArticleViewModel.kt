package per.goweii.wanandroid.feature.project.viewmodel

import per.goweii.refactory.data.repository.ArticleRepository
import per.goweii.refactory.data.repository.ProjectRepository
import per.goweii.refactory.domain.model.wan.ArticleModel
import per.goweii.refactory.domain.model.wan.PageModel
import per.goweii.refactory.event.AppEvent
import per.goweii.refactory.event.AppEventBus
import per.goweii.refactory.event.FlowEventBus
import per.goweii.refactory.result.AppResult
import per.goweii.refactory.ui.viewmodel.PagedArticleViewModel

/**
 * 指定项目分类的文章分页 ViewModel（`project/list/{page}/json?cid=...`，页码 1-based）。
 */
class ProjectArticleViewModel(
    private val chapterId: Int,
    private val projectRepository: ProjectRepository,
    articleRepository: ArticleRepository,
    eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : PagedArticleViewModel(
    firstPage = FIRST_PAGE,
    articleRepository = articleRepository,
    eventBus = eventBus,
) {
    override fun validateBeforeLoad(): String? =
        if (chapterId <= 0) "无效的项目分类 ID" else null

    override suspend fun fetchPage(page: Int): AppResult<PageModel<ArticleModel>> =
        projectRepository.getProjects(chapterId = chapterId, page = page)

    private companion object {
        const val FIRST_PAGE = 1
    }
}
