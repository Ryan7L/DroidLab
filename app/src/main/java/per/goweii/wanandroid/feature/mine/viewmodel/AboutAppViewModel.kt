package per.goweii.wanandroid.feature.mine.viewmodel

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.ui.base.BaseViewModel

enum class UpdateCheckTrigger {
    REFRESH,
    NOTICE,
    SHARE,
}

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Latest : UpdateStatus
    data object Failed : UpdateStatus
    data class StableAvailable(val version: AppVersionDto) : UpdateStatus
    data class BetaAvailable(val version: AppVersionDto) : UpdateStatus
}

data class AboutAppUiState(
    val updateStatus: UpdateStatus = UpdateStatus.Idle,
    val isChecking: Boolean = false,
)

sealed interface AboutAppUiEvent {
    data class ShowUpdateDialog(val version: AppVersionDto, val isBeta: Boolean) : AboutAppUiEvent
    data class ShowShareDialog(val version: AppVersionDto) : AboutAppUiEvent
    data object ShowLatestToast : AboutAppUiEvent
    data class Error(val message: String) : AboutAppUiEvent
}

/**
 * 关于页面 ViewModel：通过 [DeveloperConfigRepository] 检查正式版/内测版更新并分发弹窗/二维码分享事件。
 */
class AboutAppViewModel(
    private val developerConfigRepository: DeveloperConfigRepository,
    private val isNewerVersion: (versionCode: Int, versionName: String) -> Boolean,
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(AboutAppUiState())
    val uiState: StateFlow<AboutAppUiState> = _uiState.asStateFlow()
    
    private val _uiEvents = Channel<AboutAppUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<AboutAppUiEvent> = _uiEvents.receiveAsFlow()
    
    fun checkUpdate(trigger: UpdateCheckTrigger) {
        if (_uiState.value.isChecking) return
        launchSafely {
            _uiState.update { it.copy(isChecking = true) }
            try {
                when (val stableResult = developerConfigRepository.getAppVersion()) {
                    is AppResult.Success -> {
                        val stable = stableResult.data
                        val hasStableUpdate = isNewerVersion(stable.versionCode, stable.versionName)
                        if (hasStableUpdate) {
                            _uiState.update {
                                it.copy(
                                    updateStatus = UpdateStatus.StableAvailable(
                                        stable
                                    )
                                )
                            }
                            when (trigger) {
                                UpdateCheckTrigger.REFRESH -> Unit
                                UpdateCheckTrigger.NOTICE -> _uiEvents.trySend(
                                    AboutAppUiEvent.ShowUpdateDialog(stable, isBeta = false)
                                )
                                
                                UpdateCheckTrigger.SHARE -> _uiEvents.trySend(
                                    AboutAppUiEvent.ShowShareDialog(stable)
                                )
                            }
                        } else if (trigger == UpdateCheckTrigger.SHARE) {
                            _uiEvents.trySend(AboutAppUiEvent.ShowShareDialog(stable))
                        } else {
                            checkBetaUpdate(trigger)
                        }
                    }
                    
                    is AppResult.Error -> onCheckFailed(trigger, stableResult)
                }
            } finally {
                _uiState.update { it.copy(isChecking = false) }
            }
        }
    }
    
    private suspend fun checkBetaUpdate(trigger: UpdateCheckTrigger) {
        when (val betaResult = developerConfigRepository.getBetaAppVersion()) {
            is AppResult.Success -> {
                val beta = betaResult.data
                if (isNewerVersion(beta.versionCode, beta.versionName)) {
                    _uiState.update { it.copy(updateStatus = UpdateStatus.BetaAvailable(beta)) }
                    if (trigger == UpdateCheckTrigger.NOTICE) {
                        _uiEvents.trySend(AboutAppUiEvent.ShowUpdateDialog(beta, isBeta = true))
                    }
                } else {
                    _uiState.update { it.copy(updateStatus = UpdateStatus.Latest) }
                    if (trigger == UpdateCheckTrigger.NOTICE) {
                        _uiEvents.trySend(AboutAppUiEvent.ShowLatestToast)
                    }
                }
            }
            
            is AppResult.Error -> onCheckFailed(trigger, betaResult)
        }
    }
    
    private fun onCheckFailed(trigger: UpdateCheckTrigger, error: AppResult.Error) {
        if (trigger != UpdateCheckTrigger.SHARE) {
            _uiState.update { it.copy(updateStatus = UpdateStatus.Failed) }
        }
        if (trigger != UpdateCheckTrigger.REFRESH) {
            _uiEvents.trySend(AboutAppUiEvent.Error(error.message))
        }
    }
}
