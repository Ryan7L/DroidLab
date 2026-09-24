package com.crayon.droidlab.data.remote.api

import com.crayon.droidlab.common.network.ApiService
import com.crayon.droidlab.data.remote.dto.TrendingDto
import com.crayon.droidlab.data.remote.dto.TrendingPlatform
import com.crayon.droidlab.data.remote.dto.WebsiteMetaDto
import com.crayon.droidlab.data.remote.response.TrendingResponse
import com.crayon.droidlab.data.remote.response.WebsiteMetaResponse
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

/**
 * 每日热点新闻 API 接口定义
 *
 * 基于 [每日热点新闻 API](https://news.orz.ai/api/v1/dailynews)。
 * 数据大约每半小时自动刷新一次，支持多个平台的实时热点新闻。
 *
 * 无需登录，无需 Token。
 *
 * ## 支持的平台
 * 通过 [TrendingPlatform] 枚举查看完整列表，按分类（TECH / NEWS / FINANCE）筛选。
 *
 * ## BaseUrl
 * `https://news.orz.ai/api/v1/`
 */
interface TrendingApi : ApiService {

    /**
     * 获取指定平台的每日热点新闻列表
     *
     * - 接口：`dailynews`
     * - 方法：GET
     * - 无需登录
     *
     * @param platform 平台代码（[TrendingPlatform.code]）
     */
    @GET("dailynews")
    @Headers(HEADER_USER_AGENT)
    suspend fun getDailyNews(@Query("platform") platform: String): TrendingResponse<TrendingDto>

    /**
     * 获取指定平台的每日热点新闻列表
     *
     * @param platform 平台枚举
     */
    suspend fun getDailyNews(platform: TrendingPlatform): TrendingResponse<TrendingDto> =
        getDailyNews(platform.code)

    /**
     * 随机获取一个编程 & 技术类平台的热点新闻
     *
     * 从 [TrendingPlatform.TECH_PLATFORMS] 中随机选取一个平台，
     * 适合在首页展示时提供多样化的内容来源。
     */
    suspend fun getRandomTechNews(): TrendingResponse<TrendingDto> =
        getDailyNews(TrendingPlatform.randomTech())

    /**
     * 获取网站基础信息（Meta 标签）
     *
     * - 接口：`tools/website-meta`
     * - 方法：GET
     * - 无需登录
     * - 返回指定 URL 的 Meta 信息（title、description、og:image 等）和 favicon
     *
     * @param url 目标网站 URL
     */
    @GET("tools/website-meta")
    @Headers(HEADER_USER_AGENT)
    suspend fun getWebsiteMeta(@Query("url") url: String): WebsiteMetaResponse<WebsiteMetaDto>
}
