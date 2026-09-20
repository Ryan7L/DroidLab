package com.crayon.droidlab.common.core.network.mock

import okhttp3.Interceptor
import okhttp3.Response

class MockInterceptor(
    private val handlers: List<MockHandler>
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        if (!MockConfig.enabled) {
            return chain.proceed(request)
        }

        if (MockConfig.delayMillis > 0) {
            Thread.sleep(MockConfig.delayMillis)
        }

        handlers.firstOrNull { it.match(request) }?.let {
            return it.response(request)
        }

        return chain.proceed(request)
    }
}
