package per.goweii.wanandroid.feature.main

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import android.content.pm.PackageManager
import per.goweii.wanandroid.app.Constant
import per.goweii.wanandroid.core.download.ApkDownloader
import per.goweii.wanandroid.core.download.DownloadState
import per.goweii.wanandroid.core.router.Param
import per.goweii.wanandroid.core.router.RouterMap
import per.goweii.wanandroid.core.theme.LauncherIconManager
import per.goweii.wanandroid.core.theme.Skin
import per.goweii.wanandroid.feature.main.activity.RouterActivity
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ApkDownloaderAndRouterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `ApkDownloader retries primary url then falls back to backup url and writes target atomically`() =
        runTest {
            val payload = ByteArray(4096) { (it % 127).toByte() }
            val requestedUrls = mutableListOf<String>()
            val client = OkHttpClient.Builder()
                .addInterceptor(Interceptor { chain ->
                    val request = chain.request()
                    val url = request.url.toString()
                    requestedUrls += url
                    if (url.contains("primary")) {
                        Response.Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(503)
                            .message("Unavailable")
                            .body("error".toResponseBody("text/plain".toMediaType()))
                            .build()
                    } else {
                        Response.Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body(payload.toResponseBody("application/vnd.android.package-archive".toMediaType()))
                            .build()
                    }
                })
                .build()

            val targetFile = File(tempFolder.root, "update.apk")
            val downloader = ApkDownloader(
                okHttpClient = client,
                ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            )

            val states = downloader.download(
                urls = listOf("https://example.com/primary.apk", "https://example.com/backup.apk"),
                targetFile = targetFile,
                maxRetriesPerUrl = 2,
            ).toList()

            assertEquals(
                listOf(
                    "https://example.com/primary.apk",
                    "https://example.com/primary.apk",
                    "https://example.com/backup.apk",
                ),
                requestedUrls,
            )
            assertTrue(states.last() is DownloadState.Completed)
            assertTrue(targetFile.exists())
            assertArrayEquals(payload, targetFile.readBytes())
            assertFalse(File(tempFolder.root, "update.apk.part").exists())
        }

    @Test
    fun `ApkDownloader emits Failed and removes temp file when all urls fail`() = runTest {
        val client = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .body("missing".toResponseBody("text/plain".toMediaType()))
                    .build()
            })
            .build()

        val targetFile = File(tempFolder.root, "missing.apk")
        val downloader = ApkDownloader(
            okHttpClient = client,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        val states = downloader.download(
            urls = listOf("https://example.com/missing.apk"),
            targetFile = targetFile,
            maxRetriesPerUrl = 2,
        ).toList()

        assertTrue(states.last() is DownloadState.Failed)
        assertFalse(targetFile.exists())
        assertFalse(File(tempFolder.root, "missing.apk.part").exists())
    }

    @Test
    fun `ApkDownloader formatSpeed formats B KB and MB properly`() {
        assertEquals("", ApkDownloader.formatSpeed(0f))
        assertEquals("512B/s", ApkDownloader.formatSpeed(512f))
        assertEquals("2.5KB/s", ApkDownloader.formatSpeed(2560f))
        assertEquals("1.50MB/s", ApkDownloader.formatSpeed(1.5f * 1024f * 1024f))
    }

    @Test
    fun `RouterActivity extractSharedArticle parses title and url accurately`() {
        assertEquals(
            "好文推荐" to "https://wanandroid.com/blog/show/2",
            RouterActivity.extractSharedArticle("好文推荐 https://wanandroid.com/blog/show/2 来自浏览器"),
        )
        assertEquals(
            "" to "http://example.com/post",
            RouterActivity.extractSharedArticle("http://example.com/post"),
        )
        assertNull(RouterActivity.extractSharedArticle("不包含链接的纯文本"))
        assertNull(RouterActivity.extractSharedArticle(null))
    }

    @Test
    fun `RouterMap url appends query parameters with question mark then ampersand`() {
        assertEquals(
            "wana://wanandroid.com/main/user_page",
            RouterMap.USER_PAGE.url(),
        )
        assertEquals(
            "wana://wanandroid.com/main/user_page?id=42",
            RouterMap.USER_PAGE.url(Param("id", "42")),
        )
        assertEquals(
            "wana://wanandroid.com/main/user_page?id=42&second_floor=true",
            RouterMap.USER_PAGE.url(Param("id", "42"), Param("second_floor", "true")),
        )
    }

    @Test
    fun `Constant local doc asset url accepts privacy policy and rejects traversal or external hosts`() {
        assertEquals(
            "https://appassets.androidplatform.net/assets/doc/privacy_policy.html",
            Constant.PRIVACY_POLICY_URL,
        )
        assertTrue(Constant.isLocalDocAssetUrl(Constant.PRIVACY_POLICY_URL))
        assertFalse(Constant.isLocalDocAssetUrl("file:///android_asset/doc/privacy_policy.html"))
        assertFalse(Constant.isLocalDocAssetUrl("https://appassets.androidplatform.net/assets/reader/runtime.js"))
        assertFalse(Constant.isLocalDocAssetUrl("https://appassets.androidplatform.net/assets/doc/../reader/runtime.js"))
        assertFalse(Constant.isLocalDocAssetUrl("https://appassets.androidplatform.net.evil.com/assets/doc/privacy_policy.html"))
        assertFalse(Constant.isLocalDocAssetUrl("http://appassets.androidplatform.net/assets/doc/privacy_policy.html"))
    }

    @Test
    fun `RouterActivity classifyExternalRoute dispatches wana scheme and http urls while ignoring others`() {
        assertEquals(
            RouterActivity.ExternalRouteKind.INTERNAL_ROUTER,
            RouterActivity.classifyExternalRoute("wana://wanandroid.com/mine/setting"),
        )
        assertEquals(
            RouterActivity.ExternalRouteKind.INTERNAL_ROUTER,
            RouterActivity.classifyExternalRoute("WANA://wanandroid.com/main/user_page?id=42"),
        )
        assertEquals(
            RouterActivity.ExternalRouteKind.HTTP_URL,
            RouterActivity.classifyExternalRoute("https://wanandroid.com/blog/show/2"),
        )
        assertEquals(
            RouterActivity.ExternalRouteKind.HTTP_URL,
            RouterActivity.classifyExternalRoute("http://wanandroid.com/blog/show/2"),
        )
        assertNull(RouterActivity.classifyExternalRoute("file:///android_asset/doc/privacy_policy.html"))
        assertNull(RouterActivity.classifyExternalRoute("javascript:alert(1)"))
        assertNull(RouterActivity.classifyExternalRoute(null))
    }

    @Test
    fun `LauncherIconManager pickEnabledSkin selects active themed launcher when default is disabled`() {
        val violetActiveStates = mapOf(
            Skin.DEFAULT to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            Skin.VIOLET to PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            Skin.TEAL to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            Skin.ROSE to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            Skin.AMBER to PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        )
        assertEquals(Skin.VIOLET, LauncherIconManager.pickEnabledSkin(Skin.VIOLET, violetActiveStates))
        assertEquals(Skin.VIOLET, LauncherIconManager.pickEnabledSkin(Skin.DEFAULT, violetActiveStates))

        val defaultManifestStates = Skin.entries.associateWith {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        }
        assertEquals(Skin.DEFAULT, LauncherIconManager.pickEnabledSkin(Skin.DEFAULT, defaultManifestStates))

        val allDisabledStates = Skin.entries.associateWith {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        assertNull(LauncherIconManager.pickEnabledSkin(Skin.TEAL, allDisabledStates))
    }
}
