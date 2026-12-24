package per.goweii.wanandroid.core.result

import kotlinx.coroutines.CancellationException

/**
 * Repository / 用例层统一结果封装。
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(
        val message: String,
        val code: Int = UNKNOWN_ERROR_CODE,
        val throwable: Throwable? = null,
    ) : AppResult<Nothing>

    companion object {
        const val UNKNOWN_ERROR_CODE = -1
    }
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> this
}

inline fun <T> AppResult<T>.onSuccess(action: (T) -> Unit): AppResult<T> {
    if (this is AppResult.Success) action(data)
    return this
}

inline fun <T> AppResult<T>.onError(action: (AppResult.Error) -> Unit): AppResult<T> {
    if (this is AppResult.Error) action(this)
    return this
}

/**
 * 安全的协程异常捕获，保留 [CancellationException] 以不破坏结构化并发。
 */
suspend inline fun <T> runCatchingResult(
    crossinline block: suspend () -> T,
): AppResult<T> = try {
    AppResult.Success(block())
} catch (cancellationException: CancellationException) {
    throw cancellationException
} catch (throwable: Throwable) {
    AppResult.Error(
        message = throwable.localizedMessage.orEmpty().ifBlank { "请求失败，请稍后重试" },
        throwable = throwable,
    )
}
