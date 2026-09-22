package com.crayon.droidlab.common.network.interceptor

import com.crayon.droidlab.common.network.token.TokenManager
import okhttp3.Interceptor
import okhttp3.Response

/**
 * 通用 Token 注入拦截器
 *
 * 根据请求 URL 的域名匹配，自动注入对应 Token 到 Header。
 * 支持多个 API 的 Token 同时管理，通过 [mappings] 配置域名与 Token 命名空间的映射。
 *
 * ## 使用方式
 * ```kotlin
 * TokenInterceptor(tokenManager) {
 *     "v2.jinrishici.com" withHeader "X-User-Token" named "poetry"
 *     "api.github.com"   withHeader "Authorization" named "github"
 * }
 * ```
 *
 * @param tokenManager Token 管理器
 * @param builder DSL 配置域名映射
 */
class TokenInterceptor(
    private val tokenManager: TokenManager,
    builder: Builder.() -> Unit
) : Interceptor {

    private val mappings: List<TokenMapping> = Builder().apply(builder).build()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        val matched = mappings.find { it.host == host } ?: return chain.proceed(request)
        val token = tokenManager.getToken(matched.tokenName) ?: return chain.proceed(request)
        val newRequest = request.newBuilder()
            .addHeader(matched.headerName, token)
            .build()
        return chain.proceed(newRequest)
    }

    data class TokenMapping(
        val host: String,
        val headerName: String,
        val tokenName: String
    )

    class Builder {
        private val mappings = mutableListOf<TokenMapping>()

        /**
         * 配置域名映射
         *
         * @param headerName 注入的 Header 名称
         * @param tokenName  Token 命名空间（对应 [TokenManager] 中的 name）
         */
        infix fun String.withHeader(headerName: String): HeaderStep {
            return HeaderStep(this, headerName)
        }

        inner class HeaderStep(private val host: String, private val headerName: String) {
            infix fun named(tokenName: String) {
                mappings.add(TokenMapping(host, headerName, tokenName))
            }
        }

        fun build(): List<TokenMapping> = mappings.toList()
    }
}
