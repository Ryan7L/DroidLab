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
import per.goweii.refactory.auth.AuthManager
import per.goweii.refactory.base.BaseViewModel
import per.goweii.refactory.result.AppResult
import per.goweii.wanandroid.core.util.file.CacheUtils
import per.goweii.wanandroid.data.remote.WanCache

data class SettingUiState(
    val cacheSize: String = "",
    val isLoggedIn: Boolean = false,
    val isBusy: Boolean = false,
)

sealed interface SettingUiEvent {
    data object LogoutSuccess : SettingUiEvent
    data class Error(val message: String) : SettingUiEvent
}

/**
 * 设置页 ViewModel：负责磁盘缓存统计/清理与通过 [AuthManager] 退出登录。
 */
class SettingViewModel(
    private val authManager: AuthManager,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val cacheSizeProvider: () -> String = { CacheUtils.getTotalCacheSize() },
    private val cacheClearAction: () -> Unit = {
        CacheUtils.clearAllCache()
        runCatching { WanCache.getInstance().openDiskLruCache() }
    },
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(
        SettingUiState(isLoggedIn = authManager.isLoggedIn)
    )
    val uiState: StateFlow<SettingUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<SettingUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<SettingUiEvent> = _uiEvents.receiveAsFlow()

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
        if (_uiState.value.isBusy) return
        launchSafely {
            _uiState.update { it.copy(isBusy = true) }
            try {
                when (val result = authManager.logout()) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isLoggedIn = false) }
                        _uiEvents.trySend(SettingUiEvent.LogoutSuccess)
                    }

                    is AppResult.Error -> {
                        _uiEvents.trySend(SettingUiEvent.Error(result.message))
                    }
                }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }
}
