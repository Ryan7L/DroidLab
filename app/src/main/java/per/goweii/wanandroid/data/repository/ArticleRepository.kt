package per.goweii.wanandroid.data.repository

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.FriendLinkDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.dto.wan.WendaCommentDto
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.result.onSuccess

class ArticleRepository(
    private val wanApi: WanApi = ApiManager.wanApi,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) {

    /** 广场文章分页列表（0-based）。 */
    suspend fun getSquareArticles(
        page: Int,
        pageSize: Int? = null,
    ): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.getSquareArticles(page, pageSize).requireData().toDomain { it.toDomain() }
    }

    /** 分享文章到广场（需登录），成功后广播 [AppEvent.ArticleShared]。 */
    suspend fun shareArticle(
        title: String,
        link: String,
    ): AppResult<Unit> = runNetworkCall {
        wanApi.shareArticle(title = title, link = link).checkSuccess()
    }.onSuccess {
        eventBus.tryPost(AppEvent.ArticleShared)
    }

    /** 问答从第 1 页开始，后续页码取服务端返回的 curPage + 1。 */
    suspend fun getWendaList(
        page: Int,
        pageSize: Int? = null,
    ): AppResult<PageModel<ArticleModel>> = runNetworkCall {
        wanApi.getWendaList(page, pageSize).requireData().toDomain { it.toDomain() }
    }

    suspend fun getWendaComments(questionId: Int): AppResult<PageDto<WendaCommentDto>> = runNetworkCall {
        wanApi.getWendaComments(questionId).requireData()
    }

    suspend fun collectArticle(articleId: Int, emitEvent: Boolean = true): AppResult<Unit> =
        setCollected(articleId, collected = true, emitEvent = emitEvent)

    suspend fun uncollectArticle(articleId: Int, emitEvent: Boolean = true): AppResult<Unit> =
        setCollected(articleId, collected = false, emitEvent = emitEvent)

    /** 收藏站外网址（用于浏览器/站外文章收藏）。 */
    suspend fun collectWebsite(name: String, link: String): AppResult<FriendLinkDto> = runNetworkCall {
        wanApi.collectWebsite(name = name, link = link).requireData()
    }.onSuccess { dto ->
        eventBus.tryPost(AppEvent.WebsiteCollectChanged(collectId = dto.id, collected = true))
    }

    /** 取消收藏站外网址（按收藏记录 ID 删除）。 */
    suspend fun uncollectWebsite(collectId: Int): AppResult<Unit> = runNetworkCall {
        wanApi.deleteCollectWebsite(collectId).checkSuccess()
    }.onSuccess {
        eventBus.tryPost(AppEvent.WebsiteCollectChanged(collectId = collectId, collected = false))
    }

    private suspend fun setCollected(
        articleId: Int,
        collected: Boolean,
        emitEvent: Boolean,
    ): AppResult<Unit> = runNetworkCall {
        val response = if (collected) wanApi.collectArticle(articleId) else wanApi.uncollectArticle(articleId)
        // 即使底层调用未响应取消，旧会话也不能发布收藏变更。
        currentCoroutineContext().ensureActive()
        response.checkSuccess()
    }.onSuccess {
        if (emitEvent) {
            eventBus.tryPost(AppEvent.ArticleCollectChanged(articleId.toLong(), collected))
        }
    }
}
