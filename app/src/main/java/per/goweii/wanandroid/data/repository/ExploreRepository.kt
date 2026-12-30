package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.api.TrendingApi
import per.goweii.wanandroid.data.remote.response.toWanResponse
import per.goweii.wanandroid.domain.model.trending.DailyNewsModel
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult

/**
 * 发现页（今日热榜）数据仓库。
 */
class ExploreRepository(
    private val trendingApi: TrendingApi = ApiRegistry.trendingApi,
) {
    /** 按平台编码拉取每日热榜资讯列表。 */
    suspend fun getDailyNews(platformCode: String): AppResult<List<DailyNewsModel>> = runNetworkCall {
        trendingApi.getDailyNews(platformCode)
            .toWanResponse()
            .requireData()
            .map { it.toDomain() }
    }
}
