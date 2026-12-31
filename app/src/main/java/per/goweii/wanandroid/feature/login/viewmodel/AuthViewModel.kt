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
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.ui.base.BaseViewModel

/** 登录 / 注册单页模式枚举。 */
enum class AuthMode {
    LOGIN,
    REGISTER,
}

/** 登录 / 注册单页统一 UI 状态。 */
data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val isSubmitting: Boolean = false,
    val canUseBiometric: Boolean = false,
    val biometricBoundUsername: String? = null,
) {
    val isRegisterMode: Boolean
        get() = mode == AuthMode.REGISTER
}

/** 登录 / 注册单页一次性事件。 */
sealed interface AuthUiEvent {
    data class PasswordAuthSuccess(val username: String, val password: String) : AuthUiEvent
    data class Error(val message: String) : AuthUiEvent
}

/**
 * 账号登录 / 注册单页统一 ViewModel：
 * 合并原 `LoginViewModel`、`RegisterViewModel` 与 `AuthHostViewModel`，
 * 统一管理模式状态（配置变更自动保留）、单任务防并发提交、快捷生物识别可用态与结果事件。
 */
class AuthViewModel(
    private val authManager: AuthManager,
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(resolveInitialState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<AuthUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<AuthUiEvent> = _uiEvents.receiveAsFlow()
    
    private var submitJob: Job? = null
    
    fun switchMode(mode: AuthMode) {
        if (_uiState.value.mode == mode) return
        _uiState.update { it.copy(mode = mode) }
    }
    
    fun refreshBiometricState() {
        val canUse = runCatching { authManager.canUseBiometricLogin() }.getOrDefault(false)
        val boundUser = if (canUse) {
            authManager.biometricBoundUsername?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        _uiState.update {
            it.copy(
                canUseBiometric = canUse,
                biometricBoundUsername = boundUser,
            )
        }
    }
    
    fun login(username: String, password: String) {
        submitCredentials(username, password) { trimmed ->
            authManager.login(trimmed, password)
        }
    }
    
    fun register(username: String, password: String, repassword: String) {
        submitCredentials(username, password) { trimmed ->
            authManager.register(trimmed, password, repassword)
        }
    }
    
    private fun submitCredentials(
        username: String,
        password: String,
        action: suspend (trimmedUsername: String) -> AppResult<*>,
    ) {
        if (submitJob?.isActive == true) return
        val trimmedUsername = username.trim()
        submitJob = launchSafely {
            _uiState.update { it.copy(isSubmitting = true) }
            try {
                when (val result = action(trimmedUsername)) {
                    is AppResult.Success -> {
                        _uiEvents.trySend(
                            AuthUiEvent.PasswordAuthSuccess(
                                trimmedUsername,
                                password
                            )
                        )
                    }
                    
                    is AppResult.Error -> {
                        _uiEvents.trySend(AuthUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }
    
    private fun resolveInitialState(): AuthUiState {
        val canUse = runCatching { authManager.canUseBiometricLogin() }.getOrDefault(false)
        val boundUser = if (canUse) {
            authManager.biometricBoundUsername?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        return AuthUiState(
            canUseBiometric = canUse,
            biometricBoundUsername = boundUser,
        )
    }
}
