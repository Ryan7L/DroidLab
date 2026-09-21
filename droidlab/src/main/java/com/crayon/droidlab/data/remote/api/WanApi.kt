package com.crayon.droidlab.data.remote.api

import com.crayon.droidlab.common.network.ApiService
import com.crayon.droidlab.data.remote.dto.ArticleDto
import com.crayon.droidlab.data.remote.dto.AuthDto
import com.crayon.droidlab.data.remote.dto.BannerDto
import com.crayon.droidlab.data.remote.dto.ChapterDto
import com.crayon.droidlab.data.remote.dto.CoinInfoDto
import com.crayon.droidlab.data.remote.dto.FriendLinkDto
import com.crayon.droidlab.data.remote.dto.HotKeyDto
import com.crayon.droidlab.data.remote.dto.MessageDto
import com.crayon.droidlab.data.remote.dto.NaviDto
import com.crayon.droidlab.data.remote.dto.PageDto
import com.crayon.droidlab.data.remote.dto.ShareArticlesDto
import com.crayon.droidlab.data.remote.dto.ToolDto
import com.crayon.droidlab.data.remote.dto.UserInfoDto
import com.crayon.droidlab.common.base.paging.PageStart
import com.crayon.droidlab.common.base.paging.WanPagingCursor
import com.crayon.droidlab.data.remote.response.WanResponse
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * WanAndroid 开放 API 接口定义
 *
 * 基于 [WanAndroid 开放 API](https://www.wanandroid.com/blog/show/2) 文档，
 * 涵盖首页、体系、导航、项目、用户、收藏、搜索、积分、广场、消息等全部能力。
 *
 * ## 通用约定
 * - **BaseUrl**: `https://wanandroid.com/`
 * - **返回格式**: 所有接口统一返回 `WanResponse<T>`，其中 `errorCode == 0` 表示成功，`errorCode == -1001` 表示登录失效。
 * - **分页**: 页码拼接在 URL 路径中；支持可选参数 `page_size`（取值 1-40），一旦传入后续请求需保持一致。
 * - **登录态**: 需要登录的接口通过 Cookie 维持会话，客户端需持久化 Cookie。
 *
 * ## 页码约定（重要）
 *
 * WanAndroid 的分页接口存在两种页码起始方式（早期 0-based，后期 1-based，官方无法统一），
 * 而且**请求页码**与**响应 `curPage`**的对应关系也不一致：
 *
 * | 页码约定 | 请求页码 | 响应 curPage | 请求 == 响应？ | 适用接口 |
 * |---------|---------|-------------|--------------|---------|
 * | [PageStart.ZERO] | 从 0 开始 | curPage = 请求页码 + 1 | ❌ 不一致 | 首页文章、广场、收藏、搜索、最新项目、教程文章 |
 * | [PageStart.ONE]  | 从 1 开始 | curPage = 请求页码 | ✅ 一致 | 项目列表、积分、问答、公众号、消息、分享文章 |
 *
 * 使用 [WanPagingCursor] 可以自动处理上述差异，上层代码只需声明 [PageStart] 即可。
 *
 * ## 命名规范
 * - DTO 后缀：`xxxDto`
 * - 方法命名：`get` + 业务名（列表用复数）
 */
interface WanApi : ApiService {

    // ==================== 1. 首页相关 ====================

    /**
     * 获取首页文章列表
     *
     * - 接口：`article/list/{page}/json`
     * - 方法：GET
     * - 参数：`page` — 页码，从 **0** 开始
     * - 可选参数：`page_size` — 每页数量，取值 [1, 40]
     * - ⚠️ **页码约定：[PageStart.ZERO]** — 请求页码与响应 curPage 不一致（请求 0 → 响应 curPage=1）
     *
     * 注意：
     * - `author` 与 `shareUser` 互斥，分享类文章 `author` 为 null
     * - `superChapterId` 实际是一级分类第一个子类目的 id，用于拼接跳转 URL
     */
    @GET("article/list/{page}/json")
    suspend fun getArticles(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    /**
     * 获取首页 Banner 列表
     *
     * - 接口：`banner/json`
     * - 方法：GET
     * - 无需登录
     */
    @GET("banner/json")
    suspend fun getBanners(): WanResponse<List<BannerDto>>

    /**
     * 获取常用网站列表
     *
     * - 接口：`friend/json`
     * - 方法：GET
     * - 无需登录
     */
    @GET("friend/json")
    suspend fun getFriendLinks(): WanResponse<List<FriendLinkDto>>

    /**
     * 获取搜索热词
     *
     * - 接口：`hotkey/json`
     * - 方法：GET
     * - 返回当前搜索频率最高的关键词列表
     */
    @GET("hotkey/json")
    suspend fun getHotKeys(): WanResponse<List<HotKeyDto>>

    /**
     * 获取置顶文章
     *
     * - 接口：`article/top/json`
     * - 方法：GET
     * - 置顶文章会在首页文章列表顶部展示
     */
    @GET("article/top/json")
    suspend fun getTopArticles(): WanResponse<List<ArticleDto>>

    // ==================== 2. 体系 ====================

    /**
     * 获取体系数据（知识树）
     *
     * - 接口：`tree/json`
     * - 方法：GET
     * - 返回两级树结构：一级分类 → 二级分类（children）
     * - 二级分类的 `id` 用于查询该分类下的文章
     */
    @GET("tree/json")
    suspend fun getSystemTree(): WanResponse<List<ChapterDto>>

    /**
     * 获取知识体系下的文章列表
     *
     * - 接口：`article/list/{page}/json?cid={cid}`
     * - 方法：GET
     * - 参数：
     *   - `page` — 页码，从 **0** 开始
     *   - `cid` — 分类 id（来自体系数据的二级分类）
     * - ⚠️ **页码约定：[PageStart.ZERO]** — 请求页码与响应 curPage 不一致（请求 0 → 响应 curPage=1）
     */
    @GET("article/list/{page}/json")
    suspend fun getArticlesByChapter(
        @Path("page") page: Int,
        @Query("cid") cid: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    /**
     * 按作者昵称搜索文章
     *
     * - 接口：`article/list/{page}/json?author={author}`
     * - 方法：GET
     * - 参数：
     *   - `page` — 页码，从 **0** 开始
     *   - `author` — 作者昵称，**不支持模糊匹配**
     * - ⚠️ **页码约定：[PageStart.ZERO]** — 请求页码与响应 curPage 不一致（请求 0 → 响应 curPage=1）
     */
    @GET("article/list/{page}/json")
    suspend fun getArticlesByAuthor(
        @Path("page") page: Int,
        @Query("author") author: String,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 3. 导航 ====================

    /**
     * 获取导航数据
     *
     * - 接口：`navi/json`
     * - 方法：GET
     * - 返回导航分类列表，每个分类下包含一组文章
     */
    @GET("navi/json")
    suspend fun getNavigation(): WanResponse<List<NaviDto>>

    // ==================== 4. 项目 ====================

    /**
     * 获取项目分类列表
     *
     * - 接口：`project/tree/json`
     * - 方法：GET
     * - 返回扁平的分类列表，每个分类的 `id` 用于获取该分类下的项目
     */
    @GET("project/tree/json")
    suspend fun getProjectTree(): WanResponse<List<ChapterDto>>

    /**
     * 获取项目列表（按分类）
     *
     * - 接口：`project/list/{page}/json?cid={cid}`
     * - 方法：GET
     * - 参数：
     *   - `page` — 页码，从 **1** 开始（注意与文章列表不同）
     *   - `cid` — 分类 id（来自项目分类接口）
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     *
     * 项目文章比普通文章多出 `projectLink`（项目仓库地址）和 `envelopePic`（封面图）字段。
     */
    @GET("project/list/{page}/json")
    suspend fun getProjects(
        @Path("page") page: Int,
        @Query("cid") cid: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    /**
     * 获取最新项目列表（首页第二个 Tab）
     *
     * - 接口：`article/listproject/{page}/json`
     * - 方法：GET
     * - 参数：`page` — 页码，从 **0** 开始
     * - ⚠️ **页码约定：[PageStart.ZERO]** — 请求页码与响应 curPage 不一致（请求 0 → 响应 curPage=1）
     * - 按时间分页展示所有项目
     */
    @GET("article/listproject/{page}/json")
    suspend fun getLatestProjects(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 5. 用户（登录 / 注册 / 退出） ====================

    /**
     * 用户登录
     *
     * - 接口：`user/login`
     * - 方法：POST（form-urlencoded）
     * - 参数：`username` — 用户名；`password` — 密码
     * - 登录成功后服务端通过 Set-Cookie 返回会话凭证，客户端需持久化 Cookie
     *
     * @param username 用户名
     * @param password 密码
     */
    @FormUrlEncoded
    @POST("user/login")
    suspend fun login(
        @Field("username") username: String,
        @Field("password") password: String
    ): WanResponse<AuthDto>

    /**
     * 用户注册
     *
     * - 接口：`user/register`
     * - 方法：POST（form-urlencoded）
     * - 参数：`username`、`password`、`repassword`
     *
     * @param username   用户名
     * @param password   密码
     * @param repassword 确认密码
     */
    @FormUrlEncoded
    @POST("user/register")
    suspend fun register(
        @Field("username") username: String,
        @Field("password") password: String,
        @Field("repassword") repassword: String
    ): WanResponse<AuthDto>

    /**
     * 退出登录
     *
     * - 接口：`user/logout/json`
     * - 方法：GET
     * - 服务端会让客户端清除 Cookie（max-Age=0）
     */
    @GET("user/logout/json")
    suspend fun logout(): WanResponse<Unit>

    // ==================== 6. 收藏 ====================

    /**
     * 获取收藏文章列表
     *
     * - 接口：`lg/collect/list/{page}/json`
     * - 方法：GET
     * - 需要登录
     * - 参数：`page` — 页码，从 **0** 开始
     * - ⚠️ **页码约定：[PageStart.ZERO]** — 请求页码与响应 curPage 不一致（请求 0 → 响应 curPage=1）
     */
    @GET("lg/collect/list/{page}/json")
    suspend fun getCollectList(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    /**
     * 收藏站内文章
     *
     * - 接口：`lg/collect/{id}/json`
     * - 方法：POST
     * - 需要登录
     * - 参数：`id` — 文章 id，拼接在 URL 路径中
     *
     * @param articleId 文章 id
     */
    @POST("lg/collect/{id}/json")
    suspend fun collectArticle(
        @Path("id") articleId: Int
    ): WanResponse<Unit>

    /**
     * 收藏站外文章
     *
     * - 接口：`lg/collect/add/json`
     * - 方法：POST（form-urlencoded）
     * - 需要登录
     *
     * @param title  文章标题
     * @param author 作者
     * @param link   文章链接
     */
    @FormUrlEncoded
    @POST("lg/collect/add/json")
    suspend fun collectExternalArticle(
        @Field("title") title: String,
        @Field("author") author: String,
        @Field("link") link: String
    ): WanResponse<Unit>

    /**
     * 编辑收藏的文章
     *
     * - 接口：`lg/collect/user_article/update/{id}/json`
     * - 方法：POST（form-urlencoded）
     * - 需要登录
     * - 支持站内和站外文章
     *
     * 注意：调用此接口必须同时传入 title、link、author，否则会被置为空字符串。
     *
     * @param articleId 文章 id
     * @param title     文章标题
     * @param link      文章链接
     * @param author    作者
     */
    @FormUrlEncoded
    @POST("lg/collect/user_article/update/{id}/json")
    suspend fun updateCollectArticle(
        @Path("id") articleId: Int,
        @Field("title") title: String,
        @Field("link") link: String,
        @Field("author") author: String
    ): WanResponse<Unit>

    /**
     * 取消收藏（从文章列表触发）
     *
     * - 接口：`lg/uncollect_originId/{id}/json`
     * - 方法：POST
     * - 需要登录
     * - 参数：`id` — 文章列表中的文章 id
     *
     * @param articleId 文章 id
     */
    @POST("lg/uncollect_originId/{id}/json")
    suspend fun uncollectArticle(
        @Path("id") articleId: Int
    ): WanResponse<Unit>

    /**
     * 取消收藏（从我的收藏页面触发）
     *
     * - 接口：`lg/uncollect/{id}/json`
     * - 方法：POST（form-urlencoded）
     * - 需要登录
     * - 参数：`id` — 收藏列表中的 id；`originId` — 原文章 id（主动添加的为 -1）
     *
     * @param id       收藏 id
     * @param originId 原文章 id，无则为 -1
     */
    @FormUrlEncoded
    @POST("lg/uncollect/{id}/json")
    suspend fun uncollectFromMine(
        @Path("id") id: Int,
        @Field("originId") originId: Int = -1
    ): WanResponse<Unit>

    /**
     * 获取收藏网站列表
     *
     * - 接口：`lg/collect/usertools/json`
     * - 方法：GET
     * - 需要登录
     */
    @GET("lg/collect/usertools/json")
    suspend fun getCollectWebsites(): WanResponse<List<FriendLinkDto>>

    /**
     * 收藏网址
     *
     * - 接口：`lg/collect/addtool/json`
     * - 方法：POST（form-urlencoded）
     * - 需要登录
     *
     * @param name 网站名称
     * @param link 网站链接
     */
    @FormUrlEncoded
    @POST("lg/collect/addtool/json")
    suspend fun collectWebsite(
        @Field("name") name: String,
        @Field("link") link: String
    ): WanResponse<Unit>

    /**
     * 编辑收藏网站
     *
     * - 接口：`lg/collect/updatetool/json`
     * - 方法：POST（form-urlencoded）
     * - 需要登录
     *
     * @param id   网站 id
     * @param name 网站名称
     * @param link 网站链接
     */
    @FormUrlEncoded
    @POST("lg/collect/updatetool/json")
    suspend fun updateCollectWebsite(
        @Field("id") id: Int,
        @Field("name") name: String,
        @Field("link") link: String
    ): WanResponse<Unit>

    /**
     * 删除收藏网站
     *
     * - 接口：`lg/collect/deletetool/json`
     * - 方法：POST（form-urlencoded）
     * - 需要登录
     *
     * @param id 网站 id
     */
    @FormUrlEncoded
    @POST("lg/collect/deletetool/json")
    suspend fun deleteCollectWebsite(
        @Field("id") id: Int
    ): WanResponse<Unit>

    // ==================== 7. 搜索 ====================

    /**
     * 搜索文章
     *
     * - 接口：`article/query/{page}/json`
     * - 方法：POST（form-urlencoded）
     * - 参数：
     *   - `page` — 页码，从 **0** 开始
     *   - `k` — 搜索关键词，支持多个关键词用空格隔开
     * - ⚠️ **页码约定：[PageStart.ZERO]** — 请求页码与响应 curPage 不一致（请求 0 → 响应 curPage=1）
     *
     * @param page     页码
     * @param keyword  搜索关键词
     * @param pageSize 每页数量，取值 [1, 40]
     */
    @FormUrlEncoded
    @POST("article/query/{page}/json")
    suspend fun searchArticles(
        @Path("page") page: Int,
        @Field("k") keyword: String,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 8. 积分 ====================

    /**
     * 获取积分排行榜
     *
     * - 接口：`coin/rank/{page}/json`
     * - 方法：GET
     * - 参数：`page` — 页码，从 **1** 开始
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     */
    @GET("coin/rank/{page}/json")
    suspend fun getCoinRank(
        @Path("page") page: Int
    ): WanResponse<PageDto<CoinInfoDto>>

    /**
     * 获取个人积分信息
     *
     * - 接口：`lg/coin/userinfo/json`
     * - 方法：GET
     * - 需要登录
     */
    @GET("lg/coin/userinfo/json")
    suspend fun getMyCoinInfo(): WanResponse<CoinInfoDto>

    /**
     * 获取个人积分获取记录
     *
     * - 接口：`lg/coin/list/{page}/json`
     * - 方法：GET
     * - 需要登录
     * - 参数：`page` — 页码，从 **1** 开始
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     */
    @GET("lg/coin/list/{page}/json")
    suspend fun getCoinList(
        @Path("page") page: Int
    ): WanResponse<PageDto<CoinInfoDto>>

    // ==================== 9. 广场 ====================

    /**
     * 获取广场列表数据
     *
     * - 接口：`user_article/list/{page}/json`
     * - 方法：GET
     * - 参数：`page` — 页码，从 **0** 开始
     * - ⚠️ **页码约定：[PageStart.ZERO]** — 请求页码与响应 curPage 不一致（请求 0 → 响应 curPage=1）
     * - 可能出现返回列表数据 < 每页数量，因为有自见文章被过滤
     */
    @GET("user_article/list/{page}/json")
    suspend fun getSquareArticles(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    /**
     * 获取分享人对应的文章列表
     *
     * - 接口：`user/{id}/share_articles/{page}/json`
     * - 方法：GET
     * - 参数：
     *   - `id` — 用户 id
     *   - `page` — 页码，从 **1** 开始
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     * - 返回数据包含该用户的积分信息和分享的文章列表
     *
     * @param userId 用户 id
     * @param page   页码
     */
    @GET("user/{id}/share_articles/{page}/json")
    suspend fun getUserShareArticles(
        @Path("id") userId: Int,
        @Path("page") page: Int
    ): WanResponse<ShareArticlesDto>

    /**
     * 获取自己分享的文章列表
     *
     * - 接口：`user/lg/private_articles/{page}/json`
     * - 方法：GET
     * - 需要登录
     * - 参数：`page` — 页码，从 **1** 开始
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     */
    @GET("user/lg/private_articles/{page}/json")
    suspend fun getMySharedArticles(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    /**
     * 删除自己分享的文章
     *
     * - 接口：`lg/user_article/delete/{id}/json`
     * - 方法：POST
     * - 需要登录
     *
     * @param articleId 文章 id
     */
    @POST("lg/user_article/delete/{id}/json")
    suspend fun deleteMySharedArticle(
        @Path("id") articleId: Int
    ): WanResponse<Unit>

    /**
     * 分享文章到广场
     *
     * - 接口：`lg/user_article/add/json`
     * - 方法：POST（form-urlencoded）
     * - 需要登录
     * - CSDN、简书等链接会直接通过审核，否则只能在自己的分享列表中查看
     *
     * @param title 文章标题
     * @param link  文章链接
     */
    @FormUrlEncoded
    @POST("lg/user_article/add/json")
    suspend fun shareArticle(
        @Field("title") title: String,
        @Field("link") link: String
    ): WanResponse<Unit>

    // ==================== 10. 问答 ====================

    /**
     * 获取问答列表
     *
     * - 接口：`wenda/list/{page}/json`
     * - 方法：GET
     * - 参数：`page` — 页码，从 **1** 开始
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     */
    @GET("wenda/list/{page}/json")
    suspend fun getWendaList(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    /**
     * 获取问答评论列表
     *
     * - 接口：`wenda/comments/{id}/json`
     * - 方法：GET
     * - 默认以点赞数倒序排列，当前用户登录时本人评论会置顶
     *
     * @param wendaId 问答 id
     */
    @GET("wenda/comments/{id}/json")
    suspend fun getWendaComments(
        @Path("id") wendaId: Int
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 11. 个人信息 ====================

    /**
     * 获取当前登录用户的详细信息
     *
     * - 接口：`user/lg/userinfo/json`
     * - 方法：GET
     * - 需要登录
     * - 返回包含积分信息 [CoinInfoDto] 和用户信息 [AuthDto]
     */
    @GET("user/lg/userinfo/json")
    suspend fun getUserInfo(): WanResponse<UserInfoDto>

    // ==================== 12. 站内消息 ====================

    /**
     * 获取未读消息数量
     *
     * - 接口：`message/lg/count_unread/json`
     * - 方法：GET
     * - 需要登录
     */
    @GET("message/lg/count_unread/json")
    suspend fun getUnreadMessageCount(): WanResponse<Int>

    /**
     * 获取已读消息列表
     *
     * - 接口：`message/lg/readed_list/{page}/json`
     * - 方法：GET
     * - 需要登录
     * - 参数：`page` — 页码，从 **1** 开始
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     */
    @GET("message/lg/readed_list/{page}/json")
    suspend fun getReadMessages(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<MessageDto>>

    /**
     * 获取未读消息列表
     *
     * - 接口：`message/lg/unread_list/{page}/json`
     * - 方法：GET
     * - 需要登录
     * - 参数：`page` — 页码，从 **1** 开始
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     *
     * **注意**：访问此接口后，所有该用户的消息会被标记为已读，
     * 后续只能从已读消息列表获取。如仅需未读数量，请使用 [getUnreadMessageCount]。
     */
    @GET("message/lg/unread_list/{page}/json")
    suspend fun getUnreadMessages(
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<MessageDto>>

    // ==================== 13. 公众号 ====================

    /**
     * 获取公众号列表
     *
     * - 接口：`wxarticle/chapters/json`
     * - 方法：GET
     * - 返回微信公众号分类列表，`id` 用于获取该公众号的文章
     */
    @GET("wxarticle/chapters/json")
    suspend fun getWxArticleChapters(): WanResponse<List<ChapterDto>>

    /**
     * 获取公众号历史文章
     *
     * - 接口：`wxarticle/list/{id}/{page}/json`
     * - 方法：GET
     * - 参数：
     *   - `id` — 公众号 id
     *   - `page` — 页码，从 **1** 开始
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     *
     * @param chapterId 公众号 id
     * @param page      页码
     */
    @GET("wxarticle/list/{id}/{page}/json")
    suspend fun getWxArticles(
        @Path("id") chapterId: Int,
        @Path("page") page: Int,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    /**
     * 在公众号中搜索历史文章
     *
     * - 接口：`wxarticle/list/{id}/{page}/json?k={keyword}`
     * - 方法：GET
     * - 参数：
     *   - `id` — 公众号 id
     *   - `page` — 页码，从 **1** 开始
     *   - `k` — 搜索关键词
     * - ✅ **页码约定：[PageStart.ONE]** — 请求页码与响应 curPage 一致（请求 1 → 响应 curPage=1）
     *
     * @param chapterId 公众号 id
     * @param page      页码
     * @param keyword   搜索关键词
     */
    @GET("wxarticle/list/{id}/{page}/json")
    suspend fun searchWxArticles(
        @Path("id") chapterId: Int,
        @Path("page") page: Int,
        @Query("k") keyword: String,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 14. 工具 ====================

    /**
     * 获取工具列表
     *
     * - 接口：`tools/list/json`
     * - 方法：GET
     * - 注意：单个工具的详情页可能未适配移动端
     */
    @GET("tools/list/json")
    suspend fun getTools(): WanResponse<List<ToolDto>>

    // ==================== 15. 教程 ====================

    /**
     * 获取教程列表
     *
     * - 接口：`chapter/547/sublist/json`
     * - 方法：GET
     * - 547 为固定值，不会变化
     * - 返回教程分类列表，`id` 用于获取该教程下的文章
     */
    @GET("chapter/547/sublist/json")
    suspend fun getTutorials(): WanResponse<List<ChapterDto>>

    /**
     * 获取教程下的文章列表
     *
     * - 接口：`article/list/{page}/json?cid={cid}&order_type=1`
     * - 方法：GET
     * - 参数：
     *   - `page` — 页码，从 **0** 开始
     *   - `cid` — 教程 id（来自教程列表接口）
     *   - `order_type` — 排序方式，`1` 表示正序（保持目录结构）
     * - ⚠️ **页码约定：[PageStart.ZERO]** — 请求页码与响应 curPage 不一致（请求 0 → 响应 curPage=1）
     *
     * @param page      页码
     * @param chapterId 教程 id
     */
    @GET("article/list/{page}/json")
    suspend fun getTutorialArticles(
        @Path("page") page: Int,
        @Query("cid") chapterId: Int,
        @Query("order_type") orderType: Int = 1,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>

    // ==================== 16. 鸿蒙专栏 ====================

    /**
     * 获取鸿蒙专栏数据
     *
     * - 接口：`harmony/index/json`
     * - 方法：GET
     * - 返回三类数据：常用链接、开源项目、常用工具
     * - 各分类下的对象可复用 [ChapterDto]
     */
    @GET("harmony/index/json")
    suspend fun getHarmonyIndex(): WanResponse<List<ChapterDto>>

    // ==================== 17. 最受欢迎板块 ====================

    /**
     * 获取最受欢迎 - 问答板块
     *
     * - 接口：`popular/wenda/json`
     * - 方法：GET
     */
    @GET("popular/wenda/json")
    suspend fun getPopularWenda(): WanResponse<List<ChapterDto>>

    /**
     * 获取最受欢迎 - 专栏板块
     *
     * - 接口：`popular/column/json`
     * - 方法：GET
     */
    @GET("popular/column/json")
    suspend fun getPopularColumn(): WanResponse<List<ChapterDto>>

    /**
     * 获取最受欢迎 - 路线板块
     *
     * - 接口：`popular/route/json`
     * - 方法：GET
     */
    @GET("popular/route/json")
    suspend fun getPopularRoute(): WanResponse<List<ChapterDto>>
}
