package com.ryan.wanandroid.datasource.remote.api

import androidx.annotation.IntRange
import com.ryan.devdroid.core.net.ApiService
import com.ryan.wanandroid.datasource.remote.response.WanResponse
import com.ryan.wanandroid.model.dto.ArticleDto
import com.ryan.wanandroid.model.dto.AuthDto
import com.ryan.wanandroid.model.dto.ChapterDto
import com.ryan.wanandroid.model.dto.CoinInfoDto
import com.ryan.wanandroid.model.dto.CoinRecordDto
import com.ryan.wanandroid.model.dto.CollectedArticleDto
import com.ryan.wanandroid.model.dto.CollectedLinkDto
import com.ryan.wanandroid.model.dto.CommentDto
import com.ryan.wanandroid.model.dto.HotKeyDto
import com.ryan.wanandroid.model.dto.MessageDto
import com.ryan.wanandroid.model.dto.OfficialBannerDto
import com.ryan.wanandroid.model.dto.PageDto
import com.ryan.wanandroid.model.dto.PersonalUserProfileDto
import com.ryan.wanandroid.model.dto.PopularWebsiteDto
import com.ryan.wanandroid.model.dto.ResourceNavDto
import com.ryan.wanandroid.model.dto.ToolDto
import com.ryan.wanandroid.model.dto.UserProfileDto
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface WanApi : ApiService {
    
    
    //region 首页相关
    
    /**
     * 获取首页文章
     *
     * @param page 页码
     * @param pageSize 每页的数据量 可选，如果第一次请求传入了该参数，那么后续的请求就必须传入该参数，否则将导致数据错乱
     * @return
     *
     * 注: 当请求页码为 x 时，返回的 PageDto 中的 curPage 为 (x + 1)
     */
    @GET("article/list/{page}/json")
    suspend fun getHomeArticleList(
        @Path("page") @IntRange(from = 0) page: Int,
        @Query("page_size") @IntRange(from = 1, to = 40) pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>
    
    /**
     * 获取首页Banner
     *
     * @return
     */
    @GET("banner/json")
    suspend fun getHomeBanner(): WanResponse<List<OfficialBannerDto>>
    
    /**
     * 获取常用网站
     *
     * @return
     */
    @GET("friend/json")
    suspend fun getPopularWebsites(): WanResponse<List<PopularWebsiteDto>>
    
    /**
     * 获取搜索热词
     *
     * @return
     */
    @GET("hotkey/json")
    suspend fun getSearchHotKey(): WanResponse<List<HotKeyDto>>
    
    /**
     * 获取置顶文章
     *
     * @return
     */
    @GET("article/top/json")
    suspend fun getTopArticles(): WanResponse<List<ArticleDto>>
    
    //endregion
    
    
    //region 体系
    
    /**
     *  获取知识体系数据，该接口返回的是一个树状结构
     *
     * @return
     */
    @GET("tree/json")
    suspend fun getKnowledgeCategories(): WanResponse<List<ChapterDto>>
    
    /**
     * 获取某个知识体系下的文章
     *
     * @param page 页码
     * @param id 二级分类的 id
     * @param pageSize 每页的数据量
     */
    @GET("article/list/{page}/json")
    suspend fun getArticlesByKnowledgeCategoryId(
        @Path("page") page: Int = 0, @Query("cid") id: Int, @Query("page_size") pageSize: Int?
    ): WanResponse<PageDto<ArticleDto>>
    
    /**
     * 获取某个作者的文章
     *
     * @param page 页码
     * @param author 作者昵称(不支持模糊匹配)
     */
    @GET("article/list/{page}/json")
    suspend fun getArticlesByAuthor(
        @Path("page") page: Int,
        @Query("author") author: String,
    ): WanResponse<PageDto<ArticleDto>>
    
    //endregion
    //region 资源导航
    /**
     * 获取资源导航数据
     *
     * @return
     */
    @GET("navi/json")
    suspend fun getResourceNav(): WanResponse<List<ResourceNavDto>>
    
    //endregion
    
    //region 项目
    /**
     * 获取 项目分类
     *
     * @return
     */
    @GET("project/tree/json")
    suspend fun getProjectCategories(): WanResponse<List<ChapterDto>>
    
    /**
     * 获取某个项目下的所有文章
     *
     * @param page 页码
     * @param cid 项目id
     * @param pageSize 每页数据量
     * @return
     */
    @GET("project/list/{page}/json")
    suspend fun getArticlesByProjectCategoryId(
        @Path("page") page: Int, @Query("cid") cid: Int, @Query("page_size") pageSize: Int?
    ): WanResponse<PageDto<ArticleDto>>
    
    //endregion
    
    //region 身份验证
    
    /**
     * 注册
     *
     * @param username 用户名
     * @param password 密码
     * @return
     */
    @FormUrlEncoded
    @POST("user/login")
    suspend fun login(
        @Field("username") username: String, @Field("password") password: String
    ): WanResponse<AuthDto>
    
    /**
     * 注册
     *
     * @param username 用户名
     * @param password 密码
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
     * @return
     */
    @GET("user/logout/json")
    suspend fun logout(): WanResponse<Unit>
    
    
    //endregion
    
    //region 收藏
    
    /**
     * 获取收藏的文章列表
     *
     * @param page 页码
     * @param pageSize 每页的数据量
     * @return
     */
    @GET("lg/collect/list/{page}/json")
    suspend fun getCollectedArticles(
        @Path("page") page: Int, @Query("page_size") pageSize: Int?
    ): WanResponse<PageDto<CollectedArticleDto>>
    
    /**
     * 收藏站内文章
     *
     * @param articleId 文章 id
     * @return
     */
    @POST("lg/collect/{id}/json")
    suspend fun collectArticleById(
        @Path("id") articleId: Int
    ): WanResponse<CollectedArticleDto>
    
    /**
     * 收藏站外文章
     *
     * @param title 文章标题
     * @param author 文章作者
     * @param link 文章链接
     */
    @FormUrlEncoded
    @POST("lg/collect/add/json")
    suspend fun collectExternalArticle(
        @Field("title") title: String, @Field("author") author: String, @Field("link") link: String
    ): WanResponse<CollectedArticleDto>
    
    /**
     * 编辑收藏的文章，站内站外都支持
     *
     * @param articleId 文章 id
     * @param title 文章标题
     * @param author 文章作者
     * @param link 文章链接
     */
    @FormUrlEncoded
    @POST("lg/collect/user_article/update/{id}/json")
    suspend fun updateCollectedArticle(
        @Path("id") articleId: Int,
        @Field("title") title: String,
        @Field("author") author: String,
        @Field("link") link: String,
    ): WanResponse<CollectedArticleDto>
    
    /**
     * 取消文章收藏，用于文章列表页面
     * TODO: 取消收藏的接口虽然有两个，但在业务层(Repository)最好统一入口
     * @param articleId 文章列表
     */
    @POST("lg/uncollect_originId/{id}/json")
    suspend fun deleteCollectArticleByArticleId(
        @Path("id") articleId: Int
    ): WanResponse<Unit>
    
    /**
     * 取消收藏的文章，用于我的的收藏界面
     *
     * @param articleId 文章id
     * @param originId originId 收藏之前的那篇文章本身的id，没有originId则为-1
     */
    @FormUrlEncoded
    @POST("lg/uncollect/{id}/json")
    suspend fun deleteCollectedArticleByOriginId(
        @Path("id") articleId: Int, @Field("originId") originId: Int
    ): WanResponse<Unit>
    
    /**
     * 获取收藏的网站
     *
     * @return
     */
    @GET("lg/collect/usertools/json")
    suspend fun getCollectedWebSites(): WanResponse<List<CollectedLinkDto>>
    
    /**
     * 收藏网站
     *
     * @param name 网站名称
     * @param link 网站链接
     */
    @FormUrlEncoded
    @POST("/lg/collect/addtool/json")
    suspend fun collectWebSite(
        @Field("name") name: String, @Field("link") link: String
    ): WanResponse<CollectedLinkDto>
    
    /**
     * 编辑收藏的网站
     *
     * @param id 网站id
     * @param name 网站名称
     * @param link 网站链接
     */
    @FormUrlEncoded
    @POST("lg/collect/updatetool/json")
    suspend fun updateCollectedWebSite(
        @Field("id") id: Int, @Field("name") name: String, @Field("link") link: String
    ): WanResponse<CollectedLinkDto>
    
    /**
     * 删除收藏的网站
     *
     * @param id 网站id
     */
    @FormUrlEncoded
    @POST("lg/collect/deletetool/json")
    suspend fun deleteCollectedWebSite(
        @Field("id") id: Int
    ): WanResponse<Unit>
    //endregion
    
    //region TODO工具
    //TODO
    //endregion
    
    //region 积分
    /**
     * 获取积分排行榜
     *
     * @param page 页码
     * @return
     */
    @GET("coin/rank/{page}/json")
    suspend fun getCoinRankList(
        @Path("page") page: Int
    ): WanResponse<PageDto<CoinInfoDto>>
    
    /**
     * 获取个人积分
     *
     * @return
     */
    @GET("lg/coin/userinfo/json")
    suspend fun getCoinInfo(): WanResponse<CoinInfoDto>
    
    /**
     * 获取积分的获取历史记录
     *
     * @param page 页码
     * @return
     */
    @GET("/lg/coin/list/{page}/json")
    suspend fun getCoinHistory(
        @Path("page") page: Int
    ): WanResponse<PageDto<CoinRecordDto>>
    //endregion
    
    //region 广场
    /**
     * 获取广场文章
     *
     * @param page 页码
     * @param pageSize 每页的数据量
     * @return
     */
    @GET("user_article/list/{page}/json")
    suspend fun getSquareArticles(
        @Path("page") page: Int, @Query("page_size") pageSize: Int?
    ): WanResponse<PageDto<ArticleDto>>
    
    /**
     * 获取某个用户的信息，包括 积分，文章
     *
     * @param userId 用户id
     * @param page 文章的页码
     * @return
     */
    @GET("user/{userId}/share_articles/{page}/json")
    suspend fun getUserProfile(
        @Path("userId") userId: String, @Path("page") page: Int
    ): WanResponse<UserProfileDto>
    
    /**
     * 获取 自己的信息，包括积分 文章
     *
     * @param page 文章的页码
     */
    @GET("lg/private_articles/{page}/json")
    suspend fun getMyUserProfile(
        @Path("page") page: Int
    ): WanResponse<UserProfileDto>
    
    /**
     * 删除自己分享的文章
     *
     * @param articleId 文章id
     */
    @POST("lg/user_article/delete/{id}/json")
    suspend fun deleteMySharedArticle(
        @Path("id") articleId: Int
    ): WanResponse<Unit>
    
    /**
     * 分享文章
     *
     * @param title 文章标题
     * @param link  文章链接
     * @return
     */
    @FormUrlEncoded
    @POST("lg/user_article/add/json")
    suspend fun shareArticle(
        @Field("title") title: String, @Field("link") link: String
    ): WanResponse<Unit>
    //endregion
    
    
    //region 问答
    /**
     * 获取问答列表
     *
     * @param page 页码
     * @param pageSize 每页数据量
     * @return
     */
    @GET("wenda/list/{page}/json")
    suspend fun getQuestionList(
        @Path("page") page: Int, @Query("page_size") pageSize: Int?
    ): WanResponse<PageDto<ArticleDto>>
    
    
    /**
     * 获取问答的评论
     *
     * @param id 问答id
     * @return
     */
    @GET("wenda/comments/{id}/json")
    suspend fun getQuestionComments(
        @Path("id") id: Int
    ): WanResponse<PageDto<CommentDto>>
    //endregion
    
    //region 个人信息
    /**
     * 获取自己的个人信息
     *
     * @return
     */
    @GET("user/lg/userinfo/json")
    suspend fun getMyProfile(): WanResponse<PersonalUserProfileDto>
    
    //endregion
    
    //region 信息
    /**
     * 获取已读消息
     *
     * @param page
     * @param pageSize
     * @return
     */
    @GET("message/lg/readed_list/{page}/json")
    suspend fun getReadMessage(
        @Path("page") page: Int, @Query("page_size") pageSize: Int?
    ): WanResponse<PageDto<MessageDto>>
    
    /**
     * 获取未读消息
     *
     * 注: 此接口一旦访问就会将消息标记为已读
     *
     * @return
     */
    @GET("message/lg/count_unread/json")
    suspend fun getUnReadMessage(): WanResponse<List<MessageDto>>
    
    //endregion
    
    //region 公众号
    
    /**
     * 获取微信公众号列表
     *
     * @return
     */
    @GET("wxarticle/chapters/json")
    suspend fun getOfficialAccounts(): WanResponse<List<ChapterDto>>
    
    /**
     * 获取公众号历史数据文章
     * @param id 公众号id
     * @param page 页码
     * @return
     */
    @GET("wxarticle/list/{id}/{page}/json")
    suspend fun getOfficialAccountArticles(
        @Path("id") id: Int, @Path("page") page: Int
    ): WanResponse<PageDto<ArticleDto>>
    
    /**
     * 通过关键字搜索某个公众号的文章
     * @param key 关键字
     * @param id 公众号id
     * @param page 页码
     * @param pageSize 每页数量
     *
     */
    @GET("wxarticle/list/{id}/{page}/json")
    suspend fun getArticleByKeyWordInOfficialAccountArticles(
        @Path("id") id: Int,
        @Path("page") page: Int,
        @Query("k") key: String,
        @Query("page_size") pageSize: Int? = null
    ): WanResponse<PageDto<ArticleDto>>
    //endregion
    
    //region 项目
    
    /**
     * 获取项目列表
     *
     * @param page 页码
     */
    @GET("article/listproject/{page}/json")
    suspend fun getProjects(
        @Path("page") page: Int
    ): WanResponse<PageDto<ArticleDto>>
    
    //endregion
    
    //region 工具
    /**
     * 获取工具列表
     *
     * @return
     */
    @GET("tools/list/json")
    suspend fun getToolList(): WanResponse<List<ToolDto>>
    //endregion
    
    //region 教程
    
    /**
     * 获取教程列表
     *
     * @return
     */
    @GET("chapter/547/sublist/json")
    suspend fun getBooks(): WanResponse<List<ChapterDto>>
    
    /**
     * 获取教程详细文章
     *
     * @param page 页码
     * @param cid 教程id
     * @param orderType 排序方式 1 为正序
     * @return
     */
    @GET("article/list/{page}/json")
    suspend fun getBookChapters(
        @Path("page") page: Int, @Query("cid") cid: Int, @Query("order_type") orderType: Int
    ): WanResponse<PageDto<ArticleDto>>
    
    //endregion
    
    
}