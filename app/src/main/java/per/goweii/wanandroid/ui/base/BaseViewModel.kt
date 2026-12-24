package per.goweii.wanandroid.ui.base

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import per.goweii.wanandroid.core.log.AppLogger
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * MVVM ViewModel 基类，提供安全的协程启动封装（自动放行 CancellationException）。
 */
abstract class BaseViewModel : ViewModel() {

    /**
     * 在 [viewModelScope] 中启动协程并捕获非取消异常；
     * 未提供 [onError] 时回落到 [handleUncaughtError]。
     */
    protected fun launchSafely(
        context: CoroutineContext = EmptyCoroutineContext,
        onError: ((Throwable) -> Unit)? = null,
        block: suspend CoroutineScope.() -> Unit,
    ): Job = viewModelScope.launch(context) {
        try {
            block()
        } catch (cancellationException: CancellationException) {
            // 结构化并发依赖 CancellationException 向上传播，不可吞掉。
            throw cancellationException
        } catch (throwable: Exception) {
            onError?.invoke(throwable) ?: handleUncaughtError(throwable)
        }
    }

    /**
     * [launchSafely] 未显式传入 `onError` 时的兜底异常处理入口。
     */
    protected open fun handleUncaughtError(throwable: Throwable) {
        // 异常原文和 cause 可能包含请求参数，只记录异常类型和代码位置。
        val origin = throwable.stackTrace.firstOrNull { it.className.startsWith("per.goweii.wanandroid.") }
        AppLogger.e("${javaClass.simpleName} ${throwable.javaClass.simpleName} at $origin", tag = "ViewModel")
    }
}
