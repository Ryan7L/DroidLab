package per.goweii.wanandroid.feature.main.viewmodel

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.ui.base.BaseViewModel

data class ShareArticleUiState(
    val isSubmitting: Boolean = false,
)

sealed interface ShareArticleUiEvent {
    data object ShareSuccess : ShareArticleUiEvent
    data class ShareFailed(val message: String) : ShareArticleUiEvent
}

/**
 * 分享文章到广场页 ViewModel（调用 [ArticleRepository.shareArticle]，成功后自动广播 [per.goweii.wanandroid.core.event.AppEvent.ArticleShared]）。
 */
class ShareArticleViewModel(
    private val articleRepository: ArticleRepository,
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(ShareArticleUiState())
    val uiState: StateFlow<ShareArticleUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<ShareArticleUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<ShareArticleUiEvent> = _uiEvents.receiveAsFlow()
    
    fun shareArticle(title: String, link: String) {
        if (_uiState.value.isSubmitting) return
        launchSafely {
            _uiState.value = ShareArticleUiState(isSubmitting = true)
            try {
                when (val result = articleRepository.shareArticle(title, link)) {
                    is AppResult.Success -> _uiEvents.trySend(ShareArticleUiEvent.ShareSuccess)
                    is AppResult.Error -> _uiEvents.trySend(ShareArticleUiEvent.ShareFailed(result.message))
                }
            } finally {
                _uiState.value = ShareArticleUiState(isSubmitting = false)
            }
        }
    }
}
