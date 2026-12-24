package per.goweii.wanandroid.feature.mine.viewmodel

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.core.result.AppResult

enum class UpdateCheckTrigger {
    REFRESH,
    NOTICE,
    SHARE,
}

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Latest : UpdateStatus
    data class StableAvailable(val version: AppVersionDto) : UpdateStatus
    data class BetaAvailable(val version: AppVersionDto) : UpdateStatus
}

data class AboutUiState(
    val updateStatus: UpdateStatus = UpdateStatus.Idle,
    val isChecking: Boolean = false,
)

sealed interface AboutUiEvent {
    data class ShowUpdateDialog(val version: AppVersionDto, val isBeta: Boolean) : AboutUiEvent
    data class ShowShareDialog(val version: AppVersionDto) : AboutUiEvent
    data object ShowLatestToast : AboutUiEvent
}

/**
 * 关于页面 ViewModel：通过 [DeveloperConfigRepository] 检查正式版/内测版更新并分发弹窗/二维码分享事件。
 */
class AboutViewModel(
    private val developerConfigRepository: DeveloperConfigRepository,
    private val isNewerVersion: (versionCode: Int, versionName: String) -> Boolean,
) : BaseViewModel() {

    private val _uiState = MutableStateFlow(AboutUiState())
    val uiState: StateFlow<AboutUiState> = _uiState.asStateFlow()

    private val _uiEvents = Channel<AboutUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<AboutUiEvent> = _uiEvents.receiveAsFlow()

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
                            _uiState.update { it.copy(updateStatus = UpdateStatus.StableAvailable(stable)) }
                            when (trigger) {
                                UpdateCheckTrigger.REFRESH -> Unit
                                UpdateCheckTrigger.NOTICE -> _uiEvents.trySend(
                                    AboutUiEvent.ShowUpdateDialog(stable, isBeta = false)
                                )

                                UpdateCheckTrigger.SHARE -> _uiEvents.trySend(
                                    AboutUiEvent.ShowShareDialog(stable)
                                )
                            }
                        } else if (trigger == UpdateCheckTrigger.SHARE) {
                            _uiEvents.trySend(AboutUiEvent.ShowShareDialog(stable))
                        } else {
                            checkBetaUpdate(trigger)
                        }
                    }

                    is AppResult.Error -> {
                        _uiState.update { it.copy(updateStatus = UpdateStatus.Latest) }
                        if (trigger == UpdateCheckTrigger.NOTICE) {
                            _uiEvents.trySend(AboutUiEvent.ShowLatestToast)
                        }
                    }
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
                        _uiEvents.trySend(AboutUiEvent.ShowUpdateDialog(beta, isBeta = true))
                    }
                } else {
                    _uiState.update { it.copy(updateStatus = UpdateStatus.Latest) }
                    if (trigger == UpdateCheckTrigger.NOTICE) {
                        _uiEvents.trySend(AboutUiEvent.ShowLatestToast)
                    }
                }
            }

            is AppResult.Error -> {
                _uiState.update { it.copy(updateStatus = UpdateStatus.Latest) }
                if (trigger == UpdateCheckTrigger.NOTICE) {
                    _uiEvents.trySend(AboutUiEvent.ShowLatestToast)
                }
            }
        }
    }
}
