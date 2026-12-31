package per.goweii.wanandroid.feature.mine.viewmodel

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.auth.AuthState
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.util.file.CacheUtils
import per.goweii.wanandroid.ui.base.BaseViewModel

data class SettingUiState(
    val cacheSize: String = "",
    val isLoggedIn: Boolean = false,
    val isBusy: Boolean = false,
)

sealed interface SettingUiEvent {
    data object LogoutSuccess : SettingUiEvent
    data object LogoutLocalOnly : SettingUiEvent
}

/**
 * 设置页 ViewModel：负责磁盘缓存统计/清理与通过 [AuthManager] 退出登录。
 */
class SettingViewModel(
    private val authManager: AuthManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val cacheSizeProvider: () -> String = { CacheUtils.getTotalCacheSize() },
    private val cacheClearAction: suspend () -> Unit = {
        CacheUtils.clearAllCache()
    },
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(
        SettingUiState(isLoggedIn = authManager.isLoggedIn)
    )
    val uiState: StateFlow<SettingUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<SettingUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<SettingUiEvent> = _uiEvents.receiveAsFlow()
    
    init {
        launchSafely {
            authManager.authState.collect { auth ->
                _uiState.update { it.copy(isLoggedIn = auth is AuthState.LoggedIn) }
            }
        }
    }
    
    fun loadCacheSize() {
        launchSafely {
            val size = withContext(ioDispatcher) { cacheSizeProvider() }
            _uiState.update { it.copy(cacheSize = size) }
        }
    }
    
    fun clearCache() {
        if (_uiState.value.isBusy) return
        launchSafely {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val size = withContext(ioDispatcher) {
                    cacheClearAction()
                    cacheSizeProvider()
                }
                _uiState.update { it.copy(cacheSize = size) }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }
    
    fun logout() {
        if (_uiState.value.isBusy || !authManager.isLoggedIn) return
        launchSafely {
            _uiState.update { it.copy(isBusy = true) }
            try {
                // AuthManager 在 finally 中清理本地会话，远端业务错误不应让页面保持已登录。
                val result = authManager.logout()
                if (authManager.isLoggedIn) return@launchSafely
                _uiState.update { it.copy(isLoggedIn = false) }
                _uiEvents.trySend(
                    if (result is AppResult.Error) SettingUiEvent.LogoutLocalOnly else SettingUiEvent.LogoutSuccess,
                )
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }
}
