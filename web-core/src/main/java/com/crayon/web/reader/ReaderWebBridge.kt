package com.crayon.web.reader

import android.net.Uri
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.crayon.web.browser.WebAssetHost
import com.crayon.web.util.ContentUtils
import org.json.JSONArray
import org.json.JSONObject

/**
 * 阅读页点击图片时上报的单张图片元数据。
 */
data class ReaderImageItem(
    val url: String,
    val alt: String = "",
    val caption: String = "",
)

/**
 * 点击图片在 WebView CSS 视口中的几何区域快照（单位：CSS px），供宿主换算屏幕坐标实现原地缩放转场。
 */
data class ReaderViewportRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val viewportWidth: Float,
    val viewportHeight: Float,
)

/**
 * 阅读页本地运行时与原生宿主之间的最小消息桥。
 *
 * 基于 [WebViewCompat.addWebMessageListener] 实现并严格校验主框架与 [WebAssetHost.ORIGIN]，
 * 避免使用 `addJavascriptInterface` 暴露反射面。
 */
class ReaderWebBridge(
    private val callbacks: Callbacks,
) {
    /** 宿主需要处理的阅读页交互事件回调集合。 */
    interface Callbacks {
        fun onCopyCode(text: String)

        /** 兼容单图旧回调；默认由 [onOpenImages] 转发。 */
        fun onOpenImage(url: String) = Unit

        /** 点击正文图片时上报全篇图片列表、命中索引与点击源图视口坐标。 */
        fun onOpenImages(
            images: List<ReaderImageItem>,
            index: Int,
            originRect: ReaderViewportRect?,
        ) {
            images.getOrNull(index)?.url?.let(::onOpenImage)
        }

        /** 点击代码块“全屏查看”时回调，[title] 为该代码块上方最近小节标题（若存在）。 */
        fun onOpenCode(code: String, language: String?, title: String?) = Unit

        /** 正文滚动进度回调，[percent] 范围 `0f..1f`。 */
        fun onProgress(percent: Float) = Unit
    }

    private var attachedWebView: WebView? = null

    /** 当前系统 WebView 内核是否支持 `WEB_MESSAGE_LISTENER` 能力。 */
    val isSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)

    /** 将桥接对象 [JS_OBJECT_NAME] 绑定到 [webView]；若先前已绑定旧实例会先自动解绑。 */
    fun attach(webView: WebView): Boolean {
        if (!isSupported) return false
        detach()
        attachedWebView = webView
        WebViewCompat.addWebMessageListener(
            webView,
            JS_OBJECT_NAME,
            setOf(WebAssetHost.ORIGIN),
            listener,
        )
        return true
    }

    /** 从已绑定的 WebView 移除消息监听并释放引用。 */
    fun detach() {
        val webView = attachedWebView ?: return
        attachedWebView = null
        if (isSupported) {
            try {
                WebViewCompat.removeWebMessageListener(webView, JS_OBJECT_NAME)
            } catch (_: Exception) {
                // WebView 可能已随渲染进程崩溃销毁，忽略移除异常。
            }
        }
    }

    private val listener = object : WebViewCompat.WebMessageListener {
        override fun onPostMessage(
            view: WebView,
            message: WebMessageCompat,
            sourceOrigin: Uri,
            isMainFrame: Boolean,
            replyProxy: JavaScriptReplyProxy,
        ) {
            if (!isMainFrame || !isAllowedOrigin(sourceOrigin)) return
            val data = message.data ?: return
            val json = runCatching { JSONObject(data) }.getOrNull() ?: return
            when (json.optString("type")) {
                "copyCode" -> {
                    val text = json.optString("text")
                    if (text.isNotBlank() && text.length <= MAX_CODE_LENGTH) {
                        callbacks.onCopyCode(text)
                    }
                }

                "openCode" -> {
                    val code = json.optString("code")
                    if (code.isNotBlank() && code.length <= MAX_CODE_LENGTH) {
                        val language = json.optString("language").trim().takeIf { it.isNotEmpty() }
                        val title = json.optString("title").trim().takeIf { it.isNotEmpty() }
                        callbacks.onOpenCode(code, language, title)
                    }
                }

                "openImage" -> handleOpenImage(json)

                "progress" -> {
                    val percent = json.optDouble("percent", Double.NaN)
                    if (!percent.isNaN()) {
                        callbacks.onProgress(percent.toFloat().coerceIn(0f, 1f))
                    }
                }
            }
        }
    }

    private fun handleOpenImage(json: JSONObject) {
        val imagesJson = json.optJSONArray("images")
        val originRect = parseViewportRect(json.optJSONObject("rect"))
        val parsedImages = parseImages(imagesJson)
        if (parsedImages.isNotEmpty()) {
            val rawIndex = json.optInt("index", 0)
            val safeIndex = rawIndex.coerceIn(0, parsedImages.lastIndex)
            callbacks.onOpenImages(parsedImages, safeIndex, originRect)
            return
        }
        // 兼容仅传单张 url 的旧消息载荷。
        val url = json.optString("url")
        if (url.length <= MAX_URL_LENGTH && ContentUtils.isHttpOrHttps(url)) {
            callbacks.onOpenImages(listOf(ReaderImageItem(url = url)), 0, originRect)
        }
    }

    private fun parseImages(imagesJson: JSONArray?): List<ReaderImageItem> {
        if (imagesJson == null || imagesJson.length() == 0) return emptyList()
        val count = imagesJson.length().coerceAtMost(MAX_IMAGE_COUNT)
        val result = ArrayList<ReaderImageItem>(count)
        for (index in 0 until count) {
            val itemJson = imagesJson.optJSONObject(index) ?: continue
            val url = itemJson.optString("url")
            if (url.length <= MAX_URL_LENGTH && ContentUtils.isHttpOrHttps(url)) {
                result.add(
                    ReaderImageItem(
                        url = url,
                        alt = itemJson.optString("alt").trim(),
                        caption = itemJson.optString("caption").trim(),
                    ),
                )
            }
        }
        return result
    }

    private fun parseViewportRect(rectJson: JSONObject?): ReaderViewportRect? {
        if (rectJson == null) return null
        val left = rectJson.optDouble("left", Double.NaN)
        val top = rectJson.optDouble("top", Double.NaN)
        val width = rectJson.optDouble("width", Double.NaN)
        val height = rectJson.optDouble("height", Double.NaN)
        val viewportWidth = rectJson.optDouble("viewportWidth", Double.NaN)
        val viewportHeight = rectJson.optDouble("viewportHeight", Double.NaN)
        if (left.isNaN() || top.isNaN() || width.isNaN() || height.isNaN() ||
            width <= 0.0 || height <= 0.0 ||
            viewportWidth.isNaN() || viewportHeight.isNaN() ||
            viewportWidth <= 0.0 || viewportHeight <= 0.0
        ) {
            return null
        }
        return ReaderViewportRect(
            left = left.toFloat(),
            top = top.toFloat(),
            width = width.toFloat(),
            height = height.toFloat(),
            viewportWidth = viewportWidth.toFloat(),
            viewportHeight = viewportHeight.toFloat(),
        )
    }

    private fun isAllowedOrigin(origin: Uri): Boolean =
        origin.scheme.equals("https", ignoreCase = true) &&
            origin.host.equals(WebAssetHost.HOST, ignoreCase = true) &&
            (origin.port == -1 || origin.port == 443)

    companion object {
        /** 注入到 `window` 的消息对象名（`window.ReaderHost`）。 */
        const val JS_OBJECT_NAME = "ReaderHost"
        private const val MAX_CODE_LENGTH = 200_000
        private const val MAX_URL_LENGTH = 4_096
        private const val MAX_IMAGE_COUNT = 200
    }
}
