package per.goweii.wanandroid.data.remote.api

import per.goweii.wanandroid.core.network.ApiService
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.data.remote.dto.wan.BannerDto
import per.goweii.wanandroid.data.remote.dto.wan.ChapterDto
import per.goweii.wanandroid.data.remote.dto.wan.CoinInfoDto
import per.goweii.wanandroid.data.remote.dto.wan.CoinRecordDto
import per.goweii.wanandroid.data.remote.dto.wan.CollectArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.FriendLinkDto
import per.goweii.wanandroid.data.remote.dto.wan.HarmonyIndexDto
import per.goweii.wanandroid.data.remote.dto.wan.HotKeyDto
import per.goweii.wanandroid.data.remote.dto.wan.MessageDto
import per.goweii.wanandroid.data.remote.dto.wan.NavigationDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.PopularColumnDto
import per.goweii.wanandroid.data.remote.dto.wan.ShareArticlesDto
import per.goweii.wanandroid.data.remote.dto.wan.ToolDto
import per.goweii.wanandroid.data.remote.dto.wan.UserInfoDto
import per.goweii.wanandroid.data.remote.dto.wan.WendaCommentDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * WanAndroid 开放 API 接口定义。
 *
 * 基于 [WanAndroid 开放 API](https://www.wanandroid.com/blog/show/2) 官方文档并经实测核验。
 *
 * ## 通用约定
 * - **BaseUrl**: `https://www.wanandroid.com/`（统一配置在 `ApiHosts.WAN_ANDROID`）
 * - **返回格式**: 所有接口统一返回 [WanResponse]，`errorCode == 0` 表示成功，`errorCode == -1001` 表示未登录或登录失效。
 * - **分页**: 页码拼接在 URL 路径中；多数列表接口支持可选参数 `page_size`（取值 1-40），一旦传入后续翻页需保持一致。
 * - **登录态**: 需要登录的接口通过 Cookie（`loginUserName` / `token_pass`）维持会话，由 `PersistentCookieJar` 自动持久化。
 *
 * ## 页码约定（重要）
 * - **0-based（请求 page 从 0 开始，响应 curPage = page + 1）**：
 *   首页文章、体系文章、按作者搜索、最新项目、收藏文章、搜索文章、广场文章、教程文章。
 * - **1-based（请求 page 从 1 开始，响应 curPage = page）**：
 *   分类项目列表、积分排行、积分记录、分享人文章、我的分享、问答列表、消息列表、公众号历史文章。
 */
interface WanApi : ApiService {

    // ==================== 1. 首页相关 ====================

    /** 首页文章列表（页码从 0 开始）。 */
    @GET("article/list/{page}/json")
    suspend fun getArticles(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    /** 首页 Banner 列表。 */
    @GET("banner/json")
    suspend fun getBanners(): WanResponse<List<BannerDto>>

    /** 常用网站列表。 */
    @GET("friend/json")
    suspend fun getFriendLinks(): WanResponse<List<FriendLinkDto>>

    /** 搜索热词列表。 */
    @GET("hotkey/json")
    suspend fun getHotKeys(): WanResponse<List<HotKeyDto>>

    /** 首页置顶文章列表。 */
    @GET("article/top/json")
    suspend fun getTopArticles(): WanResponse<List<ArticleDto>>

    // ==================== 2. 体系 ====================

    /** 知识体系两级目录树。 */
    @GET("tree/json")
    suspend fun getSystemTree(): WanResponse<List<ChapterDto>>

    /** 知识体系下的文章列表（页码从 0 开始，[cid] 为 [getSystemTree] 返回的二级分类 ID）。 */
    @GET("article/list/{page}/json")
    suspend fun getArticlesByChapter(
        @Path("page") page: Int,
        @Query("cid") cid: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    /** 按作者昵称精确查询文章（页码从 0 开始，不支持模糊匹配）。 */
    @GET("article/list/{page}/json")
    suspend fun getArticlesByAuthor(
        @Path("page") page: Int,
        @Query("author") author: String,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 3. 导航 ====================

    /** 导航数据。 */
    @GET("navi/json")
    suspend fun getNavigation(): WanResponse<List<NavigationDto>>

    // ==================== 4. 项目 ====================

    /** 项目分类列表。 */
    @GET("project/tree/json")
    suspend fun getProjectTree(): WanResponse<List<ChapterDto>>

    /** 指定分类下的项目列表（页码从 1 开始，[cid] 为 [getProjectTree] 返回的项目分类 ID）。 */
    @GET("project/list/{page}/json")
    suspend fun getProjects(
        @Path("page") page: Int,
        @Query("cid") cid: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    /** 最新项目列表（页码从 0 开始）。 */
    @GET("article/listproject/{page}/json")
    suspend fun getLatestProjects(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 5. 用户（登录 / 注册 / 退出） ====================

    /** 用户登录（POST form-urlencoded，成功后通过 Set-Cookie 下发会话凭证）。 */
    @FormUrlEncoded
    @POST("user/login")
    suspend fun login(
        @Field("username") username: String,
        @Field("password") password: String,
    ): WanResponse<AuthDto>

    /** 用户注册（POST form-urlencoded，成功后同样下发登录 Cookie）。 */
    @FormUrlEncoded
    @POST("user/register")
    suspend fun register(
        @Field("username") username: String,
        @Field("password") password: String,
        @Field("repassword") repassword: String,
    ): WanResponse<AuthDto>

    /** 退出登录（GET，服务端下发过期 Cookie 清理会话）。 */
    @GET("user/logout/json")
    suspend fun logout(): WanResponse<Unit>

    // ==================== 6. 收藏 ====================

    /** 收藏文章列表（需登录，页码从 0 开始）。 */
    @GET("lg/collect/list/{page}/json")
    suspend fun getCollectList(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<CollectArticleDto>>

    /** 收藏站内文章（需登录）。 */
    @POST("lg/collect/{id}/json")
    suspend fun collectArticle(
        @Path("id") articleId: Int,
    ): WanResponse<Unit>

    /** 收藏站外文章（需登录）。 */
    @FormUrlEncoded
    @POST("lg/collect/add/json")
    suspend fun collectExternalArticle(
        @Field("title") title: String,
        @Field("author") author: String,
        @Field("link") link: String,
    ): WanResponse<CollectArticleDto>

    /**
     * 编辑收藏的文章（需登录，支持站内与站外文章）。
     * 注意：必须同时传入 [title]、[link]、[author]，否则服务端会将未传字段置空。
     */
    @FormUrlEncoded
    @POST("lg/collect/user_article/update/{id}/json")
    suspend fun updateCollectArticle(
        @Path("id") articleId: Int,
        @Field("title") title: String,
        @Field("link") link: String,
        @Field("author") author: String,
    ): WanResponse<Unit>

    /** 从文章列表取消收藏（需登录，[articleId] 为站内原文章 ID，对应 `ArticleDto.id`）。 */
    @POST("lg/uncollect_originId/{id}/json")
    suspend fun uncollectArticle(
        @Path("id") articleId: Int,
    ): WanResponse<Unit>

    /**
     * 从“我的收藏”列表取消收藏（需登录）。
     *
     * @param id 收藏记录 ID（`CollectArticleDto.id`），而非原文章 ID
     * @param originId 原文章 ID（`CollectArticleDto.originId`）；站外收藏无原文，固定传 `-1`
     */
    @FormUrlEncoded
    @POST("lg/uncollect/{id}/json")
    suspend fun uncollectFromMine(
        @Path("id") id: Int,
        @Field("originId") originId: Int = -1,
    ): WanResponse<Unit>

    /** 获取收藏网站列表（需登录）。 */
    @GET("lg/collect/usertools/json")
    suspend fun getCollectWebsites(): WanResponse<List<FriendLinkDto>>

    /** 收藏网址（需登录）。 */
    @FormUrlEncoded
    @POST("lg/collect/addtool/json")
    suspend fun collectWebsite(
        @Field("name") name: String,
        @Field("link") link: String,
    ): WanResponse<FriendLinkDto>

    /** 编辑收藏网站（需登录）。 */
    @FormUrlEncoded
    @POST("lg/collect/updatetool/json")
    suspend fun updateCollectWebsite(
        @Field("id") id: Int,
        @Field("name") name: String,
        @Field("link") link: String,
    ): WanResponse<FriendLinkDto>

    /** 删除收藏网站（需登录）。 */
    @FormUrlEncoded
    @POST("lg/collect/deletetool/json")
    suspend fun deleteCollectWebsite(
        @Field("id") id: Int,
    ): WanResponse<Unit>

    // ==================== 7. 搜索 ====================

    /** 搜索文章（POST，页码从 0 开始，多关键词用空格分隔）。 */
    @FormUrlEncoded
    @POST("article/query/{page}/json")
    suspend fun searchArticles(
        @Path("page") page: Int,
        @Field("k") keyword: String,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 8. 积分 ====================

    /** 积分排行榜（页码从 1 开始，服务端固定分页大小，不支持 `page_size`）。 */
    @GET("coin/rank/{page}/json")
    suspend fun getCoinRank(
        @Path("page") page: Int,
    ): WanResponse<PageDto<CoinInfoDto>>

    /** 个人积分信息（需登录）。 */
    @GET("lg/coin/userinfo/json")
    suspend fun getMyCoinInfo(): WanResponse<CoinInfoDto>

    /** 个人积分明细记录（需登录，页码从 1 开始，不支持 `page_size`）。 */
    @GET("lg/coin/list/{page}/json")
    suspend fun getCoinList(
        @Path("page") page: Int,
    ): WanResponse<PageDto<CoinRecordDto>>

    // ==================== 9. 广场 ====================

    /** 广场文章列表（页码从 0 开始）。 */
    @GET("user_article/list/{page}/json")
    suspend fun getSquareArticles(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    /** 指定用户分享的文章列表（页码从 1 开始）。 */
    @GET("user/{id}/share_articles/{page}/json")
    suspend fun getUserShareArticles(
        @Path("id") userId: Int,
        @Path("page") page: Int,
    ): WanResponse<ShareArticlesDto>

    /** 当前登录用户自己分享的文章列表（需登录，页码从 1 开始）。 */
    @GET("user/lg/private_articles/{page}/json")
    suspend fun getMySharedArticles(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<ShareArticlesDto>

    /** 删除自己分享的文章（需登录）。 */
    @POST("lg/user_article/delete/{id}/json")
    suspend fun deleteMySharedArticle(
        @Path("id") articleId: Int,
    ): WanResponse<Unit>

    /** 分享文章到广场（需登录）。 */
    @FormUrlEncoded
    @POST("lg/user_article/add/json")
    suspend fun shareArticle(
        @Field("title") title: String,
        @Field("link") link: String,
    ): WanResponse<Unit>

    // ==================== 10. 问答 ====================

    /** 问答列表（页码从 1 开始）。 */
    @GET("wenda/list/{page}/json")
    suspend fun getWendaList(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    /** 问答评论列表（默认按点赞数倒序，登录用户本人评论置顶）。 */
    @GET("wenda/comments/{id}/json")
    suspend fun getWendaComments(
        @Path("id") wendaId: Int,
    ): WanResponse<PageDto<WendaCommentDto>>

    // ==================== 11. 个人信息 ====================

    /** 获取当前登录用户详细信息（需登录，含 coinInfo / collectArticleInfo / userInfo）。 */
    @GET("user/lg/userinfo/json")
    suspend fun getUserInfo(): WanResponse<UserInfoDto>

    // ==================== 12. 站内消息 ====================

    /** 未读消息数量（需登录）。 */
    @GET("message/lg/count_unread/json")
    suspend fun getUnreadMessageCount(): WanResponse<Int>

    /** 已读消息列表（需登录，页码从 1 开始）。 */
    @GET("message/lg/readed_list/{page}/json")
    suspend fun getReadMessages(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<MessageDto>>

    /**
     * 未读消息列表（需登录，页码从 1 开始）。
     * 注意：访问后服务端会自动将该用户全部未读消息标记为已读。
     */
    @GET("message/lg/unread_list/{page}/json")
    suspend fun getUnreadMessages(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<MessageDto>>

    /** 删除指定站内消息（需登录）。 */
    @GET("message/lg/delete/{id}")
    suspend fun deleteMessage(
        @Path("id") id: Int,
    ): WanResponse<Unit>

    // ==================== 13. 公众号 ====================

    /** 公众号列表。 */
    @GET("wxarticle/chapters/json")
    suspend fun getWxArticleChapters(): WanResponse<List<ChapterDto>>

    /** 公众号历史文章（页码从 1 开始）。 */
    @GET("wxarticle/list/{id}/{page}/json")
    suspend fun getWxArticles(
        @Path("id") chapterId: Int,
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    /** 在公众号中搜索历史文章（页码从 1 开始）。 */
    @GET("wxarticle/list/{id}/{page}/json")
    suspend fun searchWxArticles(
        @Path("id") chapterId: Int,
        @Path("page") page: Int,
        @Query("k") keyword: String,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 14. 工具 ====================

    /** 开发者常用工具列表。 */
    @GET("tools/list/json")
    suspend fun getTools(): WanResponse<List<ToolDto>>

    // ==================== 15. 教程 ====================

    /** 教程列表（547 为官方固定章节 ID）。 */
    @GET("chapter/547/sublist/json")
    suspend fun getTutorials(): WanResponse<List<ChapterDto>>

    /** 教程下的文章列表（页码从 0 开始，`orderType = 1` 按目录正序返回，服务端默认 `0` 为倒序）。 */
    @GET("article/list/{page}/json")
    suspend fun getTutorialArticles(
        @Path("page") page: Int,
        @Query("cid") chapterId: Int,
        @Query("order_type") orderType: Int = 1,
        @Query("page_size") pageSize: Int? = null,
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 16. 鸿蒙专栏 ====================

    /** 鸿蒙专栏数据（包含常用链接、开源项目、常用工具三组对象）。 */
    @GET("harmony/index/json")
    suspend fun getHarmonyIndex(): WanResponse<HarmonyIndexDto>

    // ==================== 17. 最受欢迎板块 ====================

    /** 最受欢迎 - 问答板块（返回 [ArticleDto] 列表）。 */
    @GET("popular/wenda/json")
    suspend fun getPopularWenda(): WanResponse<List<ArticleDto>>

    /** 最受欢迎 - 专栏板块（返回 [PopularColumnDto] 列表）。 */
    @GET("popular/column/json")
    suspend fun getPopularColumn(): WanResponse<List<PopularColumnDto>>

    /** 最受欢迎 - 学习路线板块（返回 [ChapterDto] 列表）。 */
    @GET("popular/route/json")
    suspend fun getPopularRoute(): WanResponse<List<ChapterDto>>
}
