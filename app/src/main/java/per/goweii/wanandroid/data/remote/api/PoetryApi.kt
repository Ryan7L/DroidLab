package per.goweii.wanandroid.data.remote.api

import per.goweii.wanandroid.core.network.ApiService
import per.goweii.wanandroid.data.remote.dto.poetry.SentenceDataDto
import per.goweii.wanandroid.data.remote.response.PoetryResponse
import retrofit2.http.GET

/**
 * 今日诗词开放 API 接口定义（`https://v2.jinrishici.com/`）。
 *
 * 首次请求前需获取 Token 并写入 `TokenManager`；
 * 后续请求由 `TokenInterceptor` 自动注入 `X-User-Token` 请求头。
 */
interface PoetryApi : ApiService {

    /** 获取匿名用户 Token（无需携带 `X-User-Token`，响应 `data` 为持久化凭证字符串）。 */
    @GET("token")
    suspend fun getToken(): PoetryResponse<String>

    /** 获取随机推荐古诗词句子（由 `TokenInterceptor` 自动注入 `X-User-Token` 请求头）。 */
    @GET("sentence")
    suspend fun getSentence(): PoetryResponse<SentenceDataDto>
}
