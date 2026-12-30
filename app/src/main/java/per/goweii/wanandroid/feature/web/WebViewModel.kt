package per.goweii.wanandroid.feature.web

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.web.policy.UrlIdentity
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.web.state.ArticleActionDelegate

/**
 * 原网页浏览页 ViewModel：
 * - 显式跟踪 [NavigationSource]，用户通过地址栏/链接/历史切页时立即终止初始文章重定向追踪，
 *   避免初始页尚未加载完成时输入其他网址被误绑定为原文章 ID；
 * - 将用户地址栏输入的 `pendingUrl` 与当前实际页面 `currentUrl` 严格分离，被拦截时保留原页面身份；
 * - 复用 [UrlIdentity] 统一比较逻辑 URL，以 `currentUrlFlow` 驱动收藏与稍后读响应式订阅。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WebViewModel(
    private val articleActions: ArticleActionDelegate,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WebUiState())
    val uiState: StateFlow<WebUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<WebUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<WebUiEvent> = _uiEvents.receiveAsFlow()

    private val currentUrlFlow = MutableStateFlow("")
    private var initialIdentity: WebPageIdentity = WebPageIdentity()
    private var initialTitle: String = ""
    private var initialCollected: Boolean = false
    private var initialResolvedAliasUrl: String? = null
    private var hasCompletedInitialNavigation: Boolean = false
    private var activeNavigationSource: NavigationSource = NavigationSource.INITIAL
    private var pendingNavigationSource: NavigationSource? = null
    private var initialized: Boolean = false

    fun initialize(
        url: String,
        title: String,
        articleId: Int,
        collectId: Int,
        collected: Boolean,
    ) {
        if (initialized) return
        initialized = true

        val normalizedUrl = url.trim()
        initialTitle = title.trim()
        initialCollected = collected
        initialIdentity = WebPageIdentity(
            requestedUrl = normalizedUrl,
            currentUrl = normalizedUrl,
            articleId = articleId,
            collectId = collectId,
        )
        activeNavigationSource = NavigationSource.INITIAL

        _uiState.update {
            it.copy(
                currentUrl = normalizedUrl,
                currentTitle = initialTitle,
                collected = collected,
            )
        }
        articleActions.seedCollect(
            articleId = articleId,
            collectId = collectId,
            url = normalizedUrl,
            collected = collected,
        )
        currentUrlFlow.value = normalizedUrl

        viewModelScope.launch {
            currentUrlFlow
                .flatMapLatest { activeUrl ->
                    if (activeUrl.isBlank()) {
                        flowOf(false)
                    } else {
                        val identity = resolveIdentity(activeUrl)
                        val seedCollected = if (isInitialArticleUrl(activeUrl)) initialCollected else false
                        articleActions.observeCollected(
                            articleId = identity.articleId,
                            url = identity.currentUrl,
                            initialCollected = seedCollected,
                        )
                    }
                }
                .collect { isCollected ->
                    _uiState.update { it.copy(collected = isCollected) }
                }
        }

        viewModelScope.launch {
            articleActions.observeReadLater(currentUrlFlow).collect { isReadLater ->
                _uiState.update { it.copy(readLater = isReadLater) }
            }
        }
    }

    /** 仅记录地址栏待导航地址与来源，不提前修改 `currentUrl`，等待放行开始导航后再切换身份。 */
    fun onAddressSubmitted(url: String) {
        val normalized = url.trim()
        if (normalized.isEmpty()) return
        pendingNavigationSource = NavigationSource.ADDRESS_BAR
        _uiState.update { it.copy(pendingUrl = normalized) }
    }

    /** 标记用户通过页面链接/历史前进后退/刷新主动触发导航，避免后续完成回调误认作初始重定向。 */
    fun onUserNavigationRequested(source: NavigationSource) {
        if (source != NavigationSource.INITIAL) {
            pendingNavigationSource = source
        }
    }

    /** 导航被策略拦截时清空待导航地址与加载态，保留当前页面身份与标题不变。 */
    fun onNavigationBlocked(blockedUrl: String) {
        pendingNavigationSource = null
        _uiState.update {
            it.copy(
                pendingUrl = null,
                isLoading = false,
                loadProgress = 0,
            )
        }
    }

    fun onPageStarted(url: String) {
        val normalized = url.trim()
        if (normalized.isEmpty()) return

        val previousUrl = _uiState.value.currentUrl
        val pendingUrl = _uiState.value.pendingUrl
        val pendingSource = pendingNavigationSource

        val startedSource = when {
            pendingSource != null -> pendingSource
            pendingUrl != null -> NavigationSource.ADDRESS_BAR
            !hasCompletedInitialNavigation && activeNavigationSource == NavigationSource.INITIAL ->
                NavigationSource.INITIAL

            UrlIdentity.isSameLogicalUrl(previousUrl, normalized) -> activeNavigationSource
            else -> NavigationSource.USER_LINK
        }
        activeNavigationSource = startedSource
        pendingNavigationSource = null

        if (startedSource == NavigationSource.INITIAL) {
            if (initialIdentity.requestedUrl.isNotEmpty()) {
                initialResolvedAliasUrl = normalized
            }
        } else {
            // 一旦用户主动切到其他来源的导航，立即终止初始文章的重定向身份追踪。
            hasCompletedInitialNavigation = true
        }

        val isSamePage = UrlIdentity.isSameLogicalUrl(previousUrl, normalized)
        val nextTitle = if (isSamePage) {
            _uiState.value.currentTitle
        } else {
            // 跳转到新页面时清理上一页标题，避免把 A 页标题写入 B 页阅读历史。
            ""
        }

        currentUrlFlow.value = normalized
        _uiState.update {
            it.copy(
                currentUrl = normalized,
                currentTitle = nextTitle,
                pendingUrl = null,
                isLoading = true,
                loadProgress = 12,
                errorState = null,
            )
        }
        viewModelScope.launch {
            articleActions.recordReadHistory(normalized, nextTitle)
        }
    }

    fun onPageFinished(url: String, resolvedTitle: String?) {
        val normalized = url.trim().ifEmpty { _uiState.value.currentUrl }
        val currentUrl = _uiState.value.currentUrl
        // 丢弃旧页面晚于新页面到达的 onPageFinished 回调，防止旧 URL 覆盖当前页状态。
        if (currentUrl.isNotEmpty() && normalized.isNotEmpty() &&
            activeNavigationSource != NavigationSource.INITIAL &&
            !UrlIdentity.isSameLogicalUrl(currentUrl, normalized) &&
            isInitialArticleUrl(normalized)
        ) {
            return
        }

        if (!hasCompletedInitialNavigation &&
            activeNavigationSource == NavigationSource.INITIAL &&
            initialIdentity.requestedUrl.isNotEmpty()
        ) {
            initialResolvedAliasUrl = normalized
            hasCompletedInitialNavigation = true
        }

        val cleanTitle = resolvedTitle?.trim().orEmpty()
        if (normalized.isNotEmpty()) {
            currentUrlFlow.value = normalized
        }
        _uiState.update {
            it.copy(
                currentUrl = normalized,
                currentTitle = cleanTitle.ifEmpty { it.currentTitle },
                pendingUrl = null,
                isLoading = false,
                loadProgress = 100,
            )
        }
        if (cleanTitle.isNotEmpty()) {
            viewModelScope.launch {
                articleActions.updateReadHistoryTitle(normalized, cleanTitle)
            }
        }
    }

    fun onProgressChanged(progress: Int) {
        _uiState.update {
            it.copy(
                isLoading = progress in 1..99,
                loadProgress = progress.coerceIn(0, 100),
            )
        }
    }

    fun onHistoryChanged(canGoBack: Boolean, canGoForward: Boolean) {
        _uiState.update {
            it.copy(
                canGoBack = canGoBack,
                canGoForward = canGoForward,
            )
        }
    }

    fun onTitleChanged(title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        _uiState.update { it.copy(currentTitle = cleanTitle) }
        val url = _uiState.value.currentUrl
        viewModelScope.launch {
            articleActions.updateReadHistoryTitle(url, cleanTitle)
        }
    }

    fun onLoadInterrupted() {
        pendingNavigationSource = null
        _uiState.update {
            it.copy(
                pendingUrl = null,
                isLoading = false,
                loadProgress = 0,
            )
        }
    }

    fun onPageLoadError(description: String, url: String) {
        pendingNavigationSource = null
        val targetUrl = url.trim().ifBlank { _uiState.value.currentUrl }
        _uiState.update {
            it.copy(
                pendingUrl = null,
                isLoading = false,
                loadProgress = 0,
                errorState = WebPageErrorState(
                    statusCode = null,
                    description = description.trim(),
                    url = targetUrl,
                ),
            )
        }
    }

    fun onHttpError(statusCode: Int, reasonPhrase: String, url: String) {
        pendingNavigationSource = null
        val targetUrl = url.trim().ifBlank { _uiState.value.currentUrl }
        _uiState.update {
            it.copy(
                pendingUrl = null,
                isLoading = false,
                loadProgress = 0,
                errorState = WebPageErrorState(
                    statusCode = statusCode,
                    description = reasonPhrase.trim(),
                    url = targetUrl,
                ),
            )
        }
    }

    fun toggleCollectCurrentPage() {
        if (_uiState.value.collected) {
            uncollectCurrentPage()
        } else {
            collectCurrentPage()
        }
    }

    fun collectCurrentPage() {
        val snapshot = _uiState.value
        if (snapshot.isCollectInFlight || snapshot.collected) return
        val url = snapshot.currentUrl.ifBlank { initialIdentity.requestedUrl }
        val title = snapshot.currentTitle.ifBlank {
            if (isInitialArticleUrl(url)) initialTitle.ifBlank { url } else url
        }
        val identity = resolveIdentity(url)
        _uiState.update { it.copy(isCollectInFlight = true) }
        viewModelScope.launch {
            val result = articleActions.collect(
                articleId = identity.articleId,
                title = title,
                url = identity.currentUrl,
            )
            _uiState.update { it.copy(isCollectInFlight = false) }
            if (result is AppResult.Error) {
                _uiEvents.trySend(WebUiEvent.ShowMessage(result.message))
            }
        }
    }

    fun uncollectCurrentPage() {
        val snapshot = _uiState.value
        if (snapshot.isCollectInFlight || !snapshot.collected) return
        val url = snapshot.currentUrl.ifBlank { initialIdentity.requestedUrl }
        val identity = resolveIdentity(url)
        _uiState.update { it.copy(isCollectInFlight = true) }
        viewModelScope.launch {
            val result = articleActions.uncollect(
                articleId = identity.articleId,
                collectId = identity.collectId,
                url = identity.currentUrl,
            )
            _uiState.update { it.copy(isCollectInFlight = false) }
            if (result is AppResult.Error) {
                _uiEvents.trySend(WebUiEvent.ShowMessage(result.message))
            }
        }
    }

    fun toggleReadLaterCurrentPage() {
        val snapshot = _uiState.value
        val url = snapshot.currentUrl.ifBlank { initialIdentity.requestedUrl }
        val title = snapshot.currentTitle.ifBlank {
            if (isInitialArticleUrl(url)) initialTitle.ifBlank { url } else url
        }
        viewModelScope.launch {
            when (
                val result = articleActions.toggleReadLater(
                    currentlyReadLater = snapshot.readLater,
                    title = title,
                    url = url,
                )
            ) {
                is AppResult.Success -> {
                    val resId = if (result.data) {
                        R.string.reader_action_read_later
                    } else {
                        R.string.reader_action_read_later_remove
                    }
                    _uiEvents.trySend(WebUiEvent.ShowMessageRes(resId))
                }

                is AppResult.Error -> {
                    _uiEvents.trySend(WebUiEvent.ShowMessage(result.message))
                }
            }
        }
    }

    fun resolveIdentity(url: String): WebPageIdentity {
        val cleanUrl = url.trim()
        return if (isInitialArticleUrl(cleanUrl)) {
            initialIdentity.copy(currentUrl = cleanUrl)
        } else {
            WebPageIdentity(
                requestedUrl = cleanUrl,
                currentUrl = cleanUrl,
                articleId = -1,
                collectId = -1,
            )
        }
    }

    private fun isInitialArticleUrl(url: String): Boolean {
        val initial = initialIdentity.requestedUrl
        if (initial.isEmpty()) return false
        if (UrlIdentity.isSameLogicalUrl(url, initial)) return true
        val alias = initialResolvedAliasUrl ?: return false
        return UrlIdentity.isSameLogicalUrl(url, alias)
    }

    companion object {
        internal fun isSameLogicalUrl(first: String, second: String): Boolean =
            UrlIdentity.isSameLogicalUrl(first, second)

        fun factory(articleActions: ArticleActionDelegate): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    WebViewModel(articleActions) as T
            }
    }
}
