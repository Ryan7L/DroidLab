package per.goweii.wanandroid.core.crash

import org.junit.Assert.assertTrue
import org.junit.Test

class AppCrashHandlerTest {

    @Test
    fun `formatStackTrace includes exception type and message`() {
        val trace = AppCrashHandler.formatStackTrace(IllegalStateException("boom"))
        assertTrue(trace.contains("IllegalStateException"))
        assertTrue(trace.contains("boom"))
    }

    @Test
    fun `formatStackTrace truncates oversized stack traces safely`() {
        val oversizedMessage = "x".repeat(2000)
        val trace = AppCrashHandler.formatStackTrace(RuntimeException(oversizedMessage), maxChars = 256)
        assertTrue(trace.length < 400)
        assertTrue(trace.contains("truncated"))
    }
}
