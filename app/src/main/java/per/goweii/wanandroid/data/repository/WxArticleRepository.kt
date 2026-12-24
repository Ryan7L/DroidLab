package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult

/**
 * 微信公众号数据仓库（`wxarticle/chapters/json` 与 `wxarticle/list/{id}/{page}/json`，页码 1-based）。
 */
class WxArticleRepository(
    private val wanApi: WanApi = ApiManager.wanApi,
) {
    /** 拉取公众号列表。 */
    suspend fun getWxArticleChapters(): AppResult<List<ChapterModel>> = runNetworkCall {
        wanApi.getWxArticleChapters()
            .requireData()
            .map { it.toDomain() }
    }

    /** 拉取指定公众号下的历史文章分页列表（[page] 为 1-based 页码）。 */
    suspend fun getWxArticles(
        chapterId: Int,
        page: Int,
        pageSize: Int? = null,
    ): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.getWxArticles(
            chapterId = chapterId,
            page = page,
            pageSize = pageSize,
        ).requireData().toDomain { it.toDomain(isTop = false) }
    }

    /** 在指定公众号下按关键字搜索历史文章（[page] 为 1-based 页码）。 */
    suspend fun searchWxArticles(
        chapterId: Int,
        page: Int,
        keyword: String,
        pageSize: Int? = null,
    ): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.searchWxArticles(
            chapterId = chapterId,
            page = page,
            keyword = keyword,
            pageSize = pageSize,
        ).requireData().toDomain { it.toDomain(isTop = false) }
    }
}
