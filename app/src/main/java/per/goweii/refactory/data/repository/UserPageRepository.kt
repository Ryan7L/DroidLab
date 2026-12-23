package per.goweii.refactory.data.repository

import per.goweii.refactory.data.mapper.toDomain
import per.goweii.refactory.data.remote.ApiManager
import per.goweii.refactory.data.remote.api.WanApi
import per.goweii.refactory.domain.model.wan.UserPageModel
import per.goweii.refactory.network.error.runNetworkCall
import per.goweii.refactory.result.AppResult

/**
 * 用户主页数据仓库（`user/{id}/share_articles/{page}/json`，1-based 分页）。
 */
class UserPageRepository(
    private val wanApi: WanApi = ApiManager.wanApi,
) {
    suspend fun getUserShareArticles(userId: Int, page: Int): AppResult<UserPageModel> = runNetworkCall {
        wanApi.getUserShareArticles(userId = userId, page = page)
            .requireData()
            .toDomain()
    }
}
