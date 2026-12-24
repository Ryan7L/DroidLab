package per.goweii.wanandroid.core.event

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlowEventBusTest {

    private sealed interface TestEvent {
        data class A(val value: Int) : TestEvent
        data class B(val text: String) : TestEvent
    }

    @Test
    fun `observe filters by subtype and delivers only matching events`() = runTest {
        val bus = FlowEventBus<TestEvent>()
        val received = mutableListOf<TestEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            bus.observe<TestEvent.A>().collect { received += it }
        }
        bus.post(TestEvent.A(1))
        bus.post(TestEvent.B("x"))
        bus.post(TestEvent.A(2))
        job.cancel()
        assertEquals(listOf<TestEvent>(TestEvent.A(1), TestEvent.A(2)), received)
    }

    @Test
    fun `tryPost delivers to an active collector`() = runTest {
        val bus = FlowEventBus<TestEvent>()
        val received = mutableListOf<TestEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            bus.events.collect { received += it }
        }
        assertTrue(bus.tryPost(TestEvent.A(1)))
        assertEquals(listOf<TestEvent>(TestEvent.A(1)), received)
        job.cancel()
    }

    @Test
    fun `tryPost without subscribers is not replayed to a later collector`() = runTest {
        val bus = FlowEventBus<TestEvent>()
        assertTrue(bus.tryPost(TestEvent.A(1)))
        val received = mutableListOf<TestEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            bus.events.collect { received += it }
        }
        bus.post(TestEvent.A(2))
        job.cancel()
        assertEquals(listOf<TestEvent>(TestEvent.A(2)), received)
    }

    @Test
    fun `sticky events are isolated per concrete type`() = runTest {
        val bus = FlowEventBus<TestEvent>()
        bus.postSticky(TestEvent.A(1))
        bus.postSticky(TestEvent.A(2))
        bus.postSticky(TestEvent.B("b"))
        assertEquals(TestEvent.A(2), bus.getSticky<TestEvent.A>())
        assertEquals(TestEvent.B("b"), bus.getSticky<TestEvent.B>())
        assertEquals(TestEvent.A(2), bus.observeSticky<TestEvent.A>().first())
    }

    @Test
    fun `removeSticky clears only the selected type and allows a later event`() = runTest {
        val bus = FlowEventBus<TestEvent>()
        bus.postSticky(TestEvent.A(1))
        bus.postSticky(TestEvent.B("b"))
        bus.removeSticky<TestEvent.A>()
        assertNull(bus.getSticky<TestEvent.A>())
        assertEquals(TestEvent.B("b"), bus.getSticky<TestEvent.B>())
        bus.postSticky(TestEvent.A(3))
        assertEquals(TestEvent.A(3), bus.getSticky<TestEvent.A>())
    }

    @Test
    fun `clearAllSticky removes all sticky values`() = runTest {
        val bus = FlowEventBus<TestEvent>()
        bus.postSticky(TestEvent.A(1))
        bus.postSticky(TestEvent.B("b"))
        bus.clearAllSticky()
        assertNull(bus.getSticky<TestEvent.A>())
        assertNull(bus.getSticky<TestEvent.B>())
    }

    @Test
    fun `subscriberCount tracks active collectors`() = runTest {
        val bus = FlowEventBus<TestEvent>()
        assertEquals(0, bus.subscriberCount.value)
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            bus.events.collect { }
        }
        assertEquals(1, bus.subscriberCount.value)
        job.cancel()
        yield()
        assertEquals(0, bus.subscriberCount.value)
    }
}
