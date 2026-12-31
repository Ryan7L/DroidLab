package per.goweii.wanandroid.core.auth

import android.content.Context
import android.os.SystemClock
import androidx.fragment.app.Fragment
import java.util.concurrent.atomic.AtomicLong

/**
 * 登录门禁：已登录直接放行，未登录统一拉起登录入口。
 *
 * 通过注入 [loginStarter] 完全解耦具体登录 Activity，便于后续接入密码登录 / 生物识别快捷登录 UI，
 * 同时内置短时间防抖以避免连续点击或并发回调重复拉起登录页。
 *
 * ## 初始化示例（在 AppStartup 或 Application 中配置）
 * ```kotlin
 * LoginGate.loginStarter = { context -> LoginActivity.start(context) }
 * ```
 *
 * ## 业务调用示例
 * ```kotlin
 * requireLogin { viewModel.collectArticle(article.id) }
 * ```
 */
object LoginGate {
    
    private const val DEFAULT_DEBOUNCE_MS = 500L
    
    /**
     * 拉起登录入口的回调，由 App 启动阶段注入。
     */
    @Volatile
    var loginStarter: ((Context) -> Unit)? = null
    
    /**
     * 登录态判定源（默认读取 [AuthManager.getInstance]，单元测试中可覆盖替换）。
     */
    @Volatile
    internal var isLoggedInProvider: () -> Boolean = { AuthManager.getInstance().isLoggedIn }
    
    /**
     * 单调时钟源（单元测试中可覆盖以验证防抖逻辑）。
     */
    @Volatile
    internal var clockMillisProvider: () -> Long = { SystemClock.elapsedRealtime() }
    
    /**
     * 防抖窗口时长（毫秒），默认 500ms。
     */
    @Volatile
    var debounceIntervalMs: Long = DEFAULT_DEBOUNCE_MS
    
    private val lastOpenAtMs = AtomicLong(0L)
    
    /**
     * 校验是否已登录；未登录时拉起登录入口。
     *
     * @return `true` 表示已登录放行，`false` 表示已拦截并尝试跳转登录
     */
    @JvmStatic
    fun requireLogin(context: Context): Boolean {
        if (isLoggedInProvider()) return true
        openLogin(context)
        return false
    }
    
    /**
     * 校验是否已登录；已登录时立即执行 [onGranted]，未登录时拉起登录入口。
     */
    @JvmStatic
    fun requireLogin(context: Context, onGranted: Runnable): Boolean {
        if (isLoggedInProvider()) {
            onGranted.run()
            return true
        }
        openLogin(context)
        return false
    }
    
    /**
     * 重置门禁状态（仅用于单元测试）。
     */
    internal fun resetForTest() {
        loginStarter = null
        isLoggedInProvider = { AuthManager.getInstance().isLoggedIn }
        clockMillisProvider = { SystemClock.elapsedRealtime() }
        debounceIntervalMs = DEFAULT_DEBOUNCE_MS
        lastOpenAtMs.set(0L)
    }
    
    private fun openLogin(context: Context) {
        val starter = checkNotNull(loginStarter) {
            "LoginGate.loginStarter 未初始化。请在 Application 或 AppStartup 初始化器中注入登录入口。"
        }
        val nowElapsedMs = clockMillisProvider()
        val previousOpenAtMs = lastOpenAtMs.get()
        // previousOpenAtMs == 0L 表示首次触发不受窗口限制；窗口期内直接防抖丢弃
        if (previousOpenAtMs != 0L && nowElapsedMs - previousOpenAtMs < debounceIntervalMs) {
            return
        }
        // CAS 抢占时间戳，确保并发回调在同一时间窗口内仅拉起一次登录页
        if (lastOpenAtMs.compareAndSet(previousOpenAtMs, nowElapsedMs)) {
            starter(context)
        }
    }
}

/**
 * Context 侧登录门禁扩展：`context.requireLogin { ... }`
 */
inline fun Context.requireLogin(onGranted: () -> Unit = {}): Boolean {
    if (LoginGate.requireLogin(this)) {
        onGranted()
        return true
    }
    return false
}

/**
 * Fragment 侧登录门禁扩展：`requireLogin { ... }`（未宿主化时静默返回 false）。
 */
inline fun Fragment.requireLogin(onGranted: () -> Unit = {}): Boolean {
    val hostContext = context ?: return false
    return hostContext.requireLogin(onGranted)
}
