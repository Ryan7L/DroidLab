package per.goweii.wanandroid.feature.question

import androidx.lifecycle.viewModelScope
import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.data.remote.ApiManager
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.ui.adapter.ArticleDiffCallback
import per.goweii.wanandroid.feature.question.viewmodel.PageViewState
import per.goweii.wanandroid.feature.question.viewmodel.QuestionUiEvent
import per.goweii.wanandroid.feature.question.viewmodel.QuestionViewModel

class QuestionViewModelTest {
    private class TestApi : WanApi by ApiManager.wanApi {
        val pages = mutableListOf<Int>()
        var fail = false
        var empty = false
        var holdPage: Int? = null
        var writes = 0
        val response = CompletableDeferred<WanResponse<Unit>>()

        override suspend fun getWendaList(page: Int, pageSize: Int?): WanResponse<PageDto<ArticleDto>> {
            pages += page
            if (holdPage == page) awaitCancellation()
            if (fail) return WanResponse(code = -1, message = "offline")
            val rows = if (empty) emptyList() else listOf(ArticleDto(id = page, title = "Question $page"))
            return WanResponse(PageDto(curPage = page, datas = rows, over = empty || page >= 2), code = 0)
        }

        override suspend fun collectArticle(articleId: Int): WanResponse<Unit> {
            writes++
            return response.await()
        }

        override suspend fun uncollectArticle(articleId: Int) = WanResponse<Unit>(code = 0)
    }

    @Test
    fun initialErrorsRefreshRetryAndCancellation() = runBlocking(Dispatchers.Main.immediate) {
        val api = TestApi()
        val vm = QuestionViewModel(ArticleRepository(api))
        try {
            api.fail = true
            vm.loadInitialIfNeeded()
            yield()
            assertEquals("offline", vm.uiState.value.initialError)
            assertEquals(PageViewState.ERROR, vm.uiState.value.viewState)
            // Channel 在尚无收集者时也应缓冲一次性错误事件
            assertEquals(QuestionUiEvent.Error("offline"), vm.uiEvents.first())

            api.fail = false
            api.empty = true
            vm.refreshForPageRequest()
            assertTrue(vm.uiState.value.items.isEmpty())
            assertEquals(PageViewState.EMPTY, vm.uiState.value.viewState)

            api.empty = false
            vm.refreshForPageRequest()
            assertEquals(PageViewState.CONTENT, vm.uiState.value.viewState)
            vm.loadInitialIfNeeded()

            api.fail = true
            vm.loadMoreForPageRequest()
            assertEquals(listOf(1), vm.uiState.value.items.map { it.id })

            // 加载更多进行中被取消后，仍可正常再次发起加载
            api.fail = false
            api.holdPage = 2
            val load = launch { vm.loadMoreForPageRequest() }
            yield()
            load.cancelAndJoin()

            // 加载更多进行中触发下拉刷新应主动打断旧分页并立即完成刷新
            val heldLoadMore = launch { vm.loadMoreForPageRequest() }
            yield()
            val refreshResult = vm.refreshForPageRequest()
            assertTrue(refreshResult is PageResult.Success)
            assertTrue(heldLoadMore.isCancelled)

            api.holdPage = null
            vm.loadMoreForPageRequest()
            assertEquals(PageResult.Cancelled, vm.loadMoreForPageRequest())
            assertEquals(listOf(1, 1, 1, 2, 2, 2, 1, 2), api.pages)
            assertEquals(listOf(1, 2), vm.uiState.value.items.map { it.id })
            assertFalse(vm.uiState.value.hasMore)
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun collectRollbackAndLegacyEvents() = runBlocking(Dispatchers.Main.immediate) {
        val api = TestApi()
        val vm = QuestionViewModel(ArticleRepository(api))
        try {
            vm.refreshForPageRequest()
            val article = vm.uiState.value.items.single()
            vm.toggleCollect(article, true)
            vm.toggleCollect(article, true)
            yield()
            assertEquals(1, api.writes)
            assertEquals(true, vm.uiState.value.collecting[1])
            api.response.complete(WanResponse(code = -1, message = "failed"))
            yield()
            assertTrue(vm.uiState.value.collecting.isEmpty())
            assertFalse(vm.uiState.value.items.single().isCollect)
            assertEquals(QuestionUiEvent.Error("failed", 1), vm.uiEvents.first())

            AppEventBus.tryPost(AppEvent.ArticleCollectChanged(1L, collected = true))
            yield()
            val changed = vm.uiState.value.items.single()
            assertTrue(changed.isCollect)
            assertNotNull(ArticleDiffCallback.getChangePayload(article, changed))
            assertEquals(null, ArticleDiffCallback.getChangePayload(article, changed.copy(title = "new")))
            AppEventBus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = false))
            yield()
            assertFalse(vm.uiState.value.items.single().isCollect)
            AppEventBus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = true))
            yield()
            assertEquals(listOf(1, 1), api.pages)
        } finally {
            vm.viewModelScope.cancel()
        }
    }
}
