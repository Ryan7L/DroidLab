package per.goweii.wanandroid.feature.navigation

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.NavigationDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.NavigationRepository
import per.goweii.wanandroid.ui.state.PageViewState
import per.goweii.wanandroid.feature.navigation.viewmodel.NavigationUiEvent
import per.goweii.wanandroid.feature.navigation.viewmodel.NavigationViewModel
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class NavigationViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial load maps groups, filters empty groups, and enters CONTENT`() = runTest {
        var calls = 0
        val api = fakeWanApi {
            calls++
            WanResponse(
                code = 0,
                data = listOf(
                    NavigationDto(
                        cid = 272,
                        name = "常用网站",
                        articles = listOf(
                            ArticleDto(id = 1, title = "Android Developers", link = "https://developer.android.com"),
                            ArticleDto(id = 2, title = "Kotlin", link = "https://kotlinlang.org"),
                        ),
                    ),
                    NavigationDto(cid = 999, name = "空分组", articles = emptyList()),
                ),
            )
        }
        val viewModel = NavigationViewModel(NavigationRepository(api))
        assertEquals(PageViewState.LOADING, viewModel.uiState.value.viewState)

        viewModel.loadInitialIfNeeded()
        // 二次触发 loadInitialIfNeeded 应直接复用已有数据，不重复请求
        viewModel.loadInitialIfNeeded()

        val state = viewModel.uiState.value
        assertEquals(1, calls)
        assertEquals(PageViewState.CONTENT, state.viewState)
        assertEquals(1, state.items.size)
        assertEquals("常用网站", state.items.first().name)
        assertEquals(2, state.items.first().articles.size)
        assertNull(state.errorMessage)
    }

    @Test
    fun `empty response transitions to EMPTY state`() = runTest {
        val api = fakeWanApi { WanResponse(code = 0, data = emptyList()) }
        val viewModel = NavigationViewModel(NavigationRepository(api))

        viewModel.loadInitialIfNeeded()

        val state = viewModel.uiState.value
        assertEquals(PageViewState.EMPTY, state.viewState)
        assertTrue(state.hasLoadedOnce)
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun `error transitions to ERROR, emits event, and retry recovers to CONTENT`() = runTest {
        var fail = true
        val api = fakeWanApi {
            if (fail) throw IOException("network down")
            WanResponse(
                code = 0,
                data = listOf(
                    NavigationDto(
                        cid = 1,
                        name = "工具",
                        articles = listOf(ArticleDto(id = 10, title = "JSON", link = "https://json.org")),
                    ),
                ),
            )
        }
        val viewModel = NavigationViewModel(NavigationRepository(api))

        viewModel.loadInitialIfNeeded()

        assertEquals(PageViewState.ERROR, viewModel.uiState.value.viewState)
        val event = viewModel.uiEvents.first()
        assertTrue(event is NavigationUiEvent.Error)

        fail = false
        viewModel.retry()

        val recovered = viewModel.uiState.value
        assertEquals(PageViewState.CONTENT, recovered.viewState)
        assertEquals(1, recovered.items.size)
        assertNull(recovered.errorMessage)
    }

    @Test
    fun `in-flight retry ignores duplicate concurrent calls`() = runTest {
        var calls = 0
        val gate = CompletableDeferred<WanResponse<List<NavigationDto>>>()
        val api = fakeWanApi {
            calls++
            gate.await()
        }
        val viewModel = NavigationViewModel(NavigationRepository(api))

        viewModel.loadInitialIfNeeded()
        viewModel.retry()
        assertEquals(1, calls)
        assertEquals(PageViewState.LOADING, viewModel.uiState.value.viewState)

        gate.complete(
            WanResponse(
                code = 0,
                data = listOf(
                    NavigationDto(
                        cid = 2,
                        name = "社区",
                        articles = listOf(ArticleDto(id = 20, title = "WanAndroid", link = "https://www.wanandroid.com")),
                    ),
                ),
            ),
        )

        assertEquals(PageViewState.CONTENT, viewModel.uiState.value.viewState)
        assertEquals(1, calls)
    }

    private fun fakeWanApi(
        onGetNavigation: suspend () -> WanResponse<List<NavigationDto>>,
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getNavigation" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<List<NavigationDto>>>
                val invokeSuspend = onGetNavigation as Function1<kotlin.coroutines.Continuation<WanResponse<List<NavigationDto>>>, Any?>
                invokeSuspend.invoke(continuation)
            }

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi
}
