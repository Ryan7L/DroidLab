package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.result.onSuccess
import per.goweii.wanandroid.data.mapper.toCollectWebsite
import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.CollectWebsiteModel
import per.goweii.wanandroid.domain.model.wan.CollectedArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.domain.model.wan.UserPageModel

/**
 * 我的收藏（文章/网址）与我的分享数据仓库。
 */
class CollectionRepository(
    private val authManager: AuthManager = AuthManager.getInstance(),
    private val wanApi: WanApi = ApiRegistry.wanApi,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
    private val articleRepository: ArticleRepository = ArticleRepository(
        wanApi = wanApi,
        eventBus = eventBus,
        expiryHandlerForRequest = authManager::expiryHandlerForRequest,
    ),
) {
    internal val authState = authManager.authState
    
    
    /** 拉取我的收藏文章分页（0-based）。 */
    suspend fun getCollectedArticles(page: Int): AppResult<PageModel<CollectedArticleModel>> =
        runAuthedDataCall(
            onAuthExpired = authManager.expiryHandlerForRequest(),
            request = { wanApi.getCollectList(page = page) },
            transform = { pageDto -> pageDto.toDomain { it.toDomain() } },
        )
    
    /** 从“我的收藏”取消收藏文章（按收藏记录 ID + 原文章 ID）。 */
    suspend fun uncollectFromMine(collectId: Int, originId: Int): AppResult<Unit> =
        runAuthedUnitCall(
            onAuthExpired = authManager.expiryHandlerForRequest(),
            request = { wanApi.uncollectFromMine(id = collectId, originId = originId) },
        ).onSuccess {
            val primaryId = if (originId > 0) originId.toLong() else collectId.toLong()
            eventBus.tryPost(
                AppEvent.ArticleCollectChanged(
                    articleId = primaryId,
                    collected = false,
                    originId = originId.takeIf { it > 0 }?.toLong(),
                    collectId = collectId.toLong(),
                ),
            )
        }
    
    /** 拉取收藏网址全量列表（保持与原版一致：按最新收藏倒序展示）。 */
    suspend fun getCollectWebsites(): AppResult<List<CollectWebsiteModel>> = runAuthedDataCall(
        onAuthExpired = authManager.expiryHandlerForRequest(),
        request = { wanApi.getCollectWebsites() },
        transform = { list -> list.map { it.toCollectWebsite() }.reversed() },
    )
    
    /** 编辑已收藏网址的名称与链接。 */
    suspend fun updateCollectWebsite(
        id: Int,
        name: String,
        link: String
    ): AppResult<CollectWebsiteModel> =
        runAuthedDataCall(
            onAuthExpired = authManager.expiryHandlerForRequest(),
            request = { wanApi.updateCollectWebsite(id = id, name = name, link = link) },
            transform = { it.toCollectWebsite() },
        )
    
    /** 删除已收藏网址（统一复用 [ArticleRepository.uncollectWebsite]，确保失效校验与事件广播一致）。 */
    suspend fun deleteCollectWebsite(id: Int): AppResult<Unit> =
        articleRepository.uncollectWebsite(collectId = id)
    
    /** 拉取当前用户自己分享的文章列表（1-based 分页）。 */
    suspend fun getMySharedArticles(page: Int): AppResult<UserPageModel> = runAuthedDataCall(
        onAuthExpired = authManager.expiryHandlerForRequest(),
        request = { wanApi.getMySharedArticles(page = page) },
        transform = { it.toDomain() },
    )
    
    /** 删除自己分享的文章，成功后广播 [AppEvent.ArticleDeleted] 同步广场等页面。 */
    suspend fun deleteMySharedArticle(articleId: Int): AppResult<Unit> = runAuthedUnitCall(
        onAuthExpired = authManager.expiryHandlerForRequest(),
        request = { wanApi.deleteMySharedArticle(articleId = articleId) },
    ).onSuccess {
        eventBus.tryPost(AppEvent.ArticleDeleted(articleId = articleId))
    }
}
