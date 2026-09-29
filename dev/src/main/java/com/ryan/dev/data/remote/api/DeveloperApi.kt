package com.ryan.dev.data.remote.api


import com.ryan.dev.common.network.ApiService
import com.ryan.dev.data.remote.response.WanResponse
import com.ryan.wanandroid.data.remote.dto.AppVersionDto
import com.ryan.wanandroid.data.remote.dto.BetaUserDto
import com.ryan.wanandroid.data.remote.dto.DeveloperBannerDto
import com.ryan.wanandroid.data.remote.dto.ThemeConfigDto
import retrofit2.http.GET
import retrofit2.http.Headers

interface DeveloperApi : ApiService {
    @GET("update/update.json")
    @Headers(HEADER_USER_AGENT)
    suspend fun getAppVersion(): WanResponse<AppVersionDto>
    @GET("beta/update.json")
    @Headers(HEADER_USER_AGENT)
    suspend fun getAppVersionBeta(): WanResponse<AppVersionDto>

    @GET("update/beta/users.json")
    @Headers(HEADER_USER_AGENT)
    suspend fun getBetaUsers(): WanResponse<List<BetaUserDto>>
    @GET("config/config.json")
    @Headers(HEADER_USER_AGENT)
    suspend fun getThemeConfig(): WanResponse<ThemeConfigDto>
    @GET("advert/recommend.json")
    @Headers(HEADER_USER_AGENT)
    suspend fun getBanner(): WanResponse<DeveloperBannerDto>
}