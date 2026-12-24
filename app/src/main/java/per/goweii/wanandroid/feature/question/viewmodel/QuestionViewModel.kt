package per.goweii.wanandroid.feature.question.viewmodel

import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.ui.viewmodel.PagedArticleViewModel

class QuestionViewModel(
    private val repository: ArticleRepository,
    eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : PagedArticleViewModel(
    firstPage = FIRST_PAGE,
    articleRepository = repository,
    eventBus = eventBus,
) {
    override suspend fun fetchPage(page: Int): AppResult<PageModel<ArticleModel>> =
        repository.getWendaList(page)

    private companion object {
        const val FIRST_PAGE = 1
    }
}
