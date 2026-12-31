package per.goweii.wanandroid.feature.web

import android.app.Activity
import android.app.Application
import android.net.http.SslCertificate
import android.net.http.SslError
import android.os.Bundle
import android.webkit.SslErrorHandler
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.crayon.web.browser.WebNavigationDecision
import com.crayon.web.browser.WebNavigationPolicy
import com.crayon.web.browser.WebPageHost
import com.crayon.web.browser.WebPageLifecycle
import com.crayon.web.browser.WebViewConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import per.goweii.wanandroid.core.web.theme.Material3WebThemeSource

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 34], application = Application::class)
class WebHistoryTest {
    private val first = "https://example.com/a"
    private val second = "https://example.com/b"
    private val third = "https://example.com/c"

    @Test
    fun recreatedHostRestoresBothDirectionsAndPublishesButtonState() {
        Robolectric.buildActivity(Activity::class.java).setup().use { activity ->
            val original = host(activity.get())
            val view = requireNotNull(original.webView)
            listOf(first, second, third).forEach { shadowOf(view).pushEntryToHistory(it) }
            assertTrue(original.goBack())
            assertNull(original.saveHistory(third))
            val state = requireNotNull(original.saveHistory(second))
            original.release()

            var buttons = false to false
            val restored = host(activity.get(), lifecycle = object : WebPageLifecycle {
                override fun onHistoryChanged(canGoBack: Boolean, canGoForward: Boolean) {
                    buttons = canGoBack to canGoForward
                }
            })
            assertTrue(restored.restoreHistory(state, second))
            assertEquals(second, restored.webView?.url)
            assertEquals(true to true, buttons)
            assertTrue(restored.goForward())
            assertEquals(third, restored.webView?.url)
            assertTrue(restored.goBack())
            assertTrue(restored.goBack())
            assertEquals(first, restored.webView?.url)
            restored.release()
        }
    }

    @Test
    fun callbacksFromReleasedWebViewCannotUpdateRecreatedPage() {
        Robolectric.buildActivity(Activity::class.java).setup().use { activity ->
            val events = mutableListOf<String>()
            val original = host(activity.get(), lifecycle = object : WebPageLifecycle {
                override fun onPageStarted(url: String) { events += url }
                override fun onPageFinished(url: String) { events += url }
                override fun onTitleChanged(title: String) { events += title }
                override fun onProgressChanged(progress: Int) { events += progress.toString() }
                override fun onHistoryChanged(canGoBack: Boolean, canGoForward: Boolean) { events += "history" }
            })
            val view = requireNotNull(original.webView)
            val client = view.webViewClient
            val chrome = requireNotNull(view.webChromeClient)
            client.onPageStarted(view, first, null)
            assertEquals(listOf(first), events)
            original.release()
            events.clear()
            client.onPageStarted(view, second, null)
            chrome.onReceivedTitle(view, "Old title")
            chrome.onProgressChanged(view, 100)
            client.onPageFinished(view, second)
            client.doUpdateVisitedHistory(view, second, false)
            assertTrue(events.isEmpty())
        }
    }

    @Test
    fun sslErrorIsCancelledAndForwardedAsPageError() {
        Robolectric.buildActivity(Activity::class.java).setup().use { activity ->
            val errors = mutableListOf<Triple<Int, String, String>>()
            val host = host(activity.get(), lifecycle = object : WebPageLifecycle {
                override fun onPageError(errorCode: Int, description: String, url: String) {
                    errors += Triple(errorCode, description, url)
                }
            })
            val view = requireNotNull(host.webView)
            host.loadUrl(first, hasGesture = false)
            val handler = SslErrorHandler::class.java
                .getDeclaredConstructor()
                .apply { isAccessible = true }
                .newInstance() as SslErrorHandler
            val sslError = SslError(SslError.SSL_EXPIRED, unsafeAllocate<SslCertificate>(), first)

            view.webViewClient.onReceivedSslError(view, handler, sslError)

            val shadow = shadowOf(handler)
            assertTrue(shadow.wasCancelCalled())
            assertFalse(shadow.wasProceedCalled())
            assertEquals(1, errors.size)
            assertEquals(WebViewClient.ERROR_FAILED_SSL_HANDSHAKE, errors.single().first)
            assertTrue(errors.single().second.contains("证书"))
            assertEquals(first, errors.single().third)
            host.release()
        }
    }

    @Test
    fun sslErrorForSubresourceIsCancelledWithoutPageError() {
        Robolectric.buildActivity(Activity::class.java).setup().use { activity ->
            val errors = mutableListOf<Triple<Int, String, String>>()
            val host = host(activity.get(), lifecycle = object : WebPageLifecycle {
                override fun onPageError(errorCode: Int, description: String, url: String) {
                    errors += Triple(errorCode, description, url)
                }
            })
            host.loadUrl(first, hasGesture = false)
            val view = requireNotNull(host.webView)
            val handler = SslErrorHandler::class.java
                .getDeclaredConstructor()
                .apply { isAccessible = true }
                .newInstance() as SslErrorHandler
            val sslError = SslError(
                SslError.SSL_EXPIRED,
                unsafeAllocate<SslCertificate>(),
                "https://cdn.example.net/asset.js",
            )

            view.webViewClient.onReceivedSslError(view, handler, sslError)

            val shadow = shadowOf(handler)
            assertTrue(shadow.wasCancelCalled())
            assertFalse(shadow.wasProceedCalled())
            assertTrue(errors.isEmpty())
            host.release()
        }
    }

    @Test
    fun missingBlockedOrOversizedHistoryDoesNotOverrideCurrentPage() {
        Robolectric.buildActivity(Activity::class.java).setup().use { activity ->
            val original = host(activity.get())
            val web = shadowOf(requireNotNull(original.webView))
            web.pushEntryToHistory(first)
            val state = requireNotNull(original.saveHistory(first))
            val blocked = host(activity.get(), policy = WebNavigationPolicy { WebNavigationDecision.BLOCK })
            assertFalse(blocked.restoreHistory(state, first))
            assertFalse(blocked.webView?.url == first)
            blocked.release()
            web.pushEntryToHistory(first + "?q=" + "x".repeat(300_000))
            web.pushEntryToHistory(second)
            assertNull(original.saveHistory(second))
            original.release()
            val fallback = host(activity.get())
            assertFalse(fallback.restoreHistory(Bundle(), second))
            fallback.loadUrl(second, hasGesture = false)
            assertEquals(second, fallback.webView?.url)
            fallback.release()
        }
    }

    private fun host(
        activity: Activity,
        lifecycle: WebPageLifecycle? = null,
        policy: WebNavigationPolicy = WebNavigationPolicy.HTTP_ONLY,
    ) = WebPageHost(
        activity, FrameLayout(activity), WebViewConfig.browser(), Material3WebThemeSource(),
        navigationPolicy = policy, pageLifecycle = lifecycle,
    )

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T> unsafeAllocate(): T {
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val field = unsafeClass.getDeclaredField("theUnsafe")
        field.isAccessible = true
        val unsafe = field.get(null)
        val allocate = unsafeClass.getMethod("allocateInstance", Class::class.java)
        return allocate.invoke(unsafe, T::class.java) as T
    }
}
