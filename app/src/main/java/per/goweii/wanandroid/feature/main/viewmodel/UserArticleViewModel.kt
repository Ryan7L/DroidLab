package per.goweii.wanandroid.feature.main.viewmodel

import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.viewmodel.PagedArticleViewModel

/**
 * 广场文章列表 ViewModel（0-based 分页，自动响应分享发布、删除与收藏/登录态同步）。
 */
class UserArticleViewModel(
    private val articleRepository: ArticleRepository,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : PagedArticleViewModel(
    firstPage = 0,
    articleRepository = articleRepository,
    eventBus = eventBus,
) {
    init {
        launchSafely {
            eventBus.events.collect { event ->
                when (event) {
                    AppEvent.ArticleShared -> retry()
                    is AppEvent.ArticleDeleted -> removeArticleById(event.articleId)
                    else -> Unit
                }
            }
        }
    }

    override suspend fun fetchPage(page: Int): AppResult<PageModel<ArticleModel>> =
        articleRepository.getSquareArticles(page)
}
