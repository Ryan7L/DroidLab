package com.crayon.droidlab.data.remote.api


import com.crayon.droidlab.common.network.ApiService
import com.crayon.droidlab.data.remote.response.WanResponse
import retrofit2.http.GET
import retrofit2.http.Headers

interface DeveloperApi : ApiService {
//    @GET("update/update.json")
//    @Headers(HEADER_USER_AGENT)
//    suspend fun getAppVersion(): WanResponse<AppVersionDto>
//    @GET("beta/update.json")
//    @Headers(HEADER_USER_AGENT)
//    suspend fun getAppVersionBeta(): WanResponse<AppVersionDto>
//
//    @GET("update/beta/users.json")
//    @Headers(HEADER_USER_AGENT)
//    suspend fun getBetaUsers(): WanResponse<List<BetaUserDto>>
//    @GET("config/config.json")
//    @Headers(HEADER_USER_AGENT)
//    suspend fun getThemeConfig(): WanResponse<ThemeDto>
//    @GET("advert/recommend.json")
//    @Headers(HEADER_USER_AGENT)
//    suspend fun getBanner(): WanResponse<DeveloperBannerDto>
}