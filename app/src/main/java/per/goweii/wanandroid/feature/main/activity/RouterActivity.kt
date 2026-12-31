package per.goweii.wanandroid.feature.main.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import per.goweii.wanandroid.app.runtime.ActivityStackManager
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.router.UrlOpener
import per.goweii.wanandroid.ui.base.BaseActivity
import java.net.URI
import kotlin.time.Duration.Companion.milliseconds

/**
 * 外部链接（ACTION_VIEW）与系统分享文本（ACTION_SEND）统一入口路由页。
 */
class RouterActivity : BaseActivity() {
    
    override val applyDefaultBottomSystemBarInset: Boolean = false
    
    override fun initView(savedInstanceState: Bundle?) {
        val mainActivity = ActivityStackManager.findActivity<MainActivity>()
        AppLogger.i("findActivity=$mainActivity", TAG)
        if (mainActivity == null) {
            AppLogger.i("start MainActivity", TAG)
            MainActivity.start(this)
            waitForMainAndRoute()
        } else {
            parseIntent(intent)
            finish()
        }
    }
    
    private fun waitForMainAndRoute() {
        lifecycleScope.launch {
            while (isActive && ActivityStackManager.findActivity<MainActivity>() == null) {
                delay(100L.milliseconds)
            }
            if (!isFinishing && !isDestroyed) {
                parseIntent(intent)
                finish()
            }
        }
    }
    
    private fun parseIntent(intent: Intent?) {
        val action = intent?.action ?: return
        AppLogger.d("action=$action", TAG)
        when (action) {
            Intent.ACTION_VIEW -> handleOpenUrl(intent.data)
            Intent.ACTION_SEND -> handleShareText(intent.getStringExtra(Intent.EXTRA_TEXT))
        }
    }
    
    private fun handleOpenUrl(data: Uri?) {
        AppLogger.d("data=$data", TAG)
        val rawUrl = data?.toString() ?: return
        when (classifyExternalRoute(rawUrl)) {
            ExternalRouteKind.INTERNAL_ROUTER -> Router.routeTo(rawUrl)
            ExternalRouteKind.HTTP_URL -> UrlOpener.with(rawUrl).open(this)
            null -> Unit
        }
    }
    
    private fun handleShareText(sharedText: String?) {
        val parsed = extractSharedArticle(sharedText) ?: return
        AppLogger.d("sharedMsg=${parsed.first}, sharedUrl=${parsed.second}", TAG)
        ShareArticleActivity.start(this, parsed.first, parsed.second)
    }
    
    internal enum class ExternalRouteKind {
        INTERNAL_ROUTER,
        HTTP_URL,
    }
    
    companion object {
        private const val TAG = "RouterActivity"
        
        /**
         * 对外部 `ACTION_VIEW` URI 按 scheme 分类：`wana://` 交由应用内 [Router]，`http`/`https` 交由 [UrlOpener]，其余忽略。
         */
        internal fun classifyExternalRoute(rawUri: String?): ExternalRouteKind? {
            val trimmed = rawUri?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            val scheme = runCatching { URI(trimmed).scheme?.lowercase() }.getOrNull() ?: return null
            return when (scheme) {
                Router.SCHEME -> ExternalRouteKind.INTERNAL_ROUTER
                "http", "https" -> ExternalRouteKind.HTTP_URL
                else -> null
            }
        }
        
        /**
         * 从系统分享文本中提取 `(标题/附言, 首个 http/https 链接)`；不含链接时返回 `null`。
         */
        internal fun extractSharedArticle(sharedText: String?): Pair<String, String>? {
            if (sharedText.isNullOrEmpty()) return null
            var urlStartIndex = sharedText.indexOf("https://")
            if (urlStartIndex < 0) {
                urlStartIndex = sharedText.indexOf("http://")
            }
            if (urlStartIndex < 0) return null
            val msg = if (urlStartIndex > 0) sharedText.substring(0, urlStartIndex - 1) else ""
            val urlEndIndex = sharedText.indexOf(' ', startIndex = urlStartIndex)
            val url = if (urlEndIndex < 0) {
                sharedText.substring(urlStartIndex)
            } else {
                sharedText.substring(urlStartIndex, urlEndIndex)
            }
            return msg to url
        }
    }
}
