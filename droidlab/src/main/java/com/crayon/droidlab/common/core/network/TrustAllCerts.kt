package com.crayon.droidlab.common.core.network

import android.annotation.SuppressLint
import com.crayon.droidlab.common.core.log.Log
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSession
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.X509TrustManager

/**
 * 信任所有证书的 TrustManager（仅用于开发/测试环境）
 *
 * ⚠️ 警告：此类会跳过服务端证书验证，存在中间人攻击风险。
 *           禁止在生产环境使用，仅供内网测试或抓包调试时启用。
 *
 * 使用方式：
 * ```kotlin
 * val sslFactory = TrustAllCerts.createSSLSocketFactory()
 * okHttpBuilder.sslSocketFactory(sslFactory!!, TrustAllCerts())
 * okHttpBuilder.hostnameVerifier(TrustAllCerts.TrustAllHostnameVerifier())
 * ```
 */
@SuppressLint("CustomX509TrustManager")
class TrustAllCerts : X509TrustManager {

    /** 不校验客户端证书 */
    @SuppressLint("TrustAllX509TrustManager")
    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

    /**
     * 校验服务端证书链非空，但不验证其合法性
     *
     * @throws IllegalArgumentException 证书链为 null 时抛出
     */
    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
        requireNotNull(chain) { "Server X509Certificate chain must not be null" }
    }

    /** 返回空数组，表示信任所有签发机构 */
    override fun getAcceptedIssuers(): Array<X509Certificate?> = arrayOfNulls(0)

    companion object {
        /**
         * 创建基于 [TrustAllCerts] 的 [SSLSocketFactory]
         *
         * @return 成功时返回 SSLSocketFactory 实例，初始化失败时返回 null
         */
        fun createSSLSocketFactory(): SSLSocketFactory? {
            return try {
                SSLContext.getInstance("TLS").run {
                    init(null, arrayOf(TrustAllCerts()), SecureRandom())
                    socketFactory
                }
            } catch (e: Exception) {
                Log.e("TrustAllCerts", "Failed to create SSLSocketFactory", e)
                null
            }
        }
    }

    /**
     * 信任所有域名的 HostnameVerifier（仅用于开发/测试环境）
     *
     * ⚠️ 同样存在安全风险，生产环境禁用。
     */
    class TrustAllHostnameVerifier : HostnameVerifier {
        /** 对所有域名均返回 true，跳过 hostname 校验 */
        override fun verify(hostname: String, session: SSLSession): Boolean = true
    }
}