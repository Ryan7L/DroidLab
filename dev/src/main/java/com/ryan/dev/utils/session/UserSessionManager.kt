package com.ryan.dev.utils.session

import com.ryan.dev.common.utils.AppManager
import com.ryan.wanandroid.model.LoginBean
import com.ryan.wanandroid.model.UserEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 登录会话事件。一次性动作，用 SharedFlow 广播。
 */
sealed interface AuthEvent {
    data object LoggedIn : AuthEvent
    data object LoggedOut : AuthEvent

    /**
     * 服务端判定会话失效（如接口返回未登录）时发出。
     * 跳转登录请使用 [UserSessionManager.consumeSessionExpiredRedirect]，
     * 不要直接依赖本事件（无 replay，订阅者不在 STARTED 时会丢）。
     */
    data object SessionExpired : AuthEvent
}

/**
 * 登录态唯一数据源。
 *
 * - [user] 当前登录用户，null 表示未登录
 * - [events] 登录/登出/会话失效事件
 */
class UserSessionManager private constructor(
    private val store: UserSessionStore,
) {

    private val _user = MutableStateFlow(store.load())
    val user: StateFlow<UserEntity?> = _user.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    /**
     * 「踢下线」待跳转标记。
     * 事件流无 replay，订阅者 STOPPED 时会丢；用标志位在回到前台时对账补跳。
     */
    private val sessionExpiredRedirectPending = AtomicBoolean(false)

    val isLoggedIn: Boolean get() = _user.value != null

    val wanId: Int get() = _user.value?.wanid ?: 0

    val loginUser: UserEntity? get() = _user.value

    fun onLoginSuccess(entity: UserEntity) {
        store.save(entity)
        _user.value = entity
        _events.tryEmit(AuthEvent.LoggedIn)
    }

    fun onLoginSuccess(loginBean: LoginBean) {
        onLoginSuccess(loginBean.toUserEntity())
    }

    fun logout() {
        clear(AuthEvent.LoggedOut)
    }

    /**
     * 服务端会话失效。本来就没登录时忽略，避免未登录接口失败反复拉起登录页。
     */
    fun onSessionExpired() {
        if (_user.value == null) return
        clear(AuthEvent.SessionExpired)
        sessionExpiredRedirectPending.set(true)
    }

    /**
     * 消费一次「踢下线待跳转」。多个订阅者竞争时只有一个拿到 true。
     */
    fun consumeSessionExpiredRedirect(): Boolean = sessionExpiredRedirectPending.getAndSet(false)

    fun update(entity: UserEntity) {
        store.save(entity)
        _user.value = entity
    }

    private fun clear(event: AuthEvent) {
        store.clear()
        _user.value = null
        _events.tryEmit(event)
    }

    private fun LoginBean.toUserEntity() = UserEntity(
        email = email,
        username = username,
        wanid = id,
        sex = 0,
        signature = null,
        avatar = icon,
        cover = null,
    )

    companion object {
        @Volatile
        private var instance: UserSessionManager? = null

        @JvmStatic
        fun get(): UserSessionManager =
            instance ?: synchronized(this) {
                instance ?: UserSessionManager(UserSessionStore(AppManager.app)).also { instance = it }
            }
    }
}
