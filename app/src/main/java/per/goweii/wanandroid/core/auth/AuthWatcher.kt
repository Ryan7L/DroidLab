package per.goweii.wanandroid.core.auth

import android.app.Activity
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 登录态观察器（组合式挂载，不侵入 `BaseActivity` / `BaseFragment`）。
 *
 * 与 [AuthManager] 及 [AppEventBus] 对齐：
 * 1. **登录态翻转 / 账号切换** → [onLoginStateChanged]：
 *    以 `userId` 而非布尔值做差量判断，因此「A 登出 → B 登入」同样会触发回调；
 * 2. **服务端踢下线（`-1001`）** → [onSessionExpired]：
 *    结合 [AuthManager.consumeSessionExpiredRedirect] 原子标志位，
 *    既能在页面 `STOPPED` → `STARTED` 回到前台时补发错过的踢下线，
 *    也能保证多观察器并发竞争时只触发一次登录页跳转；
 *    且在消费标志位前先校验宿主 [Activity] 未 `isFinishing` / `isDestroyed`，
 *    避免即将销毁的页面误消费掉下层存活页面的待跳转标记。
 *
 * ## 用法（Activity）
 * ```kotlin
 * override fun onCreate(savedInstanceState: Bundle?) {
 *     super.onCreate(savedInstanceState)
 *     watchAuth(
 *         onLoginStateChanged = { loggedIn -> refreshProfile(loggedIn) },
 *         // onSessionExpired 不传则默认走 LoginGate.requireLogin(this)
 *     )
 * }
 * ```
 *
 * ## 用法（Fragment，仅关心登录态变化）
 * ```kotlin
 * override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
 *     super.onViewCreated(view, savedInstanceState)
 *     watchAuth(onLoginStateChanged = { loggedIn -> updateUi(loggedIn) })
 * }
 * ```
 */
class AuthWatcher(
    private val owner: LifecycleOwner,
    private val onLoginStateChanged: (loggedIn: Boolean) -> Unit = {},
    private val onSessionExpired: (() -> Unit)? = null,
    private val authManager: AuthManager = AuthManager.getInstance(),
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) {

    private val isAttached = AtomicBoolean(false)
    private var lastUserId: Int? = authManager.currentUser?.id

    /**
     * 挂载观察，随 [owner] 的 `STARTED` 生命周期自动启停（幂等，重复调用不会重复启动协程）。
     */
    fun attach(): Job? {
        if (!isAttached.compareAndSet(false, true)) return null
        return owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // 回到前台进入 STARTED 时立即检查 pending 标记，补发 STOPPED 期间错过的踢下线
                dispatchSessionExpiredIfNeeded()

                launch {
                    authManager.authState.collect { state ->
                        // 按 userId 而不是仅按布尔值去重，确保「账号 A -> 账号 B」直接切换也能触发刷新
                        val userId = (state as? AuthState.LoggedIn)?.session?.user?.id
                        if (userId == lastUserId) return@collect
                        lastUserId = userId
                        onLoginStateChanged(userId != null)
                    }
                }

                if (onSessionExpired != null) {
                    launch {
                        eventBus.observe<AppEvent.AuthExpired>().collect {
                            dispatchSessionExpiredIfNeeded()
                        }
                    }
                }
            }
        }
    }

    /**
     * 先确认宿主仍有效再原子消费 pending 标志，避免即将销毁的 Activity 吞掉下层页面的踢下线跳转。
     */
    private fun dispatchSessionExpiredIfNeeded() {
        val expiredCallback = onSessionExpired ?: return
        if (!isOwnerActive()) return
        if (!authManager.consumeSessionExpiredRedirect()) return
        expiredCallback()
    }

    private fun isOwnerActive(): Boolean {
        val hostActivity = owner as? Activity
        if (hostActivity != null && (hostActivity.isFinishing || hostActivity.isDestroyed)) {
            return false
        }
        return owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }
}

/**
 * Activity 挂载登录态观察。
 *
 * @param onSessionExpired 会话失效回调；默认走 [LoginGate.requireLogin]，传 `null` 表示当前页不处理踢下线。
 */
fun AppCompatActivity.watchAuth(
    onLoginStateChanged: (loggedIn: Boolean) -> Unit = {},
    onSessionExpired: (() -> Unit)? = { LoginGate.requireLogin(this) },
    authManager: AuthManager = AuthManager.getInstance(),
    eventBus: FlowEventBus<AppEvent> = AppEventBus,
): AuthWatcher = AuthWatcher(
    owner = this,
    onLoginStateChanged = onLoginStateChanged,
    onSessionExpired = onSessionExpired,
    authManager = authManager,
    eventBus = eventBus,
).also { it.attach() }

/**
 * Fragment 挂载登录态观察（绑定 `viewLifecycleOwner`，销毁 View 后自动停止）。
 *
 * @param onSessionExpired 会话失效回调；默认 `null`（通常交由宿主 Activity 统一跳转登录页）。
 */
fun Fragment.watchAuth(
    onLoginStateChanged: (loggedIn: Boolean) -> Unit = {},
    onSessionExpired: (() -> Unit)? = null,
    authManager: AuthManager = AuthManager.getInstance(),
    eventBus: FlowEventBus<AppEvent> = AppEventBus,
): AuthWatcher = AuthWatcher(
    owner = viewLifecycleOwner,
    onLoginStateChanged = onLoginStateChanged,
    onSessionExpired = onSessionExpired,
    authManager = authManager,
    eventBus = eventBus,
).also { it.attach() }
