package com.crayon.droidlab.data.remote.api

import com.crayon.droidlab.common.network.ApiService
import com.crayon.droidlab.data.remote.dto.TrendingDto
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
 * - `baidu` — 百度热搜
 * - `weibo` — 微博热搜
 * - `zhihu` — 知乎热榜
 * - `bilibili` — 哔哩哔哩
 * - `douyin` — 抖音
 * - `github` — GitHub Trending
 * - `hackernews` — Hacker News
 * - `juejin` — 掘金
 * - `v2ex` — V2EX
 * - 更多平台见 API 文档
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
     * @param platform 平台代码（如 "baidu"、"weibo"、"zhihu"）
     */
    @GET("dailynews")
    @Headers(HEADER_USER_AGENT)
    suspend fun getDailyNews(@Query("platform") platform: String): TrendingResponse<TrendingDto>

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
