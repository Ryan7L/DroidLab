package com.ryan.dev.utils.session

import com.ryan.dev.domain.model.AuthModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 登录会话事件。一次性动作。
 *
 * UI 侧**不要直接 collect**，使用 [AuthWatcher] 统一挂载
 * （已处理 replay 缺失、踢下线去重、生命周期启停）。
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
 * - [user] 当前登录用户，null 表示未登录（可恢复状态，用 StateFlow）
 * - [events] 登录/登出/会话失效事件（一次性动作）
 *
 * 用户模型统一为 [AuthModel]；UI 观察请用 [AuthWatcher] / `Activity.watchAuth()`。
 */
class UserSessionManager private constructor(
    private val store: UserSessionStore,
) {

    private val _user = MutableStateFlow(store.load())
    val user: StateFlow<AuthModel?> = _user.asStateFlow()

    private val _events = MutableSharedFlow<AuthEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<AuthEvent> = _events.asSharedFlow()

    /**
     * 「踢下线」待跳转标记。
     * 事件流无 replay，订阅者 STOPPED 时会丢；用标志位在回到前台时对账补跳。
     */
    private val sessionExpiredRedirectPending = AtomicBoolean(false)

    private val logoutCleaners = mutableListOf<() -> Unit>()

    val isLoggedIn: Boolean get() = _user.value != null

    /** 玩友号（兼容旧命名，等价于 [AuthModel.id]）。 */
    val wanId: Int get() = _user.value?.id ?: 0

    val loginUser: AuthModel? get() = _user.value

    fun onLoginSuccess(model: AuthModel) {
        store.save(model)
        _user.value = model
        _events.tryEmit(AuthEvent.LoggedIn)
    }

    fun logout() {
        clear(AuthEvent.LoggedOut)
    }

    /**
     * 注册会话清理时的额外清理（通常是 Cookie），在 logout / 会话失效时执行。
     *
     * TODO: 当前存在两套网络栈（wanandroid/http 与 dev/common/network），
     *       两套 CookieJar 都要清。网络栈合并后只保留 common/network 一处注册。
     */
    fun registerLogoutCleaner(cleaner: () -> Unit) {
        logoutCleaners += cleaner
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

    fun update(model: AuthModel) {
        store.save(model)
        _user.value = model
    }

    private fun clear(event: AuthEvent) {
        store.clear()
        _user.value = null
        // 会话失效/登出都要清 Cookie 等残留，避免接口仍带旧会话
        logoutCleaners.forEach { runCatching(it) }
        _events.tryEmit(event)
    }

    companion object {
        @Volatile
        private var instance: UserSessionManager? = null

        @JvmStatic
        fun get(): UserSessionManager = instance ?: synchronized(this) {
            instance ?: UserSessionManager(UserSessionStore()).also { instance = it }
        }
    }
}
