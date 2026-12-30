package per.goweii.wanandroid.feature.reader

import android.webkit.WebView
import com.crayon.web.browser.WebDownloadRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.feature.reader.delegate.ReaderScrollProgressDelegate
import per.goweii.wanandroid.feature.reader.delegate.ReaderWebLifecycleDelegate

class ReaderDelegatesTest {

    @Test
    fun `computeFallbackReadProgress handles unmeasured, short-page, mid-scroll, and bottom states`() {
        // Unmeasured viewport
        assertNull(
            ReaderScrollProgressDelegate.computeFallbackReadProgress(
                viewHeight = 0,
                scrollY = 0,
                contentHeight = 1000,
                scale = 1f,
                canScrollDown = false,
                canScrollUp = false,
                allowShortComplete = true,
            ),
        )
        // Short page before onPageFinished must not prematurely report 100%
        assertNull(
            ReaderScrollProgressDelegate.computeFallbackReadProgress(
                viewHeight = 800,
                scrollY = 0,
                contentHeight = 400,
                scale = 1f,
                canScrollDown = false,
                canScrollUp = false,
                allowShortComplete = false,
            ),
        )
        // Short page after onPageFinished reports 100%
        assertEquals(
            1f,
            ReaderScrollProgressDelegate.computeFallbackReadProgress(
                viewHeight = 800,
                scrollY = 0,
                contentHeight = 400,
                scale = 1f,
                canScrollDown = false,
                canScrollUp = false,
                allowShortComplete = true,
            )!!,
            0.0001f,
        )
        // Scrollable page mid-scroll (contentHeightPx=2000, viewHeight=800 -> maxScroll=1200, scrollY=600 -> 0.5)
        assertEquals(
            0.5f,
            ReaderScrollProgressDelegate.computeFallbackReadProgress(
                viewHeight = 800,
                scrollY = 600,
                contentHeight = 1000,
                scale = 2f,
                canScrollDown = true,
                canScrollUp = true,
                allowShortComplete = true,
            )!!,
            0.0001f,
        )
        // Reached bottom while scrollable up reports 100% even if allowShortComplete is false
        assertEquals(
            1f,
            ReaderScrollProgressDelegate.computeFallbackReadProgress(
                viewHeight = 800,
                scrollY = 1200,
                contentHeight = 1000,
                scale = 2f,
                canScrollDown = false,
                canScrollUp = true,
                allowShortComplete = false,
            )!!,
            0.0001f,
        )
    }

    @Test
    fun `reader lifecycle maps loading progress, protects reported read progress, and triggers fallback on error`() {
        val barUpdates = mutableListOf<Pair<Int, Boolean>>()
        val reportedProgress = mutableListOf<Float>()
        val events = mutableListOf<String>()
        var hasDoc = true

        val progress = ReaderScrollProgressDelegate(
            isActive = { true },
            isFallbackMode = { false },
            currentWebView = { null },
            fallbackContainer = { null },
            onProgressBarUpdate = { p, anim -> barUpdates += p to anim },
            onReaderProgressReported = { reportedProgress += it },
        )
        val lifecycle = ReaderWebLifecycleDelegate(
            progressDelegate = progress,
            callbacks = recordingCallbacks(
                hasDoc = { hasDoc },
                events = events,
            ),
        )

        lifecycle.readerLifecycle.onPageStarted("https://example.com/a")
        lifecycle.readerLifecycle.onProgressChanged(50) // 50 + 25 = 75
        assertEquals(listOf(65 to true, 75 to true), barUpdates)

        // Once real reading progress is reported, loading progress must not overwrite it
        progress.onReaderScrollProgress(0.42f)
        lifecycle.readerLifecycle.onProgressChanged(90)
        assertEquals(listOf(0.42f), reportedProgress)
        assertEquals(42 to false, barUpdates.last())
        assertEquals(3, barUpdates.size)

        // Page error resets progress to 0 and requests switch to browser fallback
        lifecycle.readerLifecycle.onPageError(-2, "net err", "https://example.com/a")
        assertFalse(progress.hasReportedReadProgress)
        assertEquals(0 to true, barUpdates.last())
        assertEquals(listOf("readerError:net err"), events)

        // Renderer recovery restores reader state and shows toast
        lifecycle.readerLifecycle.onRendererRecovered()
        assertEquals(
            listOf("readerError:net err", "readerRecovered", "toastRecovered"),
            events,
        )

        // Without active document, loading progress is suppressed
        hasDoc = false
        barUpdates.clear()
        lifecycle.readerLifecycle.onPageStarted("https://example.com/b")
        lifecycle.readerLifecycle.onProgressChanged(40)
        assertTrue(barUpdates.isEmpty())
    }

    @Test
    fun `fallback lifecycle guards bound document title and recovery, routes HTTP errors, and filters downloads`() {
        val barUpdates = mutableListOf<Pair<Int, Boolean>>()
        val events = mutableListOf<String>()
        var bound = true
        var webUrl = "https://juejin.cn/post/123"
        var webTitle = "掘金正文"

        val progress = ReaderScrollProgressDelegate(
            isActive = { true },
            isFallbackMode = { true },
            currentWebView = { null },
            fallbackContainer = { null },
            onProgressBarUpdate = { p, anim -> barUpdates += p to anim },
            onReaderProgressReported = {},
        )
        val lifecycle = ReaderWebLifecycleDelegate(
            progressDelegate = progress,
            callbacks = recordingCallbacks(
                hasDoc = { false },
                currentUrl = { webUrl },
                currentTitle = { webTitle },
                isBound = { bound },
                events = events,
            ),
        )

        lifecycle.browserFallbackLifecycle.onPageStarted(webUrl)
        assertEquals(15 to true, barUpdates.last())
        assertFalse(progress.fallbackPageFinished)

        lifecycle.browserFallbackLifecycle.onPageFinished(webUrl)
        assertTrue(progress.fallbackPageFinished)
        assertEquals(
            listOf(
                "fallbackStart",
                "fallbackInitialFinished:$webUrl",
                "fallbackTitle:掘金正文",
                "fallbackJuejin:$webUrl",
                "fallbackFooter",
            ),
            events,
        )

        // Unbound document must NOT overwrite article title or attempt Juejin recovery
        events.clear()
        bound = false
        webUrl = "https://other.site/login"
        webTitle = "登录页"
        lifecycle.browserFallbackLifecycle.onPageFinished(webUrl)
        lifecycle.browserFallbackLifecycle.onTitleChanged("登录页")
        assertEquals(
            listOf("fallbackInitialFinished:$webUrl", "fallbackFooter"),
            events,
        )

        // HTTP 404 resets progress and routes to error view with status code
        events.clear()
        lifecycle.browserFallbackLifecycle.onHttpError(404, "Not Found", "https://example.com/missing")
        assertEquals(0 to true, barUpdates.last())
        assertEquals(listOf("fallbackError:404:Not Found:https://example.com/missing"), events)

        // Downloads only open http/https links
        events.clear()
        lifecycle.browserFallbackLifecycle.onDownloadRequested(
            WebDownloadRequest("https://example.com/file.pdf", "", "", "application/pdf", 10L),
        )
        lifecycle.browserFallbackLifecycle.onDownloadRequested(
            WebDownloadRequest("blob:https://example.com/abc", "", "", "application/octet-stream", 10L),
        )
        assertEquals(listOf("download:https://example.com/file.pdf"), events)
    }

    private fun recordingCallbacks(
        hasDoc: () -> Boolean,
        currentUrl: () -> String = { "" },
        currentTitle: () -> String = { "" },
        isBound: (String) -> Boolean = { true },
        events: MutableList<String>,
    ): ReaderWebLifecycleDelegate.Callbacks = object : ReaderWebLifecycleDelegate.Callbacks {
        override fun hasActiveDocument(): Boolean = hasDoc()
        override fun currentWebViewUrl(): String = currentUrl()
        override fun currentWebViewTitle(): String = currentTitle()
        override fun isBoundFallbackDocument(url: String): Boolean = isBound(url)
        override fun onReaderPageFinished() {
            events += "readerFinished"
        }

        override fun onReaderPageError(description: String) {
            events += "readerError:$description"
        }

        override fun onReaderRendererRecovered() {
            events += "readerRecovered"
        }

        override fun onReaderWebViewReady(webView: WebView) {
            events += "readerReady"
        }

        override fun onReaderWebViewReleasing(webView: WebView) {
            events += "readerReleasing"
        }

        override fun onFallbackPageStarted() {
            events += "fallbackStart"
        }

        override fun onFallbackInitialPageFinished(resolvedUrl: String) {
            events += "fallbackInitialFinished:$resolvedUrl"
        }

        override fun onFallbackTitleResolved(title: String) {
            events += "fallbackTitle:$title"
        }

        override fun onFallbackTryRecoverJuejin(resolvedUrl: String) {
            events += "fallbackJuejin:$resolvedUrl"
        }

        override fun onFallbackPageFinishedFooter() {
            events += "fallbackFooter"
        }

        override fun onFallbackPageError(message: String, httpStatusCode: Int?, url: String) {
            events += "fallbackError:$httpStatusCode:$message:$url"
        }

        override fun onNavigationBlocked() {
            events += "blocked"
        }

        override fun onRendererRecoveredToast() {
            events += "toastRecovered"
        }

        override fun onOpenExternalDownload(url: String) {
            events += "download:$url"
        }
    }
}
