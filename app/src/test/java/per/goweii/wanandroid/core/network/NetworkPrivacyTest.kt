package per.goweii.wanandroid.core.network

import okhttp3.logging.HttpLoggingInterceptor.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.network.event.OkHttpEvent

class NetworkPrivacyTest {
    @Test
    fun `debug logs are limited to metadata and disabled logging cannot be elevated`() {
        assertEquals(Level.BASIC, NetworkConfig.Builder().debug(true).build().logLevel)
        assertEquals(Level.BASIC, NetworkConfig.Builder().debug(true).logLevel(Level.BODY).build().logLevel)
        assertEquals(Level.NONE, NetworkConfig.Builder().debug(false).logLevel(Level.HEADERS).build().logLevel)
        assertEquals(Level.NONE, NetworkConfig.Builder().debug(true).logLevel(Level.NONE).build().logLevel)
    }

    @Test
    fun `diagnostic output omits raw URL and failure text but retains metrics`() {
        val event = OkHttpEvent().apply {
            method = "POST"
            url = "https://example.invalid/secret-path?token=secret-query"
            errorReason = "IOException: secret-error"
            httpCode = 503
            callStartTime = 100
            callEndTime = 147
        }
        val line = event.toString()
        assertFalse(line.contains("secret"))
        assertTrue(line.contains("POST"))
        assertTrue(line.contains("503"))
        assertTrue(line.contains("47"))
    }
}
