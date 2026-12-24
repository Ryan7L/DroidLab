package per.goweii.wanandroid.data.repository

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.remote.api.DeveloperApi
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.developer.RecommendBannerDto
import per.goweii.wanandroid.data.remote.dto.developer.RecommendDto
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.BannerDto
import per.goweii.wanandroid.data.remote.response.DevResponse
import per.goweii.wanandroid.data.remote.response.WanResponse
import java.lang.reflect.Proxy

class HomeRepositoryTest {

    @Test
    fun `getBanners merges developer banners first and keeps visible official banners sorted by order`() = runTest {
        val developerApi = fakeDeveloperApi {
            DevResponse(
                code = 0,
                data = RecommendDto(
                    banners = listOf(
                        RecommendBannerDto(title = "dev", imageUrl = "https://dev", route = "dev-route"),
                    ),
                ),
            )
        }
        val wanApi = fakeWanApi(
            onGetBanners = {
                WanResponse(
                    code = 0,
                    data = listOf(
                        BannerDto(id = 1, title = "wan2", imagePath = "https://2", isVisible = 1, order = 2),
                        BannerDto(id = 2, title = "hidden", imagePath = "https://h", isVisible = 0, order = 0),
                        BannerDto(id = 3, title = "blank", imagePath = "", isVisible = 1, order = 0),
                        BannerDto(id = 4, title = "wan1", imagePath = "https://1", isVisible = 1, order = 1),
                    ),
                )
            },
        )

        val result = HomeRepository(wanApi, developerApi).getBanners()

        val banners = (result as? AppResult.Success)?.data ?: error("expected success: $result")
        assertEquals(listOf("dev", "wan1", "wan2"), banners.map { it.title })
        assertTrue(banners.first().isDeveloperBanner)
        assertFalse(banners[1].isDeveloperBanner)
        assertEquals("https://dev", banners.first().imgUrl)
    }

    @Test
    fun `getBanners falls back to official source when developer source fails`() = runTest {
        val developerApi = fakeDeveloperApi { DevResponse(code = -2, msg = "dev-fail") }
        val wanApi = fakeWanApi(
            onGetBanners = {
                WanResponse(
                    code = 0,
                    data = listOf(BannerDto(id = 1, title = "wan", imagePath = "https://wan", isVisible = 1)),
                )
            },
        )

        val result = HomeRepository(wanApi, developerApi).getBanners()

        val banners = (result as? AppResult.Success)?.data ?: error("expected success: $result")
        assertEquals(listOf("wan"), banners.map { it.title })
    }

    @Test
    fun `getBanners falls back to developer source when official source fails`() = runTest {
        val developerApi = fakeDeveloperApi {
            DevResponse(
                code = 0,
                data = RecommendDto(
                    banners = listOf(RecommendBannerDto(title = "dev", imageUrl = "https://dev", route = "r")),
                ),
            )
        }
        val wanApi = fakeWanApi(onGetBanners = { WanResponse(code = -1, message = "wan-fail") })

        val result = HomeRepository(wanApi, developerApi).getBanners()

        val banners = (result as? AppResult.Success)?.data ?: error("expected success: $result")
        assertEquals(listOf("dev"), banners.map { it.title })
        assertTrue(banners.single().isDeveloperBanner)
    }

    @Test
    fun `getBanners returns Error when both sources fail`() = runTest {
        val developerApi = fakeDeveloperApi { DevResponse(code = -2, msg = "dev-fail") }
        val wanApi = fakeWanApi(onGetBanners = { WanResponse(code = -1, message = "wan-fail") })

        val result = HomeRepository(wanApi, developerApi).getBanners()

        assertTrue(result is AppResult.Error)
        result as AppResult.Error
        assertTrue(result.message.contains("轮播图加载失败"))
        assertTrue(result.message.contains("dev-fail"))
        assertTrue(result.message.contains("wan-fail"))
    }

    @Test
    fun `getTopArticles maps all items with isTop`() = runTest {
        val wanApi = fakeWanApi(
            onGetTopArticles = {
                WanResponse(
                    code = 0,
                    data = listOf(ArticleDto(id = 11, title = "top-1"), ArticleDto(id = 12, title = "top-2")),
                )
            },
        )

        val result = HomeRepository(wanApi, fakeDeveloperApi { error("unused") }).getTopArticles()

        val articles = (result as? AppResult.Success)?.data ?: error("expected success: $result")
        assertEquals(listOf(11, 12), articles.map { it.id })
        assertTrue(articles.all { it.isTop })
    }

    private fun fakeDeveloperApi(
        onGetRecommends: suspend () -> DevResponse<RecommendDto>,
    ): DeveloperApi = Proxy.newProxyInstance(
        DeveloperApi::class.java.classLoader,
        arrayOf(DeveloperApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getRecommends" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<DevResponse<RecommendDto>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetRecommends as Function1<kotlin.coroutines.Continuation<DevResponse<RecommendDto>>, Any?>
                invokeSuspend.invoke(continuation)
            }

            else -> throw UnsupportedOperationException("Unexpected DeveloperApi call: ${method.name}")
        }
    } as DeveloperApi

    private fun fakeWanApi(
        onGetBanners: suspend () -> WanResponse<List<BannerDto>> = { error("Unexpected getBanners") },
        onGetTopArticles: suspend () -> WanResponse<List<ArticleDto>> = { error("Unexpected getTopArticles") },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getBanners" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<List<BannerDto>>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetBanners as Function1<kotlin.coroutines.Continuation<WanResponse<List<BannerDto>>>, Any?>
                invokeSuspend.invoke(continuation)
            }

            "getTopArticles" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<List<ArticleDto>>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetTopArticles as Function1<kotlin.coroutines.Continuation<WanResponse<List<ArticleDto>>>, Any?>
                invokeSuspend.invoke(continuation)
            }

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi
}
