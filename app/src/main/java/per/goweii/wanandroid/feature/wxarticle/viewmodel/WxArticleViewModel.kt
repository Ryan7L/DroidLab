package per.goweii.wanandroid.feature.wxarticle.viewmodel

import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.WxArticleRepository
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.ui.viewmodel.PagedArticleViewModel

/**
 * 公众号文章分页列表 ViewModel（页码 1-based，接入 `AppEventBus` 实现跨页收藏与登录态同步）。
 */
class WxArticleViewModel(
    private val chapterId: Int,
    private val wxArticleRepository: WxArticleRepository,
    articleRepository: ArticleRepository,
    eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : PagedArticleViewModel(
    firstPage = FIRST_PAGE,
    articleRepository = articleRepository,
    eventBus = eventBus,
) {
    override fun validateBeforeLoad(): String? =
        if (chapterId <= 0) "无效的公众号 ID" else null

    override suspend fun fetchPage(page: Int): AppResult<PageModel<ArticleModel>> =
        wxArticleRepository.getWxArticles(chapterId = chapterId, page = page)

    private companion object {
        const val FIRST_PAGE = 1
    }
}
