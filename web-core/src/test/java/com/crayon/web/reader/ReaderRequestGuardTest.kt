package com.crayon.web.reader

import android.net.Uri
import com.crayon.web.browser.WebResourceRequestInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReaderRequestGuardTest {
    private val guard = ReaderRequestGuard()

    @Test
    fun `remote images are allowed while scripts styles and fonts are blocked`() {
        assertNull(guard.intercept(request("https://cdn.example.com/a.png", "image")))
        assertNotNull(guard.intercept(request("https://cdn.example.com/a.js", "script")))
        assertNotNull(guard.intercept(request("https://cdn.example.com/a.css", "style")))
        assertNotNull(guard.intercept(request("https://cdn.example.com/a.woff2", "font")))
    }

    @Test
    fun `missing destination falls back to extension and local asset host is skipped`() {
        assertNotNull(guard.intercept(request("https://cdn.example.com/loader.js", null)))
        assertNull(guard.intercept(request("https://cdn.example.com/photo/12345", null)))
        assertNull(guard.intercept(request("https://appassets.androidplatform.net/assets/reader/runtime.js", "script")))
        assertNull(guard.intercept(request("data:text/html;charset=utf-8;base64,PGh0bWw+", null)))
    }

    private fun request(url: String, destination: String?): WebResourceRequestInfo =
        WebResourceRequestInfo(
            url = Uri.parse(url),
            method = "GET",
            requestHeaders = if (destination == null) {
                emptyMap()
            } else {
                mapOf("Sec-Fetch-Dest" to destination)
            },
            isForMainFrame = false,
        )
}
