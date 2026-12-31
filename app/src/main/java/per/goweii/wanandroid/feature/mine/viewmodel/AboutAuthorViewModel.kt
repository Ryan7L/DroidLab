package per.goweii.wanandroid.feature.mine.viewmodel

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.remote.dto.developer.DeveloperInfoDto
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.ui.base.BaseViewModel

data class AboutAuthorUiState(
    val developerInfo: DeveloperInfoDto? = null,
    val isLoading: Boolean = false,
)

sealed interface AboutAuthorUiEvent {
    data class Error(val message: String) : AboutAuthorUiEvent
}

/**
 * 关于作者页 ViewModel：通过 [DeveloperConfigRepository] 加载开发者信息与赞赏二维码配置。
 */
class AboutAuthorViewModel(
    private val developerConfigRepository: DeveloperConfigRepository,
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(AboutAuthorUiState())
    val uiState: StateFlow<AboutAuthorUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<AboutAuthorUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<AboutAuthorUiEvent> = _uiEvents.receiveAsFlow()
    
    fun loadDeveloperInfo() {
        if (_uiState.value.isLoading || _uiState.value.developerInfo != null) return
        launchSafely {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = developerConfigRepository.getDeveloperInfo()) {
                is AppResult.Success -> {
                    _uiState.value =
                        AboutAuthorUiState(developerInfo = result.data, isLoading = false)
                }
                
                is AppResult.Error -> {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                    _uiEvents.trySend(AboutAuthorUiEvent.Error(result.message))
                }
            }
        }
    }
}
