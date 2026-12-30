package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.data.local.SearchHistoryStore
import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.HotKeyModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult

/**
 * 搜索数据仓库：负责热词拉取、文章搜索分页（0-based）以及本地搜索历史读写。
 */
class SearchRepository(
    private val wanApi: WanApi = ApiRegistry.wanApi,
    private val historyStore: SearchHistoryStore,
) {
    /** 拉取搜索热词列表（按 `order` 升序排列并过滤不可见项）。 */
    suspend fun getHotKeys(): AppResult<List<HotKeyModel>> = runNetworkCall {
        wanApi.getHotKeys()
            .requireData()
            .filter { it.visible == 1 && it.name.isNotBlank() }
            .sortedBy { it.order }
            .map { it.toDomain() }
    }

    /** 按关键词搜索文章（0-based 页码）。 */
    suspend fun searchArticles(page: Int, keyword: String): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.searchArticles(page = page, keyword = keyword)
            .requireData()
            .toDomain { it.toDomain(isTop = false) }
    }

    fun getHistory(): List<String> = historyStore.getHistory()

    fun saveHistory(history: List<String>) = historyStore.saveHistory(history)
}
