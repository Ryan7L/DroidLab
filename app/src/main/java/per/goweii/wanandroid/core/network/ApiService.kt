package per.goweii.wanandroid.core.network

/**
 * Retrofit API 服务标记接口。
 *
 * 所有 Retrofit 接口均需实现此接口，以确保 [RetrofitClient.getService] 在编译期具备泛型约束。
 *
 * 示例：
 * ```kotlin
 * interface ArticleApiService : ApiService {
 *     @GET("article/list/{page}/json")
 *     suspend fun getArticles(@Path("page") page: Int): WanResponse<ArticlePageDto>
 * }
 * ```
 */
interface ApiService
