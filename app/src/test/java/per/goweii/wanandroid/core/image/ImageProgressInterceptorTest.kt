package per.goweii.wanandroid.core.image

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageProgressInterceptorTest {

    @After
    fun tearDown() {
        ImageProgressInterceptor.clearAllForTest()
    }

    @Test
    fun `ImageProgressInterceptor reports monotonic progress from 0 to 1 and cleans up on completion`() {
        val url = "https://example.com/photo.jpg"
        val payload = ByteArray(16 * 1024) { (it % 127).toByte() }
        val client = OkHttpClient.Builder()
            .addInterceptor(ImageProgressInterceptor)
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody("image/jpeg".toMediaType()))
                    .build()
            })
            .build()

        val reported = mutableListOf<Float>()
        val listener = ImageProgressListener { progress -> reported += progress }
        ImageProgressInterceptor.addListener(url, listener)

        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            val bytes = response.body.bytes()
            assertEquals(payload.size, bytes.size)
        }

        assertTrue(reported.isNotEmpty())
        assertEquals(0f, reported.first(), 0.0001f)
        assertEquals(1f, reported.last(), 0.0001f)
        for (i in 1 until reported.size) {
            assertTrue(reported[i] >= reported[i - 1])
        }

        // 完成后应自动清理监听，再次请求不会重复触发旧监听器
        val countAfterFirst = reported.size
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            response.body.bytes()
        }
        assertEquals(countAfterFirst, reported.size)
    }

    @Test
    fun `removeListener prevents callbacks before request executes`() {
        val url = "https://example.com/removed.jpg"
        val client = OkHttpClient.Builder()
            .addInterceptor(ImageProgressInterceptor)
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("hello".toResponseBody("text/plain".toMediaType()))
                    .build()
            })
            .build()

        var called = false
        val listener = ImageProgressListener { called = true }
        ImageProgressInterceptor.addListener(url, listener)
        ImageProgressInterceptor.removeListener(url, listener)

        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            response.body.bytes()
        }
        assertEquals(false, called)
    }
}
