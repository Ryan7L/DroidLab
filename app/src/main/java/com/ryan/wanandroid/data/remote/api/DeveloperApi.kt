package com.ryan.wanandroid.data.remote.api

import com.ryan.wanandroid.config.HEADER_USER_AGENT
import com.ryan.wanandroid.core.network.ApiService
import com.ryan.wanandroid.data.remote.dto.AppVersionDto
import com.ryan.wanandroid.data.remote.dto.BetaUserDto
import com.ryan.wanandroid.data.remote.dto.DeveloperBannerDto
import com.ryan.wanandroid.data.remote.dto.ThemeDto
import com.ryan.wanandroid.data.remote.response.WanResponse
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
    suspend fun getThemeConfig(): WanResponse<ThemeDto>
    @GET("advert/recommend.json")
    @Headers(HEADER_USER_AGENT)
    suspend fun getBanner(): WanResponse<DeveloperBannerDto>
    @GET("advert/advert.json")
    suspend fun getAdvert()
    
}