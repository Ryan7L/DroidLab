package per.goweii.wanandroid.feature.home.viewmodel

import per.goweii.refactory.data.repository.ArticleRepository
import per.goweii.refactory.data.repository.SearchRepository
import per.goweii.refactory.domain.model.wan.ArticleModel
import per.goweii.refactory.domain.model.wan.PageModel
import per.goweii.refactory.event.AppEvent
import per.goweii.refactory.event.AppEventBus
import per.goweii.refactory.event.FlowEventBus
import per.goweii.refactory.result.AppResult
import per.goweii.refactory.ui.viewmodel.PagedArticleViewModel

/**
 * 搜索结果页 ViewModel（复用通用 [PagedArticleViewModel]，0-based 分页）。
 */
class SearchResultViewModel(
    private val searchRepository: SearchRepository,
    articleRepository: ArticleRepository,
    eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : PagedArticleViewModel(
    firstPage = FIRST_PAGE,
    articleRepository = articleRepository,
    eventBus = eventBus,
) {
    private var currentKeyword: String = ""

    override fun validateBeforeLoad(): String? =
        if (currentKeyword.isBlank()) "请输入搜索关键词" else null

    override fun canAutoReloadOnAuth(): Boolean = currentKeyword.isNotBlank()

    override suspend fun fetchPage(page: Int): AppResult<PageModel<ArticleModel>> =
        searchRepository.searchArticles(page = page, keyword = currentKeyword)

    fun search(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) {
            clear()
            return
        }
        currentKeyword = trimmed
        resetState(reload = true)
    }

    fun clear() {
        currentKeyword = ""
        resetState(reload = false)
    }

    private companion object {
        const val FIRST_PAGE = 0
    }
}
