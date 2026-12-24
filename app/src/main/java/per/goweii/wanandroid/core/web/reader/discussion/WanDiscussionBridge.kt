package per.goweii.wanandroid.core.web.reader.discussion

import android.net.Uri
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.crayon.web.browser.WebAssetHost
import org.json.JSONObject

/**
 * 问答阅读模式专用同源消息桥（挂载于 App 层，不污染通用 `:web-core`）。
 *
 * 严格校验主框架与 [WebAssetHost.ORIGIN]，处理：
 * - `retryAnswers`：回答加载失败时的局部重试；
 * - `anchor`：上报当前正在阅读的回答 ID 与偏移，供下次打开精准恢复。
 */
class WanDiscussionBridge(
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        fun onRetryAnswers()
        fun onAnswerAnchor(answerId: Int, offsetPx: Int)
    }

    private var attachedWebView: WebView? = null

    private val isSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)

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

    fun detach() {
        val webView = attachedWebView ?: return
        attachedWebView = null
        if (isSupported) {
            try {
                WebViewCompat.removeWebMessageListener(webView, JS_OBJECT_NAME)
            } catch (_: Exception) {
                // 渲染进程退出时忽略移除异常。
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
                "retryAnswers" -> callbacks.onRetryAnswers()
                "anchor" -> {
                    val answerId = json.optInt("answerId", 0)
                    val offsetPx = json.optInt("offsetPx", 0).coerceIn(0, MAX_OFFSET_PX)
                    if (answerId > 0) {
                        callbacks.onAnswerAnchor(answerId, offsetPx)
                    }
                }
            }
        }
    }

    private fun isAllowedOrigin(origin: Uri): Boolean =
        origin.scheme.equals("https", ignoreCase = true) &&
            origin.host.equals(WebAssetHost.HOST, ignoreCase = true) &&
            (origin.port == -1 || origin.port == 443)

    companion object {
        const val JS_OBJECT_NAME = "WanDiscussionHost"
        private const val MAX_OFFSET_PX = 200_000
    }
}
