package per.goweii.wanandroid.data.repository

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import per.goweii.wanandroid.core.network.error.ApiException
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.remote.response.WanResponse

/**
 * 校验需登录接口的 [WanResponse]：
 * - 若协程已取消则立即抛出 `CancellationException`，避免旧请求污染当前登录态；
 * - 若服务端返回 `-1001` 登录失效，先回调 [onAuthExpired] 收敛会话，再抛出 [ApiException]。
 */
internal suspend fun <T> WanResponse<T>.ensureAuthenticated(
    onAuthExpired: suspend (String) -> Unit,
): WanResponse<T> {
    currentCoroutineContext().ensureActive()
    if (isAuthExpired) {
        onAuthExpired(message)
        throw ApiException(code = code, displayMessage = message)
    }
    return this
}

/**
 * 执行需登录且返回非空 `data` 的接口请求（自动处理取消与 `-1001` 会话失效）。
 */
internal suspend inline fun <T, R> runAuthedDataCall(
    noinline onAuthExpired: suspend (String) -> Unit,
    crossinline request: suspend () -> WanResponse<T>,
    crossinline transform: (T) -> R,
): AppResult<R> = runNetworkCall {
    transform(request().ensureAuthenticated(onAuthExpired).requireData())
}

/**
 * 执行需登录且仅校验成功码（`data` 可为空）的操作类接口请求（自动处理取消与 `-1001` 会话失效）。
 */
internal suspend inline fun runAuthedUnitCall(
    noinline onAuthExpired: suspend (String) -> Unit,
    crossinline request: suspend () -> WanResponse<Unit>,
): AppResult<Unit> = runNetworkCall {
    request().ensureAuthenticated(onAuthExpired).checkSuccess()
}
