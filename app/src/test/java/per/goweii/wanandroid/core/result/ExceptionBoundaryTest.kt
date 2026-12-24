package per.goweii.wanandroid.core.result

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.ui.base.BaseViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class ExceptionBoundaryTest {
    @Test
    fun `result helpers preserve cancellation and fatal errors`() = runTest {
        for (cause in listOf(CancellationException("cancel"), AssertionError("fatal"))) {
            assertSame(cause, runCatching { runNetworkCall { throw cause } }.exceptionOrNull())
            assertSame(cause, runCatching { runCatchingResult { throw cause } }.exceptionOrNull())
        }
    }

    @Test
    fun `unexpected exception messages are not forwarded to UI`() = runTest {
        val cause = IllegalStateException("secret-query")
        val expected = AppResult.Error("请求失败，请稍后重试", throwable = cause)
        assertEquals(expected, runNetworkCall { throw cause })
        assertEquals(expected, runCatchingResult { throw cause })
    }

    @Test
    fun `only regular exceptions use the view model error path`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val caught = mutableListOf<Throwable>()
            val unhandled = mutableListOf<Throwable>()
            val vm = object : BaseViewModel() {
                fun submit(cause: Throwable) = launchSafely(
                    context = CoroutineExceptionHandler { _, error -> unhandled.add(error) },
                    onError = { caught.add(it) },
                ) { throw cause }
            }
            val ordinary = IllegalStateException()
            val fatal = AssertionError()
            vm.submit(ordinary).join()
            assertTrue(vm.submit(CancellationException()).isCancelled)
            vm.submit(fatal).join()
            assertEquals(listOf(ordinary), caught)
            assertEquals(listOf(fatal), unhandled)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
