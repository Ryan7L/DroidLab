package per.goweii.wanandroid.data.repository

import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.data.mapper.toDomain
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.domain.model.wan.MessageModel
import per.goweii.wanandroid.domain.model.wan.PageModel
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.network.error.ApiException
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.result.onSuccess

/**
 * 站内消息数据仓库（1-based 未读/已读分页与消息删除）。
 */
class MessageRepository(
    private val authManager: AuthManager = AuthManager.getInstance(),
    private val wanApi: WanApi = ApiManager.wanApi,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) {
    /** 拉取未读消息分页（访问后服务端会自动标为已读，成功后广播 [AppEvent.MessageUnreadUpdated]）。 */
    suspend fun getUnreadMessages(page: Int): AppResult<PageModel<MessageModel>> = runNetworkCall {
        val response = wanApi.getUnreadMessages(page = page)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData().toDomain { it.toDomain() }
    }.onSuccess {
        eventBus.tryPost(AppEvent.MessageUnreadUpdated)
    }

    /** 拉取已读消息分页（1-based）。 */
    suspend fun getReadMessages(page: Int): AppResult<PageModel<MessageModel>> = runNetworkCall {
        val response = wanApi.getReadMessages(page = page)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.requireData().toDomain { it.toDomain() }
    }

    /** 删除指定消息并广播 [AppEvent.MessageDeleted] 同步未读/已读双 Tab。 */
    suspend fun deleteMessage(id: Int): AppResult<Unit> = runNetworkCall {
        val response = wanApi.deleteMessage(id = id)
        if (response.isAuthExpired) {
            authManager.handleAuthExpired(response.message)
            throw ApiException(code = response.code, displayMessage = response.message)
        }
        response.checkSuccess()
    }.onSuccess {
        eventBus.tryPost(AppEvent.MessageDeleted(id))
    }
}
