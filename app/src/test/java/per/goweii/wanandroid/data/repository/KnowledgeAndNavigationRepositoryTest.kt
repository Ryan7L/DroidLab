package per.goweii.wanandroid.data.repository

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.ChapterDto
import per.goweii.wanandroid.data.remote.dto.wan.NavigationDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import java.lang.reflect.Proxy

class KnowledgeAndNavigationRepositoryTest {

    @Test
    fun `getSystemTree maps nested chapters`() = runTest {
        val api = fakeWanApi(
            onGetSystemTree = {
                WanResponse(
                    code = 0,
                    data = listOf(
                        ChapterDto(
                            id = 1,
                            name = "root",
                            children = listOf(ChapterDto(id = 2, name = "child")),
                        ),
                    ),
                )
            },
        )

        val result = KnowledgeRepository(api).getSystemTree()

        val chapters = (result as? AppResult.Success)?.data ?: error("expected success: $result")
        assertEquals(1, chapters.size)
        assertEquals("root", chapters.first().name)
        assertEquals("child", chapters.first().children.single().name)
    }

    @Test
    fun `getArticlesByChapter passes page cid pageSize and maps articles`() = runTest {
        var capturedPage = -1
        var capturedCid = -1
        var capturedSize: Int? = null
        val api = fakeWanApi(
            onGetArticlesByChapter = { page, cid, size ->
                capturedPage = page
                capturedCid = cid
                capturedSize = size
                WanResponse(
                    code = 0,
                    data = PageDto(
                        curPage = 3,
                        datas = listOf(ArticleDto(id = 9, title = "chapter-article")),
                        over = false,
                    ),
                )
            },
        )

        val result = KnowledgeRepository(api).getArticlesByChapter(chapterId = 3, page = 2, pageSize = 20)

        val page = (result as? AppResult.Success)?.data ?: error("expected success: $result")
        assertEquals(2, capturedPage)
        assertEquals(3, capturedCid)
        assertEquals(20, capturedSize)
        assertEquals(1, page.data.size)
        assertEquals("chapter-article", page.data.first().title)
        assertEquals(false, page.over)
    }

    @Test
    fun `getArticlesByChapter returns Error on unsuccessful response`() = runTest {
        val api = fakeWanApi(onGetArticlesByChapter = { _, _, _ -> WanResponse(code = -1, message = "boom") })

        val result = KnowledgeRepository(api).getArticlesByChapter(chapterId = 1, page = 0)

        assertTrue(result is AppResult.Error)
        assertEquals("boom", (result as AppResult.Error).message)
    }

    @Test
    fun `getNavigationList filters out empty groups`() = runTest {
        val api = fakeWanApi(
            onGetNavigation = {
                WanResponse(
                    code = 0,
                    data = listOf(
                        NavigationDto(cid = 1, name = "empty", articles = emptyList()),
                        NavigationDto(
                            cid = 2,
                            name = "links",
                            articles = listOf(ArticleDto(id = 7, title = "site", link = "https://example.com")),
                        ),
                    ),
                )
            },
        )

        val result = NavigationRepository(api).getNavigationList()

        val groups = (result as? AppResult.Success)?.data ?: error("expected success: $result")
        assertEquals(1, groups.size)
        assertEquals("links", groups.single().name)
        assertEquals("site", groups.single().articles.single().title)
    }

    private fun fakeWanApi(
        onGetSystemTree: suspend () -> WanResponse<List<ChapterDto>> = { error("Unexpected getSystemTree") },
        onGetArticlesByChapter: suspend (Int, Int, Int?) -> WanResponse<PageDto<ArticleDto>> =
            { _, _, _ -> error("Unexpected getArticlesByChapter") },
        onGetNavigation: suspend () -> WanResponse<List<NavigationDto>> = { error("Unexpected getNavigation") },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getSystemTree" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetSystemTree as Function1<kotlin.coroutines.Continuation<WanResponse<List<ChapterDto>>>, Any?>
                invokeSuspend.invoke(continuation)
            }

            "getArticlesByChapter" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetArticlesByChapter as Function4<Int, Int, Int?, kotlin.coroutines.Continuation<WanResponse<PageDto<ArticleDto>>>, Any?>
                invokeSuspend.invoke(args[0] as Int, args[1] as Int, args[2] as Int?, continuation)
            }

            "getNavigation" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<List<NavigationDto>>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetNavigation as Function1<kotlin.coroutines.Continuation<WanResponse<List<NavigationDto>>>, Any?>
                invokeSuspend.invoke(continuation)
            }

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi
}
