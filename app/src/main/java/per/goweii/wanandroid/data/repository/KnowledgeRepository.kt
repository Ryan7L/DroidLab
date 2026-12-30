package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult

/**
 * 知识体系数据仓库（`tree/json` 与 `article/list/{page}/json?cid=...`，体系文章页码 0-based）。
 */
class KnowledgeRepository(
    private val wanApi: WanApi = ApiRegistry.wanApi,
) {
    /** 拉取两级知识体系目录树。 */
    suspend fun getSystemTree(): AppResult<List<ChapterModel>> = runNetworkCall {
        wanApi.getSystemTree()
            .requireData()
            .map { it.toDomain() }
    }

    /** 拉取指定二级知识体系下的文章分页列表（[page] 为 0-based 页码）。 */
    suspend fun getArticlesByChapter(
        chapterId: Int,
        page: Int,
        pageSize: Int? = null,
    ): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.getArticlesByChapter(
            page = page,
            cid = chapterId,
            pageSize = pageSize,
        ).requireData().toDomain { it.toDomain(isTop = false) }
    }
}
