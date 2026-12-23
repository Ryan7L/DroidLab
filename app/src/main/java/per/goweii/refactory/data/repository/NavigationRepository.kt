package per.goweii.refactory.data.repository

import per.goweii.refactory.data.mapper.toDomain
import per.goweii.refactory.data.remote.ApiManager
import per.goweii.refactory.data.remote.api.WanApi
import per.goweii.refactory.domain.model.wan.NaviModel
import per.goweii.refactory.network.error.runNetworkCall
import per.goweii.refactory.result.AppResult

/**
 * 导航数据仓库（`navi/json`）。
 */
class NavigationRepository(
    private val wanApi: WanApi = ApiManager.wanApi,
) {
    /** 拉取全量导航分组列表，自动过滤掉空链接分组。 */
    suspend fun getNavigationList(): AppResult<List<NaviModel>> = runNetworkCall {
        wanApi.getNavigation()
            .requireData()
            .map { it.toDomain() }
            .filter { it.articles.isNotEmpty() }
    }
}
