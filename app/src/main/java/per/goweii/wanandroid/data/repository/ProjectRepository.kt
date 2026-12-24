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
 * 项目分类与项目文章数据仓库（`project/tree/json` 与 `project/list/{page}/json`，分类项目页码 1-based）。
 */
class ProjectRepository(
    private val wanApi: WanApi = ApiManager.wanApi,
) {
    /** 拉取项目分类树。 */
    suspend fun getProjectTree(): AppResult<List<ChapterModel>> = runNetworkCall {
        wanApi.getProjectTree()
            .requireData()
            .map { it.toDomain() }
    }

    /** 拉取指定项目分类下的文章分页列表（[page] 为 1-based 页码）。 */
    suspend fun getProjects(
        chapterId: Int,
        page: Int,
        pageSize: Int? = null,
    ): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.getProjects(
            page = page,
            cid = chapterId,
            pageSize = pageSize,
        ).requireData().toDomain { it.toDomain(isTop = false) }
    }

    /** 拉取最新项目分页列表（[page] 为 0-based 页码）。 */
    suspend fun getLatestProjects(
        page: Int,
        pageSize: Int? = null,
    ): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.getLatestProjects(
            page = page,
            pageSize = pageSize,
        ).requireData().toDomain { it.toDomain(isTop = false) }
    }
}
