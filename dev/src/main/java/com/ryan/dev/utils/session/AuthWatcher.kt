package com.ryan.dev.utils.session

import android.app.Activity
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

/**
 * 登录态观察器（组合挂载，不进基类）。
 *
 * 职责与 [UserSessionManager] 对齐：
 * - **登录态翻转**（登录 / 登出 / 换账号）→ [onLoginStateChanged]
 *   用 userId 而非布尔判断，A 登出 → B 登入 也会触发。
 * - **服务端踢下线** → [onSessionExpired]
 *   事件流无 replay，STOPPED 期间错过的会用 pending 标志补发；
 *   多个观察器竞争时只有一个消费成功，保证只跳一次登录页。
 *
 * ## 用法（Activity）
 * ```kotlin
 * override fun onAfterSuperCreate(savedInstanceState: Bundle?) {
 *     watchAuth(
 *         onLoginStateChanged = { refreshProfile(it) },
 *         // onSessionExpired 不传则默认 LoginGate.requireLogin
 *     )
 * }
 * ```
 *
 * ## 用法（Fragment，不关心踢下线）
 * ```kotlin
 * override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
 *     watchAuth(onLoginStateChanged = { updateUi(it) })
 * }
 * ```
 */
class AuthWatcher(
    private val owner: LifecycleOwner,
    private val onLoginStateChanged: (loggedIn: Boolean) -> Unit = {},
    private val onSessionExpired: (() -> Unit)? = null,
) {

    private var lastUserId: Int? = UserSessionManager.get().loginUser?.id

    /** 挂载观察，随 [owner] 的 STARTED 自动启停。 */
    fun attach() {
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // 补上 STOPPED 期间错过的踢下线
                dispatchSessionExpiredIfNeeded()

                launch {
                    UserSessionManager.get().user.collect { user ->
                        val userId = user?.id
                        if (userId == lastUserId) return@collect
                        lastUserId = userId
                        onLoginStateChanged(userId != null)
                    }
                }

                if (onSessionExpired != null) {
                    launch {
                        UserSessionManager.get().events.collect { event ->
                            if (event == AuthEvent.SessionExpired) {
                                dispatchSessionExpiredIfNeeded()
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * 原子消费 pending 标志，保证一次踢下线只回调一次。
     * Activity 已 finishing/destroyed 时丢弃，避免操作失效窗口。
     */
    private fun dispatchSessionExpiredIfNeeded() {
        val callback = onSessionExpired ?: return
        if (!UserSessionManager.get().consumeSessionExpiredRedirect()) return
        val activity = owner as? Activity
        if (activity != null && (activity.isFinishing || activity.isDestroyed)) return
        callback()
    }
}

/**
 * Activity 挂载登录态观察。
 *
 * @param onSessionExpired 会话失效回调；不传则默认 [LoginGate.requireLogin]。
 *                         传 `null` 表示不处理踢下线。
 */
fun AppCompatActivity.watchAuth(
    onLoginStateChanged: (loggedIn: Boolean) -> Unit = {},
    onSessionExpired: (() -> Unit)? = { LoginGate.requireLogin(this) },
): AuthWatcher = AuthWatcher(this, onLoginStateChanged, onSessionExpired).also { it.attach() }

/**
 * Fragment 挂载登录态观察（绑定 viewLifecycleOwner，销毁 View 后自动停）。
 *
 * @param onSessionExpired 会话失效回调；默认 `null` 不处理踢下线
 *                         （通常只有 Activity 统一跳登录页）。
 */
fun Fragment.watchAuth(
    onLoginStateChanged: (loggedIn: Boolean) -> Unit = {},
    onSessionExpired: (() -> Unit)? = null,
): AuthWatcher = AuthWatcher(viewLifecycleOwner, onLoginStateChanged, onSessionExpired)
    .also { it.attach() }
