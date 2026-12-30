package per.goweii.wanandroid.feature.reader.delegate

import android.webkit.WebView
import com.crayon.web.browser.WebDownloadRequest
import com.crayon.web.browser.WebPageLifecycle
import com.crayon.web.util.ContentUtils

/**
 * 阅读页双模式（正文阅读模式 / 原网页降级模式）[WebPageLifecycle] 回调委托：
 * - 成对管理两种模式下的 WebView 挂载/释放、加载进度、错误降级、标题回填、掘金正文恢复与渲染进程重启恢复；
 * - 配合 [ReaderScrollProgressDelegate] 隔离进度状态机，便于在纯 JVM 单测中覆盖模式切换与重建路径。
 */
class ReaderWebLifecycleDelegate(
    private val progressDelegate: ReaderScrollProgressDelegate,
    private val callbacks: Callbacks,
) {

    interface Callbacks {
        fun hasActiveDocument(): Boolean
        fun currentWebViewUrl(): String
        fun currentWebViewTitle(): String
        fun isBoundFallbackDocument(url: String): Boolean
        fun onReaderPageFinished()
        fun onReaderPageError(description: String)
        fun onReaderRendererRecovered()
        fun onReaderWebViewReady(webView: WebView)
        fun onReaderWebViewReleasing(webView: WebView)
        fun onFallbackPageStarted()
        fun onFallbackInitialPageFinished(resolvedUrl: String)
        fun onFallbackTitleResolved(title: String)
        fun onFallbackTryRecoverJuejin(resolvedUrl: String)
        fun onFallbackPageFinishedFooter()
        fun onFallbackPageError(message: String, httpStatusCode: Int?, url: String)
        fun onNavigationBlocked()
        fun onRendererRecoveredToast()
        fun onOpenExternalDownload(url: String)
    }

    val readerLifecycle: WebPageLifecycle = object : WebPageLifecycle {
        override fun onPageStarted(url: String) {
            progressDelegate.resetForNewPage(
                initialLoadingProgress = if (callbacks.hasActiveDocument()) 65 else null,
            )
        }

        override fun onPageFinished(url: String) {
            callbacks.onReaderPageFinished()
        }

        override fun onProgressChanged(progress: Int) {
            if (callbacks.hasActiveDocument() && progress in 1..99) {
                progressDelegate.updateLoadingProgress(50 + progress / 2)
            }
        }

        override fun onPageError(errorCode: Int, description: String, url: String) {
            progressDelegate.resetForError()
            callbacks.onReaderPageError(description)
        }

        override fun onNavigationBlocked(url: String) {
            callbacks.onNavigationBlocked()
        }

        override fun onRendererRecovered() {
            callbacks.onReaderRendererRecovered()
            callbacks.onRendererRecoveredToast()
        }

        override fun onWebViewReady(webView: WebView) {
            callbacks.onReaderWebViewReady(webView)
            progressDelegate.attachWebView(webView, isFallback = false)
        }

        override fun onWebViewReleasing(webView: WebView) {
            progressDelegate.detachWebView(webView)
            callbacks.onReaderWebViewReleasing(webView)
        }
    }

    val browserFallbackLifecycle: WebPageLifecycle = object : WebPageLifecycle {
        override fun onPageStarted(url: String) {
            callbacks.onFallbackPageStarted()
            progressDelegate.onFallbackPageStarted()
        }

        override fun onPageFinished(url: String) {
            val resolvedUrl = callbacks.currentWebViewUrl().takeIf { it.isNotBlank() } ?: url
            callbacks.onFallbackInitialPageFinished(resolvedUrl)
            if (callbacks.isBoundFallbackDocument(resolvedUrl)) {
                val resolvedTitle = callbacks.currentWebViewTitle()
                if (resolvedTitle.isNotBlank()) {
                    callbacks.onFallbackTitleResolved(resolvedTitle)
                }
                callbacks.onFallbackTryRecoverJuejin(resolvedUrl)
            }
            progressDelegate.onFallbackPageFinished()
            callbacks.onFallbackPageFinishedFooter()
        }

        override fun onProgressChanged(progress: Int) {
            if (progress in 1..99) {
                progressDelegate.updateLoadingProgress(progress)
            }
        }

        override fun onPageError(errorCode: Int, description: String, url: String) {
            progressDelegate.resetForError()
            callbacks.onFallbackPageError(message = description, httpStatusCode = null, url = url)
        }

        override fun onHttpError(statusCode: Int, reasonPhrase: String, url: String) {
            progressDelegate.resetForError()
            callbacks.onFallbackPageError(message = reasonPhrase, httpStatusCode = statusCode, url = url)
        }

        override fun onNavigationBlocked(url: String) {
            callbacks.onNavigationBlocked()
        }

        override fun onRendererRecovered() {
            callbacks.onRendererRecoveredToast()
        }

        override fun onDownloadRequested(request: WebDownloadRequest) {
            if (ContentUtils.isHttpOrHttps(request.url)) {
                callbacks.onOpenExternalDownload(request.url)
            }
        }

        override fun onTitleChanged(title: String) {
            val currentUrl = callbacks.currentWebViewUrl()
            if (title.isNotBlank() && (currentUrl.isBlank() || callbacks.isBoundFallbackDocument(currentUrl))) {
                callbacks.onFallbackTitleResolved(title)
            }
        }

        override fun onWebViewReady(webView: WebView) {
            progressDelegate.attachWebView(webView, isFallback = true)
        }

        override fun onWebViewReleasing(webView: WebView) {
            progressDelegate.detachWebView(webView)
        }
    }
}
