package com.ryan.dev.data.remote.api


import com.ryan.dev.common.network.ApiService
import com.ryan.dev.data.remote.dto.devdto.AdvertDto
import com.ryan.dev.data.remote.dto.devdto.AppVersionDto
import com.ryan.dev.data.remote.dto.devdto.BetaUserDto
import com.ryan.dev.data.remote.dto.devdto.DeveloperInfoDto
import com.ryan.dev.data.remote.dto.devdto.GrayConfigDto
import com.ryan.dev.data.remote.dto.devdto.HomePageDto
import com.ryan.dev.data.remote.dto.devdto.ReaderRuleDto
import com.ryan.dev.data.remote.dto.devdto.RecommendDto
import com.ryan.dev.data.remote.response.DevResponse
import retrofit2.http.GET


interface DeveloperApi : ApiService {
    
    /**
     * 获取广告弹窗
     */
    @GET("config/ad_popup.json")
    suspend fun getAdvert(): DevResponse<AdvertDto>
    
    /**
     * 获取灰色配置
     */
    @GET("config/appearance.json")
    suspend fun getGrayConfig(): DevResponse<GrayConfigDto>
    
    /**
     * 获取测试用户列表
     */
    @GET("config/beta_users.json")
    suspend fun getBetaUsers(): DevResponse<List<BetaUserDto>>
    
    /**
     * 获取应用版本信息
     */
    @GET("config/stable_version.json")
    suspend fun getAppVersion(): DevResponse<AppVersionDto>
    
    /**
     * 获取应用测试版本信息
     */
    @GET("config/beta_version.json")
    suspend fun getBetaAppVersion(): DevResponse<AppVersionDto>
    
    /**
     * 获取开发者信息
     */
    @GET("config/developer.json")
    suspend fun getDeveloperInfo(): DevResponse<DeveloperInfoDto>
    
    /**
     * 获取首页配置
     */
    @GET("config/home.json")
    suspend fun getHomePageConfig(): DevResponse<HomePageDto>
    
    /**
     * 获取阅读模式正则规则
     */
    @GET("config/reader_rules.json")
    suspend fun getReaderRules(): DevResponse<List<ReaderRuleDto>>
    
    /**
     * 获取开发者推荐banner
     */
    @GET("config/recommend.json")
    suspend fun getRecommends(): DevResponse<RecommendDto>
    
    
}