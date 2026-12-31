package per.goweii.wanandroid.core.network.interceptor

import okhttp3.Interceptor
import okhttp3.Response
import per.goweii.wanandroid.core.network.token.TokenManager

/**
 * 通用 Token 注入拦截器。
 *
 * 按请求 URL 的 Host 匹配映射规则，从 [TokenManager] 读取对应命名空间的 Token 并写入请求头。
 * 使用 `header()` 覆盖写入，避免重试或上层已设置同名 Header 时产生重复项。
 *
 * 示例：
 * ```kotlin
 * TokenInterceptor(tokenManager) {
 *     "v2.jinrishici.com" withHeader "X-User-Token" named "poetry"
 *     "api.github.com" withHeader "Authorization" named "github"
 * }
 * ```
 */
class TokenInterceptor(
    private val tokenManager: TokenManager,
    private val mappings: List<TokenMapping>,
) : Interceptor {
    
    constructor(
        tokenManager: TokenManager,
        builder: Builder.() -> Unit,
    ) : this(tokenManager, Builder().apply(builder).build())
    
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        (val headerName, val tokenName, val prefix) = mappings.firstOrNull { it.host.equals(host, ignoreCase = true) }
            ?: return chain.proceed(request)
        
        val token = tokenManager.getToken(tokenName)
            ?.takeIf { it.isNotBlank() }
            ?: return chain.proceed(request)
        
        val headerValue = prefix?.let { "$it$token" } ?: token
        val authenticatedRequest = request.newBuilder()
            .header(headerName, headerValue)
            .build()
        return chain.proceed(authenticatedRequest)
    }
    
    /**
     * Host 到 Token Header 的注入规则。
     *
     * @property host       目标请求域名（大小写不敏感）
     * @property headerName 写入的 HTTP Header 名称
     * @property tokenName  [TokenManager] 中的命名空间键
     * @property prefix     可选值前缀（例如 `"Bearer "`）
     */
    data class TokenMapping(
        val host: String,
        val headerName: String,
        val tokenName: String,
        val prefix: String? = null,
    )
    
    class Builder {
        private val mappings = mutableListOf<TokenMapping>()
        
        infix fun String.withHeader(headerName: String): HeaderStep =
            HeaderStep(host = this, headerName = headerName)
        
        inner class HeaderStep(
            private val host: String,
            private val headerName: String,
        ) {
            infix fun named(tokenName: String): TokenMapping {
                val mapping =
                    TokenMapping(host = host, headerName = headerName, tokenName = tokenName)
                mappings.add(mapping)
                return mapping
            }
            
            fun named(tokenName: String, prefix: String?): TokenMapping {
                val mapping = TokenMapping(
                    host = host,
                    headerName = headerName,
                    tokenName = tokenName,
                    prefix = prefix,
                )
                mappings.add(mapping)
                return mapping
            }
        }
        
        fun build(): List<TokenMapping> = mappings.toList()
    }
}
