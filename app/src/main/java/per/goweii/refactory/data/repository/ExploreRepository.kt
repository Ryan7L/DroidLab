package per.goweii.refactory.data.repository

import per.goweii.refactory.data.mapper.toDomain
import per.goweii.refactory.data.remote.ApiManager
import per.goweii.refactory.data.remote.api.TrendingApi
import per.goweii.refactory.data.remote.response.toWanResponse
import per.goweii.refactory.domain.model.trending.DailyNewsModel
import per.goweii.refactory.network.error.runNetworkCall
import per.goweii.refactory.result.AppResult

/**
 * 发现页（今日热榜）数据仓库。
 */
class ExploreRepository(
    private val trendingApi: TrendingApi = ApiManager.trendingApi,
) {
    /** 按平台编码拉取每日热榜资讯列表。 */
    suspend fun getDailyNews(platformCode: String): AppResult<List<DailyNewsModel>> = runNetworkCall {
        trendingApi.getDailyNews(platformCode)
            .toWanResponse()
            .requireData()
            .map { it.toDomain() }
    }
}
