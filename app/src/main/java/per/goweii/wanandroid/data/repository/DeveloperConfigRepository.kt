package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.api.DeveloperApi
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.data.remote.dto.developer.BetaUserDto
import per.goweii.wanandroid.data.remote.dto.developer.DeveloperInfoDto
import per.goweii.wanandroid.data.remote.dto.developer.GrayConfigDto
import per.goweii.wanandroid.data.remote.dto.developer.HomePageDto
import per.goweii.wanandroid.data.remote.dto.developer.RecommendDto
import per.goweii.wanandroid.data.remote.response.DevResponse
import per.goweii.wanandroid.core.network.error.ApiException
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult

/**
 * 远程静态配置数据仓库（基于 [DeveloperApi]，用于版本更新、开发者简介、首页外观、广告弹窗及灰化开关）。
 */
class DeveloperConfigRepository(
    private val developerApi: DeveloperApi = ApiRegistry.developerApi,
) {
    suspend fun getDeveloperInfo(): AppResult<DeveloperInfoDto> = runDevCall("获取开发者信息失败") {
        developerApi.getDeveloperInfo()
    }

    suspend fun getAppVersion(): AppResult<AppVersionDto> = runDevCall("获取更新信息失败") {
        developerApi.getAppVersion()
    }

    suspend fun getBetaAppVersion(): AppResult<AppVersionDto> = runDevCall("获取内测更新信息失败") {
        developerApi.getBetaAppVersion()
    }

    suspend fun getAdvert(): AppResult<AdvertDto> = runDevCall("获取广告配置失败") {
        developerApi.getAdvert()
    }

    suspend fun getGrayConfig(): AppResult<GrayConfigDto> = runDevCall("获取外观配置失败") {
        developerApi.getGrayConfig()
    }

    suspend fun getBetaUsers(): AppResult<List<BetaUserDto>> = runDevCall("获取内测名单失败") {
        developerApi.getBetaUsers()
    }

    suspend fun getHomePageConfig(): AppResult<HomePageDto> = runDevCall("获取首页配置失败") {
        developerApi.getHomePageConfig()
    }

    suspend fun getRecommends(): AppResult<RecommendDto> = runDevCall("获取推荐配置失败") {
        developerApi.getRecommends()
    }

    private suspend inline fun <T> runDevCall(
        fallbackMessage: String,
        crossinline block: suspend () -> DevResponse<T>,
    ): AppResult<T> = runNetworkCall {
        val response = block()
        if (!response.isSuccess || response.data == null) {
            throw ApiException(
                code = response.code,
                displayMessage = response.msg.ifBlank { fallbackMessage },
            )
        }
        response.data
    }
}
