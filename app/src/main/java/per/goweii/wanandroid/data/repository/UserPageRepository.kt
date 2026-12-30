package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.UserPageModel
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult

/**
 * 用户主页数据仓库（`user/{id}/share_articles/{page}/json`，1-based 分页）。
 */
class UserPageRepository(
    private val wanApi: WanApi = ApiRegistry.wanApi,
) {
    suspend fun getUserShareArticles(userId: Int, page: Int): AppResult<UserPageModel> = runNetworkCall {
        wanApi.getUserShareArticles(userId = userId, page = page)
            .requireData()
            .toDomain()
    }
}
