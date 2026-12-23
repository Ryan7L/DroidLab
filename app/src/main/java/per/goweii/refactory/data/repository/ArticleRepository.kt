package per.goweii.refactory.data.repository

import per.goweii.refactory.data.mapper.toDomain
import per.goweii.refactory.data.remote.ApiManager
import per.goweii.refactory.data.remote.api.WanApi
import per.goweii.refactory.data.remote.dto.wan.FriendLinkDto
import per.goweii.refactory.data.remote.dto.wan.PageDto
import per.goweii.refactory.data.remote.dto.wan.WendaCommentDto
import per.goweii.refactory.domain.model.wan.ArticleModel
import per.goweii.refactory.domain.model.wan.PageModel
import per.goweii.refactory.event.AppEvent
import per.goweii.refactory.event.AppEventBus
import per.goweii.refactory.event.FlowEventBus
import per.goweii.refactory.network.error.runNetworkCall
import per.goweii.refactory.result.AppResult
import per.goweii.refactory.result.onSuccess
import per.goweii.wanandroid.event.CollectionEvent

class ArticleRepository(
    private val wanApi: WanApi = ApiManager.wanApi,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) {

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
        CollectionEvent.postCollectWithCollectId(dto.id)
    }

    /** 取消收藏站外网址（按收藏记录 ID 删除）。 */
    suspend fun uncollectWebsite(collectId: Int): AppResult<Unit> = runNetworkCall {
        wanApi.deleteCollectWebsite(collectId).checkSuccess()
    }.onSuccess {
        CollectionEvent.postUncollectWithCollectId(collectId)
    }

    private suspend fun setCollected(
        articleId: Int,
        collected: Boolean,
        emitEvent: Boolean,
    ): AppResult<Unit> = runNetworkCall {
        val response = if (collected) wanApi.collectArticle(articleId) else wanApi.uncollectArticle(articleId)
        response.checkSuccess()
    }.onSuccess {
        if (emitEvent) {
            eventBus.tryPost(AppEvent.ArticleCollectChanged(articleId.toLong(), collected))
        }
    }
}
