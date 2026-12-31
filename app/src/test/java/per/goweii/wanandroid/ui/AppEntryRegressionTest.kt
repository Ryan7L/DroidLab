package per.goweii.wanandroid.ui

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ClipboardManager
import android.os.Looper
import androidx.activity.ComponentActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.event.LoginNotifier
import per.goweii.wanandroid.core.ext.openOrCopyQQ
import per.goweii.wanandroid.core.tts.TtsManager
import per.goweii.wanandroid.core.tts.TtsNotification
import per.goweii.wanandroid.core.tts.TtsPlaybackController
import per.goweii.wanandroid.core.tts.TtsSource
import per.goweii.wanandroid.feature.reader.ReaderActivity
import per.goweii.wanandroid.feature.web.WebActivity
import per.goweii.wanandroid.testing.StubWanApi
import per.goweii.wanandroid.testing.createSignedInTestAuthManager
import per.goweii.wanandroid.ui.toast.ToastMaker

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppEntryRegressionTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val source = TtsSource("https://example.org/article", null, "Title", "<p>测试文章。</p>")

    @Before
    fun setup() {
        AppManager.attach(app)
        ToastMaker.init(app)
    }

    @Test
    fun unavailableQQCopiesContact() {
        shadowOf(app).checkActivities(true)
        app.openOrCopyQQ("123456")
        val clip = app.getSystemService(ClipboardManager::class.java).primaryClip
        assertEquals("123456", clip?.getItemAt(0)?.text)
    }

    @Test
    fun expiryWaitsForResumeAndIsConsumedOnlyOnce() {
        val auth = createSignedInTestAuthManager(StubWanApi(), FlowEventBus())
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { host ->
            var redirects = 0
            repeat(2) { LoginNotifier.observe(host.get(), auth) { redirects++ } }
            host.pause()
            runBlocking { auth.handleAuthExpired() }
            assertEquals(0, redirects)
            host.resume()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(1, redirects)
            host.pause().resume()
            assertEquals(1, redirects)
        }
    }

    @Test
    fun notificationReturnsToSourceWithArticleMetadataAndNoHtml() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifications = app.getSystemService(NotificationManager::class.java)
        val notification = TtsNotification(app)
        for (reader in listOf(true, false)) {
            notification.show(source.copy(fromReader = reader, articleId = 7, collectId = 8, collected = true))
            val intent = shadowOf(notifications.activeNotifications.single().notification.contentIntent).savedIntent
            assertEquals(if (reader) ReaderActivity::class.java.name else WebActivity::class.java.name, intent.component?.className)
            assertEquals(source.url, intent.getStringExtra("url"))
            assertEquals(source.title, intent.getStringExtra("title"))
            assertEquals(7, intent.getIntExtra("articleId", -1))
            assertEquals(8, intent.getIntExtra("collectId", -1))
            assertTrue(intent.getBooleanExtra("collected", false))
            assertFalse(intent.hasExtra("html"))
        }
        notification.cancel()
    }

    @Test
    fun listeningRequestsPermissionAndGrantPublishesCurrentPlayback() {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        shadowOf(app).denyPermissions(permission)
        Robolectric.buildActivity(ComponentActivity::class.java).use { host ->
            val activity = host.get()
            val controller = TtsPlaybackController(activity)
            host.setup()
            val manager = TtsManager.getInstance(activity)
            val notifications = app.getSystemService(NotificationManager::class.java)
            try {
                controller.playOrQueue(source)
                val request = shadowOf(activity).lastRequestedPermission
                assertEquals(listOf(permission), request.requestedPermissions.toList())
                assertTrue(notifications.activeNotifications.isEmpty())
                assertTrue(manager.isSpeaking)
                manager.pause()
                assertFalse(manager.isSpeaking)
                controller.playOrQueue(source)
                assertTrue(manager.isSpeaking)
                shadowOf(app).grantPermissions(permission)
                activity.activityResultRegistry.dispatchResult(request.requestCode, true)
                assertEquals(1, notifications.activeNotifications.size)
            } finally {
                manager.release()
            }
        }
    }

    @Test
    fun deniedPermissionStillAllowsCompletionAndReplay() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Robolectric.buildActivity(ComponentActivity::class.java).use { host ->
            val activity = host.get()
            val controller = TtsPlaybackController(activity)
            host.setup()
            val manager = TtsManager.getInstance(activity)
            try {
                controller.playOrQueue(source)
                val request = shadowOf(activity).lastRequestedPermission
                activity.activityResultRegistry.dispatchResult(request.requestCode, false)
                val main = shadowOf(Looper.getMainLooper())
                val deadline = System.nanoTime() + 5_000_000_000L
                while (manager.isSpeaking && System.nanoTime() < deadline) {
                    main.idle()
                    Thread.sleep(5)
                }
                val engine = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
                assertEquals("测试文章。", engine.lastSpokenText)
                assertFalse(manager.isSpeaking)
                engine.clearLastSpokenText()
                controller.playOrQueue(source)
                assertEquals("测试文章。", engine.lastSpokenText)
                assertTrue(manager.isSpeaking)
                assertTrue(app.getSystemService(NotificationManager::class.java).activeNotifications.isEmpty())
            } finally {
                manager.release()
            }
        }
    }
}
