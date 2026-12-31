package per.goweii.wanandroid.feature.reader.delegate

import android.view.View
import android.webkit.WebView
import kotlin.math.roundToInt

/**
 * 阅读页加载进度与滚动阅读进度同步委托：
 * - 统一管理加载期进度与真实滚动进度的互斥切换（上报真实阅读进度后不再被加载进度覆盖）；
 * - 在阅读模式兜底原生 WebView 触底状态，消除 CSS 高度与原生滚动区误差；
 * - 在原网页降级模式负责短页延迟校验与回调清理，与 WebView 生命周期成对挂载/卸载。
 */
class ReaderScrollProgressDelegate(
    private val isActive: () -> Boolean,
    private val isFallbackMode: () -> Boolean,
    private val currentWebView: () -> WebView?,
    private val fallbackContainer: () -> View?,
    private val onProgressBarUpdate: (progress: Int, animated: Boolean) -> Unit,
    private val onReaderProgressReported: (percent: Float) -> Unit,
) {
    var hasReportedReadProgress: Boolean = false
        private set
    
    var fallbackPageFinished: Boolean = false
        private set
    
    private var pendingFallbackProgressSync: Runnable? = null
    
    fun resetForNewPage(initialLoadingProgress: Int? = null) {
        cancelFallbackSync()
        fallbackPageFinished = false
        hasReportedReadProgress = false
        if (initialLoadingProgress != null) {
            updateLoadingProgress(initialLoadingProgress)
        }
    }
    
    fun resetForError() {
        cancelFallbackSync()
        fallbackPageFinished = false
        hasReportedReadProgress = false
        updateLoadingProgress(0)
    }
    
    fun updateLoadingProgress(progress: Int) {
        if (hasReportedReadProgress) return
        onProgressBarUpdate(progress.coerceIn(0, 100), true)
    }
    
    fun onReaderScrollProgress(percent: Float) {
        val clamped = percent.coerceIn(0f, 1f)
        hasReportedReadProgress = true
        onReaderProgressReported(clamped)
        onProgressBarUpdate((clamped * 100f).roundToInt(), false)
    }
    
    fun syncReaderProgress(
        webView: WebView? = currentWebView(),
        allowShortComplete: Boolean = true,
    ) {
        webView?.evaluateJavascript(
            "window.__readerSyncProgress && window.__readerSyncProgress($allowShortComplete);",
            null,
        )
    }
    
    fun onFallbackPageStarted() {
        resetForNewPage(initialLoadingProgress = 15)
    }
    
    fun onFallbackPageFinished() {
        fallbackPageFinished = true
        scheduleFallbackSync()
    }
    
    fun attachWebView(webView: WebView, isFallback: Boolean) {
        webView.setOnScrollChangeListener { v, _, scrollY, _, _ ->
            if (!isFallback) {
                // 阅读模式下兜底校验原生 WebView 触底状态，消除 CSS 高度与原生滚动区误差。
                if (scrollY > 0 && !v.canScrollVertically(1)) {
                    onReaderScrollProgress(1f)
                }
                return@setOnScrollChangeListener
            }
            updateFallbackReadProgress(webView, allowShortComplete = fallbackPageFinished)
        }
    }
    
    fun detachWebView(webView: WebView) {
        cancelFallbackSync()
        webView.setOnScrollChangeListener(null)
    }
    
    fun cancelFallbackSync() {
        pendingFallbackProgressSync?.let { task ->
            currentWebView()?.removeCallbacks(task)
            fallbackContainer()?.removeCallbacks(task)
        }
        pendingFallbackProgressSync = null
    }
    
    fun release() {
        cancelFallbackSync()
    }
    
    private fun scheduleFallbackSync() {
        val webView = currentWebView() ?: return
        cancelFallbackSync()
        val syncTask = Runnable {
            if (!isActive() || !isFallbackMode()) return@Runnable
            val current = currentWebView() ?: return@Runnable
            updateFallbackReadProgress(current, allowShortComplete = true)
        }
        pendingFallbackProgressSync = syncTask
        webView.post(syncTask)
        webView.postDelayed(syncTask, FALLBACK_SYNC_DELAY_MS)
    }
    
    @Suppress("DEPRECATION")
    private fun updateFallbackReadProgress(webView: WebView, allowShortComplete: Boolean) {
        val percent = computeFallbackReadProgress(
            viewHeight = webView.height,
            scrollY = webView.scrollY,
            contentHeight = webView.contentHeight,
            scale = webView.scale,
            canScrollDown = webView.canScrollVertically(1),
            canScrollUp = webView.canScrollVertically(-1),
            allowShortComplete = allowShortComplete,
        ) ?: return
        hasReportedReadProgress = true
        onProgressBarUpdate((percent * 100f).roundToInt(), false)
    }
    
    companion object {
        private const val FALLBACK_SYNC_DELAY_MS = 320L
        
        /**
         * 计算原网页降级模式下的阅读进度（纯函数）：
         * - 视图高度尚未测量或短页未完成首载时返回 `null`，避免误报 100%；
         * - 无法继续向下滚动时返回 `1f`；
         * - 其余按原生滚动比例返回 `0f..0.99f`。
         */
        internal fun computeFallbackReadProgress(
            viewHeight: Int,
            scrollY: Int,
            contentHeight: Int,
            scale: Float,
            canScrollDown: Boolean,
            canScrollUp: Boolean,
            allowShortComplete: Boolean,
        ): Float? {
            if (viewHeight <= 0) return null
            if (!canScrollDown) {
                return if (!canScrollUp && !allowShortComplete) null else 1f
            }
            val contentHeightPx = contentHeight * scale
            val maxScroll = (contentHeightPx - viewHeight).coerceAtLeast(1f)
            return (scrollY / maxScroll).coerceIn(0f, 0.99f)
        }
    }
}
