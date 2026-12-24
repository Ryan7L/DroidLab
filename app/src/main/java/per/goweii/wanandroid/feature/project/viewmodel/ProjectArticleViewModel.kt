package per.goweii.wanandroid.feature.project.viewmodel

import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.ProjectRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.viewmodel.PagedArticleViewModel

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
