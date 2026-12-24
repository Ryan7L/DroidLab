package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.data.mapper.toCollectWebsite
import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.CollectWebsiteModel
import per.goweii.wanandroid.domain.model.wan.CollectedArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.domain.model.wan.UserPageModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.network.error.ApiException
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.result.onSuccess

/**
 * 我的收藏（文章/网址）与我的分享数据仓库。
 */
class CollectionRepository(
    private val authManager: AuthManager = AuthManager.getInstance(),
    private val wanApi: WanApi = ApiManager.wanApi,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) {

    /** 拉取我的收藏文章分页（0-based）。 */
    suspend fun getCollectedArticles(page: Int): AppResult<PageModel<CollectedArticleModel>> = runNetworkCall {
        val response = wanApi.getCollectList(page = page)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData().toDomain { it.toDomain() }
    }

    /** 从“我的收藏”取消收藏文章（按收藏记录 ID + 原文章 ID）。 */
    suspend fun uncollectFromMine(collectId: Int, originId: Int): AppResult<Unit> = runNetworkCall {
        val response = wanApi.uncollectFromMine(id = collectId, originId = originId)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.checkSuccess()
    }.onSuccess {
        val primaryId = if (originId > 0) originId.toLong() else collectId.toLong()
        eventBus.tryPost(
            AppEvent.ArticleCollectChanged(
                articleId = primaryId,
                collected = false,
                originId = originId.takeIf { it > 0 }?.toLong(),
            ),
        )
    }

    /** 拉取收藏网址全量列表（保持与原版一致：按最新收藏倒序展示）。 */
    suspend fun getCollectWebsites(): AppResult<List<CollectWebsiteModel>> = runNetworkCall {
        val response = wanApi.getCollectWebsites()
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData().map { it.toCollectWebsite() }.reversed()
    }

    /** 编辑已收藏网址的名称与链接。 */
    suspend fun updateCollectWebsite(id: Int, name: String, link: String): AppResult<CollectWebsiteModel> =
        runNetworkCall {
            val response = wanApi.updateCollectWebsite(id = id, name = name, link = link)
            if (response.isAuthExpired) {
                authManager.handleAuthExpired(response.message)
                throw ApiException(code = response.code, displayMessage = response.message)
            }
            response.requireData().toCollectWebsite()
        }

    /** 删除已收藏网址。 */
    suspend fun deleteCollectWebsite(id: Int): AppResult<Unit> = runNetworkCall {
        val response = wanApi.deleteCollectWebsite(id = id)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.checkSuccess()
    }.onSuccess {
        eventBus.tryPost(AppEvent.WebsiteCollectChanged(collectId = id, collected = false))
    }

    /** 拉取当前用户自己分享的文章列表（1-based 分页）。 */
    suspend fun getMySharedArticles(page: Int): AppResult<UserPageModel> = runNetworkCall {
        val response = wanApi.getMySharedArticles(page = page)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData().toDomain()
    }

    /** 删除自己分享的文章，成功后广播 [AppEvent.ArticleDeleted] 同步广场等页面。 */
    suspend fun deleteMySharedArticle(articleId: Int): AppResult<Unit> = runNetworkCall {
        val response = wanApi.deleteMySharedArticle(articleId = articleId)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.checkSuccess()
    }.onSuccess {
        eventBus.tryPost(AppEvent.ArticleDeleted(articleId = articleId))
    }
}
