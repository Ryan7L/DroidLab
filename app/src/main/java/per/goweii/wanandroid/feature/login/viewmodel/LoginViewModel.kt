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

/** 登录表单页 UI 状态。 */
data class LoginUiState(
    val isSubmitting: Boolean = false,
)

/** 登录表单页一次性事件。 */
sealed interface LoginUiEvent {
    data class Success(val username: String, val password: String) : LoginUiEvent
    data class Error(val message: String) : LoginUiEvent
}

/**
 * 密码登录页 ViewModel：直接对接 [AuthManager.login]，负责防重复提交、状态分发与结果通知。
 */
class LoginViewModel(
    private val authManager: AuthManager,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<LoginUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<LoginUiEvent> = _uiEvents.receiveAsFlow()

    private var submitJob: Job? = null

    fun login(username: String, password: String) {
        if (submitJob?.isActive == true) return
        val trimmedUsername = username.trim()
        submitJob = launchSafely {
            _uiState.update { it.copy(isSubmitting = true) }
            try {
                when (val result = authManager.login(trimmedUsername, password)) {
                    is AppResult.Success -> {
                        _uiEvents.trySend(LoginUiEvent.Success(trimmedUsername, password))
                    }

                    is AppResult.Error -> {
                        _uiEvents.trySend(LoginUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }
}
