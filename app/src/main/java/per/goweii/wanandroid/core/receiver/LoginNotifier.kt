package per.goweii.wanandroid.core.receiver

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import per.goweii.wanandroid.core.util.listener.SimpleCallback

/**
 * 生命周期感知的登录状态事件分发器（替代 LocalBroadcastManager）
 */
object LoginNotifier {
    const val UNKNOWN = 0
    const val NOT_LOGIN = 1

    private val _events = MutableSharedFlow<Int>(extraBufferCapacity = 1)

    @JvmStatic
    fun send(type: Int) {
        _events.tryEmit(type)
    }

    @JvmStatic
    fun sendNotLogin() {
        send(NOT_LOGIN)
    }

    /**
     * 在 LifecycleOwner 处于 RESUMED 状态时自动收集登录事件，离开前台自动取消，销毁时自动清理
     */
    @JvmStatic
    fun observe(owner: LifecycleOwner, callback: SimpleCallback<Int>) {
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                _events.collect { type ->
                    callback.onResult(type)
                }
            }
        }
    }
}
