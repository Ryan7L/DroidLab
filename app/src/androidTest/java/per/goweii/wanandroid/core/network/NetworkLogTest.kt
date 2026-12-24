package per.goweii.wanandroid.core.network

import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.FormBody
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.log.AppLogger
import java.io.IOException
import java.util.UUID

class NetworkLogTest {
    @Test
    fun debugFileContainsMetricsWithoutCredentials() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val runId = UUID.randomUUID()
        val marker = "SyntheticCredential-$runId"
        val start = "Begin-$runId"
        AppLogger.d(start)
        val client = RetrofitClient.getInstance(context)
            .getOkHttpClient(enableOptimization = false, logLevel = HttpLoggingInterceptor.Level.BODY)
            .newBuilder()
            .addInterceptor { chain ->
                if (chain.request().method == "GET") throw IOException("network failure $marker")
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(202).message("accepted").header("Set-Cookie", "session=$marker")
                    .body("""{"token":"$marker"}""".toResponseBody()).build()
            }
            .build()
        assertFalse(client.interceptors.any { it is HttpLoggingInterceptor })
        val request = Request.Builder().url("https://example.invalid/$marker?key=$marker")
            .header("Cookie", "session=$marker").header("Authorization", "Bearer $marker")
            .header("X-User-Token", marker)
            .post(FormBody.Builder().add("password", marker).build()).build()
        client.newCall(request).execute().use { assertEquals(202, it.code) }
        val error = runCatching { client.newCall(request.newBuilder().get().build()).execute().close() }
        assertTrue(error.exceptionOrNull() is IOException)

        // XLog 异步写文件。用独立的非敏感结束标记确认检查覆盖本次请求。
        val end = "NetworkLogTest-$runId"
        AppLogger.d(end)
        val dir = AppLogger.getLogDir(context)
        repeat(100) {
            val logs = dir.listFiles().orEmpty().filter { it.isFile }
                .sortedBy { it.lastModified() }.joinToString("\n") { it.readText() }
            if (end in logs) {
                assertTrue(start in logs)
                val current = logs.substringAfter(start).substringBefore(end)
                // 应用拦截器直接返回模拟响应，不会触发网络层的 responseHeadersEnd。
                assertTrue(current.lineSequence().any { "POST HTTP" in it && "success=true" in it })
                assertTrue(current.lineSequence().any { "GET HTTP" in it && "success=false" in it })
                assertFalse(marker in logs)
                return
            }
            Thread.sleep(50)
        }
        error("Timed out waiting for debug file output")
    }
}
