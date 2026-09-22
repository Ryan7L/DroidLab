package com.crayon.droidlab.data.remote.api

import com.crayon.droidlab.common.network.ApiService
import com.crayon.droidlab.data.remote.dto.SentenceDataDto
import com.crayon.droidlab.data.remote.response.PoetryResponse
import retrofit2.http.GET

/**
 * 诗词古文 API 接口定义
 *
 * 基于 [今日诗词开放接口](https://v2.jinrishici.com/)。
 *
 * ## Token 机制
 * - 首次使用前需调用 [getToken] 获取 Token 并本地持久化
 * - 后续每次请求由 [com.crayon.droidlab.common.network.interceptor.TokenInterceptor] 自动注入 `X-User-Token` Header
 * - Token 永久有效，清除本地数据后需重新获取
 * - 不同客户端不应共享同一 Token
 *
 * ## BaseUrl
 * `https://v2.jinrishici.com/`
 */
interface PoetryApi : ApiService {

    /**
     * 获取用户 Token
     *
     * - 接口：`token`
     * - 方法：GET
     * - 返回的 Token 在 `data` 字段中
     * - 首次使用时调用一次即可，之后本地持久化
     */
    @GET("token")
    suspend fun getToken(): PoetryResponse<String>

    /**
     * 获取随机古诗词句子
     *
     * - 接口：`sentence`
     * - 方法：GET
     * - 需要通过 Header `X-User-Token` 携带 Token（由 TokenInterceptor 自动注入）
     *
     * @see getToken
     */
    @GET("sentence")
    suspend fun getSentence(): PoetryResponse<SentenceDataDto>
}
