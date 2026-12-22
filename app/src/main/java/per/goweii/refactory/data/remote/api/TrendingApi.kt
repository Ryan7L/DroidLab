package per.goweii.refactory.data.remote.api

import per.goweii.refactory.network.ApiService
import per.goweii.refactory.data.remote.HEADER_USER_AGENT
import per.goweii.refactory.data.remote.dto.trending.TrendingDto
import per.goweii.refactory.data.remote.dto.trending.TrendingPlatform
import per.goweii.refactory.data.remote.dto.trending.WebsiteMetaDto
import per.goweii.refactory.data.remote.response.TrendingResponse
import per.goweii.refactory.data.remote.response.WebsiteMetaResponse
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

/**
 * 每日热点新闻第三方 API 接口定义（`https://news.orz.ai/api/v1/`）。
 *
 * 注意：实测上游 `news.orz.ai/api/v1/` 现阶段可能返回 HTTP 404，调用方需做好降级容错或替换源站。
 */
interface TrendingApi : ApiService {

    /** 按平台编码拉取每日热点新闻列表（需伪装桌面浏览器 User-Agent）。 */
    @GET("dailynews")
    @Headers(HEADER_USER_AGENT)
    suspend fun getDailyNews(@Query("platform") platform: String): TrendingResponse<TrendingDto>

    /** 按强类型 [TrendingPlatform] 拉取每日热点新闻列表。 */
    suspend fun getDailyNews(platform: TrendingPlatform): TrendingResponse<TrendingDto> =
        getDailyNews(platform.code)

    /** 随机选取一个技术类平台拉取每日热点新闻。 */
    suspend fun getRandomTechNews(): TrendingResponse<TrendingDto> =
        getDailyNews(TrendingPlatform.randomTech())

    /** 解析指定目标网页的基础元信息（标题、描述、Open Graph 与 Favicon）。 */
    @GET("tools/website-meta")
    @Headers(HEADER_USER_AGENT)
    suspend fun getWebsiteMeta(@Query("url") url: String): WebsiteMetaResponse<WebsiteMetaDto>
}
