package per.goweii.wanandroid.data.remote.api

import per.goweii.wanandroid.core.network.ApiService
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.data.remote.dto.developer.BetaUserDto
import per.goweii.wanandroid.data.remote.dto.developer.DeveloperInfoDto
import per.goweii.wanandroid.data.remote.dto.developer.GrayConfigDto
import per.goweii.wanandroid.data.remote.dto.developer.HomePageDto
import per.goweii.wanandroid.data.remote.dto.developer.ReaderRuleDto
import per.goweii.wanandroid.data.remote.dto.developer.RecommendDto
import per.goweii.wanandroid.data.remote.response.DevResponse
import retrofit2.http.GET
import retrofit2.http.Headers

/**
 * 远程静态配置服务 API（Gitee 静态 JSON 仓库，对应 [per.goweii.wanandroid.data.remote.ApiHosts.DEVELOPER]）。
 */
interface DeveloperApi : ApiService {

    /** 拉取启动/首页广告弹窗配置。 */
    @GET("config/ad_popup.json")
    suspend fun getAdvert(): DevResponse<AdvertDto>

    /** 拉取全局置灰/哀悼外观开关配置。 */
    @GET("config/appearance.json")
    suspend fun getGrayConfig(): DevResponse<GrayConfigDto>

    /** 拉取内测白名单用户列表。 */
    @GET("config/beta_users.json")
    suspend fun getBetaUsers(): DevResponse<List<BetaUserDto>>

    /** 拉取正式版应用更新配置。 */
    @GET("config/stable_version.json")
    suspend fun getAppVersion(): DevResponse<AppVersionDto>

    /** 拉取内测版应用更新配置。 */
    @GET("config/beta_version.json")
    suspend fun getBetaAppVersion(): DevResponse<AppVersionDto>

    /** 拉取开发者简介与联系/赞赏配置。 */
    @GET("config/developer.json")
    suspend fun getDeveloperInfo(): DevResponse<DeveloperInfoDto>

    /** 拉取首页节日主题与背景外观配置。 */
    @GET("config/home.json")
    suspend fun getHomePageConfig(): DevResponse<HomePageDto>

    /** 拉取阅读器站点正文提取规则（显式声明 `no-cache` 以便规则热更新即时生效）。 */
    @GET("config/reader_rules.json")
    @Headers("Cache-Control: no-cache")
    suspend fun getReaderRules(): DevResponse<List<ReaderRuleDto>>

    /** 拉取开发者推荐轮播与文章底部推广位配置。 */
    @GET("config/recommend.json")
    suspend fun getRecommends(): DevResponse<RecommendDto>
}
