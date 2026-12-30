package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.NavigationModel
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult

/**
 * 导航数据仓库（`navi/json`）。
 */
class NavigationRepository(
    private val wanApi: WanApi = ApiRegistry.wanApi,
) {
    /** 拉取全量导航分组列表，自动过滤掉空链接分组。 */
    suspend fun getNavigationList(): AppResult<List<NavigationModel>> = runNetworkCall {
        wanApi.getNavigation()
            .requireData()
            .map { it.toDomain() }
            .filter { it.articles.isNotEmpty() }
    }
}
