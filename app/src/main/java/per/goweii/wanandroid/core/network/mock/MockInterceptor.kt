package per.goweii.wanandroid.core.network.mock

import okhttp3.Interceptor
import okhttp3.Response

/**
 * 本地 Mock 拦截器（仅在 [MockConfig.enabled] 为 true 时生效）。
 *
 * 先匹配 [MockHandler]，仅当请求真正命中 Mock 规则时才按 [MockConfig.delayMillis] 模拟网络延迟，
 * 未命中的真实请求直接透传，不会产生额外阻塞。
 */
class MockInterceptor(
    private val handlers: List<MockHandler>,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!MockConfig.enabled || handlers.isEmpty()) {
            return chain.proceed(request)
        }

        val matchedHandler = handlers.firstOrNull { it.match(request) }
            ?: return chain.proceed(request)

        val delayMillis = MockConfig.delayMillis
        if (delayMillis > 0L) {
            try {
                Thread.sleep(delayMillis)
            } catch (_: InterruptedException) {
                // 恢复中断标记，避免吞掉 OkHttp 取消信号
                Thread.currentThread().interrupt()
            }
        }
        return matchedHandler.response(request)
    }
}
