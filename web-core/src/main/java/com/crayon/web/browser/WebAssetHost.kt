package com.crayon.web.browser

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader

/**
 * 通过 [WebViewAssetLoader] 将 App `assets/` 暴露在本地 HTTPS 安全来源下，
 * 避免使用不安全的 `file:///android_asset/` 协议。
 *
 * @param basePath 映射的 URL 路径前缀，必须以 `/` 开头并结尾（默认 `"/assets/"`）。
 */
class WebAssetHost(
    context: Context,
    private val basePath: String = "/assets/",
) {
    init {
        require(basePath.startsWith('/') && basePath.endsWith('/')) {
            "basePath must start and end with '/': $basePath"
        }
    }

    private val assetLoader = WebViewAssetLoader.Builder()
        .addPathHandler(basePath, WebViewAssetLoader.AssetsPathHandler(context.applicationContext))
        .build()

    /** 本地安全来源（`scheme + host`），用于 [androidx.webkit.WebViewCompat.addWebMessageListener] 校验。 */
    val origin: String = ORIGIN

    /** 映射后的资源根地址（含 [basePath]）。 */
    val baseUrl: String = "$ORIGIN$basePath"

    /** 将 `assets/` 下的相对路径拼接为完整本地安全来源 URL。 */
    fun assetUrl(relativePath: String): String = baseUrl + relativePath.trimStart('/')

    /** 判断 [uri] 是否属于当前宿主暴露的本地安全资源范围。 */
    fun isLocalAsset(uri: Uri): Boolean =
        uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals(HOST, ignoreCase = true) &&
            uri.path.orEmpty().startsWith(basePath)

    /** 拦截匹配 [basePath] 的本地资源请求；未命中时返回 `null` 交由后续链路处理。 */
    fun shouldInterceptRequest(uri: Uri): WebResourceResponse? =
        assetLoader.shouldInterceptRequest(uri)

    companion object {
        const val ORIGIN = "https://appassets.androidplatform.net"
        const val HOST = "appassets.androidplatform.net"
    }
}
