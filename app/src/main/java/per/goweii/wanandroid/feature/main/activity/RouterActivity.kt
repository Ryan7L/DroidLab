package per.goweii.wanandroid.feature.main.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import per.goweii.wanandroid.ui.base.BaseActivity
import per.goweii.swipeback.SwipeBackAbility
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.wanandroid.app.runtime.ActivityStackManager
import per.goweii.wanandroid.core.log.LogUtils
import per.goweii.wanandroid.core.router.UrlOpenUtils

/**
 * 外部链接（ACTION_VIEW）与系统分享文本（ACTION_SEND）统一入口路由页。
 */
class RouterActivity : BaseActivity(), SwipeBackAbility.Direction {

    override val applyDefaultBottomSystemBarInset: Boolean = false

    @SwipeBackDirection
    override fun swipeBackDirection(): Int = 0

    override fun initView(savedInstanceState: Bundle?) {
        val mainActivity = ActivityStackManager.findActivity<MainActivity>()
        LogUtils.i(TAG, "findActivity=$mainActivity")
        if (mainActivity == null) {
            LogUtils.i(TAG, "start MainActivity")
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
                delay(100L)
            }
            if (!isFinishing && !isDestroyed) {
                parseIntent(intent)
                finish()
            }
        }
    }

    private fun parseIntent(intent: Intent?) {
        val action = intent?.action ?: return
        LogUtils.d(TAG, "action=$action")
        when (action) {
            Intent.ACTION_VIEW -> handleOpenUrl(intent.data)
            Intent.ACTION_SEND -> handleShareText(intent.getStringExtra(Intent.EXTRA_TEXT))
        }
    }

    private fun handleOpenUrl(data: Uri?) {
        LogUtils.d(TAG, "data=$data")
        if (data == null) return
        val scheme = data.scheme
        if (scheme != "http" && scheme != "https") return
        UrlOpenUtils.with(data.toString()).open(this)
    }

    private fun handleShareText(sharedText: String?) {
        val parsed = extractSharedArticle(sharedText) ?: return
        LogUtils.d(TAG, "sharedMsg=${parsed.first}, sharedUrl=${parsed.second}")
        ShareArticleActivity.start(this, parsed.first, parsed.second)
    }

    companion object {
        private const val TAG = "RouterActivity"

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
