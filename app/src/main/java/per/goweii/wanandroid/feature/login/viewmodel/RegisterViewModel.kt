package per.goweii.wanandroid.feature.login.viewmodel

import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.core.result.AppResult

/** 注册表单页 UI 状态。 */
data class RegisterUiState(
    val isSubmitting: Boolean = false,
)

/** 注册表单页一次性事件。 */
sealed interface RegisterUiEvent {
    data class Success(val username: String, val password: String) : RegisterUiEvent
    data class Error(val message: String) : RegisterUiEvent
}

/**
 * 账号注册页 ViewModel：直接对接 [AuthManager.register]，负责参数校验、防重复提交与结果通知。
 */
class RegisterViewModel(
    private val authManager: AuthManager,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<RegisterUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<RegisterUiEvent> = _uiEvents.receiveAsFlow()

    private var submitJob: Job? = null

    fun register(username: String, password: String, repassword: String) {
        if (submitJob?.isActive == true) return
        val trimmedUsername = username.trim()
        submitJob = launchSafely {
            _uiState.update { it.copy(isSubmitting = true) }
            try {
                when (val result = authManager.register(trimmedUsername, password, repassword)) {
                    is AppResult.Success -> {
                        _uiEvents.trySend(RegisterUiEvent.Success(trimmedUsername, password))
                    }

                    is AppResult.Error -> {
                        _uiEvents.trySend(RegisterUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }
}
