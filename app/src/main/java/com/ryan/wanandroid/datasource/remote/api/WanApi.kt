//package com.ryan.wanandroid.datasource.remote.api
//
//import androidx.annotation.IntRange
//import com.crayon.ryan.net.ApiService
//import com.ryan.wanandroid.model.dto.NaviDto
//import com.ryan.wanandroid.model.dto.ArticleDto
//import com.ryan.wanandroid.datasource.remote.response.WanResponse
//import com.ryan.wanandroid.model.dto.BookDto
//import com.ryan.wanandroid.model.dto.ChapterDto
//import com.ryan.wanandroid.model.dto.CoinInfoDto
//import com.ryan.wanandroid.model.dto.CoinRecordDto
//import com.ryan.wanandroid.model.dto.OfficialBannerDto
//import com.ryan.wanandroid.model.dto.PageDto
//import com.ryan.wanandroid.model.dto.UserInfoDto
//import com.ryan.wanandroid.model.dto.UserProfileDto
//import retrofit2.http.Field
//import retrofit2.http.FormUrlEncoded
//import retrofit2.http.GET
//import retrofit2.http.POST
//import retrofit2.http.Path
//import retrofit2.http.Query
//
//interface WanApi: ApiService {
//    @GET("chapter/547/sublist/json")
//    suspend fun getBooks(): WanResponse<List<BookDto>>
//
//    /**
//     * 获取首页Banner 数据
//     *
//     * @return
//     */
//    @GET("banner/json")
//    suspend fun getHomeBanner(): WanResponse<List<OfficialBannerDto>>
//
//    /**
//     * 获取首页文章
//     *
//     * @param page 页码从0开始。 需要注意的是，传入的page 为x，请求结果中显示的page为 x+1,比如 请求时 page 传入 0，结果中的 currPage 会为1
//     * @param pageSize 每页显示的条数,如果第一次传入了pageSize后，后续调都必须要传入相同的值，否者会造成页码错误，不传则使用默认值
//     *
//     * TODO: 在请求前对 page_size 做出判断，检查是否必须传 page_size
//     * @return
//     */
//    @GET("article/list/{page}/json")
//    suspend fun getHomeArticleList(
//        @Path("page") @IntRange(from = 0) page: Int,
//        @Query("page_size") @IntRange(from = 1, to = 40) pageSize: Int?
//    ): WanResponse<PageDto<ArticleDto>>
//
//    @GET("top/json")
//    suspend fun getTopArticles(): WanResponse<List<ArticleDto>>
//
//
//
//    @GET("tree/json")
//    suspend fun getChapter(): WanResponse<List<ChapterDto>>
//
//    @GET("navi/json")
//    suspend fun getNavi(): WanResponse<List<NaviDto>>
//
//    @GET("user/lg/userinfo/json")
//    suspend fun getUserProfile(): WanResponse<UserProfileDto>
//
//    @GET("lg/coin/userinfo/json")
//    suspend fun getCoinInfo(): WanResponse<CoinInfoDto>
//
//    @GET("coin/rank/{page}/json")
//    suspend fun getCoinRank(@Path("page") @IntRange(from = 1) page: Int): WanResponse<PageDto<CoinInfoDto>>
//
//    @GET("lg/coin/list/{page}/json")
//    suspend fun getCoinRecordList(@Path("page") @IntRange(from = 1) page: Int): WanResponse<PageDto<CoinRecordDto>>
//
//    @GET("lg/coin/getcount/json")
//    suspend fun getCoinCount(): WanResponse<Int>
//
//    @FormUrlEncoded
//    @POST("user/login")
//    suspend fun login(
//        @Field("username") username: String, @Field("password") password: String
//    ): WanResponse<UserInfoDto>
//
//    @FormUrlEncoded
//    @POST("user/register")
//    suspend fun register(
//        @Field("username") username: String,
//        @Field("password") password: String,
//        @Field("repassword") repassword: String
//    ): WanResponse<UserInfoDto>
//
//    @GET("user/logout/json")
//    suspend fun logout(): WanResponse<Unit>
//}