package com.ryan.wanandroid.datasource.remote.api

import com.ryan.devdroid.core.net.ApiService
import com.ryan.wanandroid.datasource.remote.response.WanResponse
import com.ryan.wanandroid.model.dto.AppUpdateDto
import com.ryan.wanandroid.model.dto.ArticleUrlRuleDto
import com.ryan.wanandroid.model.dto.DeveloperBannerDto
import com.ryan.wanandroid.model.dto.DeveloperInfoDto
import com.ryan.wanandroid.model.dto.DynamicThemeConfigDto
import com.ryan.wanandroid.model.dto.SplashAdDto
import com.ryan.wanandroid.model.dto.TestUserDto
import retrofit2.http.GET
import retrofit2.http.Headers


const val HEADER_USER_AGENT =
    "User-Agent: Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/99.0.4844.84 Safari/537.36"

interface DeveloperApi : ApiService {
    @GET("update/update.json")
    @Headers(value = [HEADER_USER_AGENT])
    suspend fun getAppVersionInfo(): WanResponse<AppUpdateDto>
    
    @GET("update/beta/update.json")
    @Headers(value = [HEADER_USER_AGENT])
    suspend fun getBetaAppVersion(): WanResponse<AppUpdateDto>
    
    @GET("update/beta/users.json")
    @Headers(value = [HEADER_USER_AGENT])
    suspend fun getTestUserList(): WanResponse<List<TestUserDto>>
    
    @GET("web/article.json")
    @Headers(value = [HEADER_USER_AGENT])
    suspend fun getWebUrlRegex(): WanResponse<List<ArticleUrlRuleDto>>
    
    @GET("about/about_me.json")
    @Headers(value = [HEADER_USER_AGENT])
    suspend fun getDeveloperInfo(): WanResponse<DeveloperInfoDto>
    
    
    @GET("config/config.json")
    @Headers(value = [HEADER_USER_AGENT])
    suspend fun getThemeConfig(): WanResponse<DynamicThemeConfigDto>
    
    @GET("advert/recommend.json")
    @Headers(value = [HEADER_USER_AGENT])
    suspend fun getDeveloperAdvert(): WanResponse<DeveloperBannerDto>
    
    @GET("advert/advert.json")
    @Headers(value = [HEADER_USER_AGENT])
    suspend fun getSplashAdvert(): WanResponse<SplashAdDto>
    
    
}