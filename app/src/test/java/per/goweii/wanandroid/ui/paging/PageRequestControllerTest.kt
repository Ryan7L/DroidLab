package per.goweii.wanandroid.ui.paging

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.ui.viewmodel.applyCollectChanges
import per.goweii.wanandroid.ui.viewmodel.clearArticleCollectFlags
import per.goweii.wanandroid.ui.viewmodel.updateArticleCollectState

@OptIn(ExperimentalCoroutinesApi::class)
class PageRequestControllerTest {

    @Test
    fun `rejects duplicate append and lets refresh cancel in-flight append`() = runTest {
        val pager = PageRequestController(firstPage = 1)
        val appendGate = CompletableDeferred<AppResult<Pair<Int, List<Int>>>>()
        val refreshGate = CompletableDeferred<AppResult<Pair<Int, List<Int>>>>()
        val committed = mutableListOf<List<Int>>()
        var appendCalls = 0

        // Prime first page so nextPage = 2
        val initial = pager.execute(
            append = false,
            canAppend = { true },
            fetch = { AppResult.Success(1 to listOf(1, 2)) },
            nextPageOf = { it.first + 1 },
            hasMoreOf = { true },
            onSuccess = { data, _ -> committed += data.second },
            onError = { error("unexpected") },
        )
        assertEquals(PageResult.Success(hasMore = true), initial)
        assertEquals(2, pager.currentNextPage)

        val appendDeferred = async(UnconfinedTestDispatcher(testScheduler)) {
            pager.execute(
                append = true,
                canAppend = { true },
                fetch = {
                    appendCalls++
                    appendGate.await()
                },
                nextPageOf = { it.first + 1 },
                hasMoreOf = { true },
                onSuccess = { data, _ -> committed += data.second },
                onError = { error("unexpected") },
            )
        }

        // Duplicate append while in flight is cancelled immediately
        val duplicate = pager.execute(
            append = true,
            canAppend = { true },
            fetch = {
                appendCalls++
                AppResult.Success(2 to listOf(99))
            },
            nextPageOf = { it.first + 1 },
            hasMoreOf = { true },
            onSuccess = { data, _ -> committed += data.second },
            onError = { error("unexpected") },
        )
        assertEquals(PageResult.Cancelled, duplicate)
        assertEquals(1, appendCalls)

        // Refresh cancels in-flight append and takes ownership
        val refreshDeferred = async(UnconfinedTestDispatcher(testScheduler)) {
            pager.execute(
                append = false,
                canAppend = { true },
                fetch = { refreshGate.await() },
                nextPageOf = { it.first + 1 },
                hasMoreOf = { false },
                onSuccess = { data, _ -> committed += data.second },
                onError = { error("unexpected") },
            )
        }

        // Completing stale append must neither commit nor clear the new refresh
        appendGate.complete(AppResult.Success(2 to listOf(3, 4)))
        assertTrue(pager.isLoading)

        refreshGate.complete(AppResult.Success(1 to listOf(10)))
        assertEquals(PageResult.Success(hasMore = false), refreshDeferred.await())
        try {
            appendDeferred.await()
        } catch (_: CancellationException) {
            // Expected because refresh cancelled the in-flight append job
        }

        assertFalse(pager.isLoading)
        assertEquals(listOf(listOf(1, 2), listOf(10)), committed)
        assertEquals(2, pager.currentNextPage)
    }

    @Test
    fun `preserves cursor on refresh failure and skips stale commit when shouldCommit is false`() = runTest {
        val pager = PageRequestController(firstPage = 0)
        pager.execute(
            append = false,
            canAppend = { true },
            fetch = { AppResult.Success(1) },
            nextPageOf = { it },
            hasMoreOf = { true },
            onSuccess = { _, _ -> },
            onError = { error("unexpected") },
        )
        assertEquals(1, pager.currentNextPage)

        val failed = pager.execute<Int>(
            append = false,
            canAppend = { true },
            fetch = { AppResult.Error("network down") },
            nextPageOf = { it },
            hasMoreOf = { true },
            onSuccess = { _, _ -> error("unexpected") },
            onError = { },
        )
        assertTrue(failed is PageResult.Failure)
        assertEquals(1, pager.currentNextPage)

        var committed = false
        val stale = pager.execute(
            append = true,
            canAppend = { true },
            fetch = { AppResult.Success(2) },
            shouldCommit = { false },
            nextPageOf = { it },
            hasMoreOf = { true },
            onSuccess = { _, _ -> committed = true },
            onError = { error("unexpected") },
        )
        assertEquals(PageResult.Cancelled, stale)
        assertFalse(committed)
        assertEquals(1, pager.currentNextPage)
    }

    @Test
    fun `article collection pure helpers preserve references on no-op and update duplicate IDs`() {
        val a1 = sampleArticle(id = 1, isCollect = false)
        val a2 = sampleArticle(id = 2, isCollect = true)
        val dupA1 = sampleArticle(id = 1, isCollect = false, isTop = true)
        val list = listOf(a1, a2, dupA1)

        assertSame(list, applyCollectChanges(list, emptyMap()))
        assertSame(list, applyCollectChanges(list, mapOf(2 to true)))

        val applied = applyCollectChanges(list, mapOf(1 to true))
        assertEquals(listOf(true, true, true), applied.map { it.isCollect })

        assertSame(applied, updateArticleCollectState(applied, articleId = 1, collected = true))
        val uncollected = updateArticleCollectState(applied, articleId = 1, collected = false)
        assertEquals(listOf(false, true, false), uncollected.map { it.isCollect })

        val cleared = clearArticleCollectFlags(uncollected)
        assertEquals(listOf(false, false, false), cleared.map { it.isCollect })
        assertSame(cleared, clearArticleCollectFlags(cleared))
    }

    private fun sampleArticle(
        id: Int,
        isCollect: Boolean,
        isTop: Boolean = false,
    ): ArticleModel = ArticleModel(
        id = id,
        title = "Title-$id",
        url = "https://wanandroid.com/$id",
        isCollect = isCollect,
        isTop = isTop,
    )
}
