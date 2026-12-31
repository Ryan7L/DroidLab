package per.goweii.wanandroid.core.event

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import per.goweii.wanandroid.core.auth.AuthManager

/**
 * 生命周期感知的登录状态事件分发器（替代 LocalBroadcastManager）
 */
object LoginNotifier {
    /** 只在前台消费，退到后台期间失效的会话在下次恢复时处理。 */
    fun observe(owner: LifecycleOwner, auth: AuthManager, onExpired: () -> Unit) {
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                auth.pendingLoginRedirect.collect { pending ->
                    if (pending && auth.consumeSessionExpiredRedirect()) onExpired()
                }
            }
        }
    }
}
