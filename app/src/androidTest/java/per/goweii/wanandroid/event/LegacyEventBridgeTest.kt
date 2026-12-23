package per.goweii.wanandroid.event

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.greenrobot.eventbus.EventBus
import org.greenrobot.eventbus.Subscribe
import org.junit.Assert.assertEquals
import org.junit.Test
import per.goweii.refactory.event.AppEvent
import per.goweii.refactory.event.AppEventBus
import per.goweii.refactory.event.LegacyEventBridge

class LegacyEventBridgeTest {
    private val legacy = mutableListOf<String>()

    @Subscribe
    fun onCollection(event: CollectionEvent) {
        legacy += "article=${event.articleId}:${event.isCollect}"
    }

    @Subscribe
    fun onLogin(event: LoginEvent) {
        legacy += "login=${event.isLogin}"
    }

    @Test
    fun bothDirectionsDeliverOnce() = runBlocking(Dispatchers.Main.immediate) {
        LegacyEventBridge.install()
        val flow = mutableListOf<String>()
        val subscription = AppEventBus.events.onEach {
            when (it) {
                is AppEvent.ArticleCollectChanged -> flow += "article=${it.articleId}:${it.collected}"
                is AppEvent.AuthStateChanged -> flow += "login=${it.isLoggedIn}"
                else -> Unit
            }
        }.launchIn(this)
        val bus = EventBus.getDefault()
        bus.register(this@LegacyEventBridgeTest)
        try {
            yield()
            CollectionEvent.postCollectWithArticleId(42)
            LoginEvent(true).post()
            AppEventBus.tryPost(AppEvent.ArticleCollectChanged(42, false))
            AppEventBus.tryPost(AppEvent.AuthStateChanged(false))
            yield()
            val expected = listOf("article=42:true", "login=true", "article=42:false", "login=false")
            assertEquals(expected, legacy)
            assertEquals(expected, flow)
            CollectionEvent.postUncollectWithCollectId(99)
            yield()
            assertEquals(expected, flow)
        } finally {
            bus.unregister(this@LegacyEventBridgeTest)
            subscription.cancel()
        }
    }
}
