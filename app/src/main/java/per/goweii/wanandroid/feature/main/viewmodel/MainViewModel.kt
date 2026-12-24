package per.goweii.wanandroid.feature.main.viewmodel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.ui.base.BaseViewModel
import per.goweii.wanandroid.data.remote.dto.developer.AdvertDto
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.data.remote.dto.developer.GrayConfigDto
import per.goweii.wanandroid.data.remote.dto.developer.HomePageDto
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.data.repository.ReadLaterRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.local.model.ReadLaterModel
import per.goweii.wanandroid.domain.model.common.DateRange

sealed interface MainStartupEvent {
    data class ConfigLoaded(
        val homePage: HomePageDto?,
        val grayConfig: GrayConfigDto?,
    ) : MainStartupEvent

    data class AdvertLoaded(val advert: AdvertDto?) : MainStartupEvent
    data class StableUpdateLoaded(val version: AppVersionDto?) : MainStartupEvent
    data class BetaUpdateLoaded(val version: AppVersionDto?) : MainStartupEvent
    data class ReadLaterLoaded(val article: ReadLaterModel?) : MainStartupEvent
}

/**
 * 主页面启动任务 ViewModel：统一承接远程外观/灰化配置、开屏广告、正式/内测更新检测及稍后阅读提醒查询。
 */
class MainViewModel(
    private val developerConfigRepository: DeveloperConfigRepository,
    private val readLaterRepository: ReadLaterRepository,
    private val authManager: AuthManager,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
    private val readLaterDelayMs: Long = 500L,
) : BaseViewModel() {

    private val _startupEvents = Channel<MainStartupEvent>(Channel.UNLIMITED)
    val startupEvents: Flow<MainStartupEvent> = _startupEvents.receiveAsFlow()

    private var started = false

    fun loadStartupTasks() {
        if (started) return
        started = true
        loadConfig()
        loadAdvert()
        loadStableUpdate()
        loadReadLater()
    }

    fun checkBetaUpdate() {
        val currentUserId = authManager.currentUser?.id
        if (currentUserId == null) {
            _startupEvents.trySend(MainStartupEvent.BetaUpdateLoaded(null))
            return
        }
        launchSafely {
            val usersResult = developerConfigRepository.getBetaUsers()
            val isBetaUser = usersResult is AppResult.Success &&
                usersResult.data.any { it.userId == currentUserId.toLong() }
            if (!isBetaUser) {
                _startupEvents.trySend(MainStartupEvent.BetaUpdateLoaded(null))
                return@launchSafely
            }
            val betaResult = developerConfigRepository.getBetaAppVersion()
            val version = (betaResult as? AppResult.Success)?.data
            _startupEvents.trySend(MainStartupEvent.BetaUpdateLoaded(version))
        }
    }

    private fun loadConfig() {
        launchSafely {
            coroutineScope {
                val homeDeferred = async { developerConfigRepository.getHomePageConfig() }
                val grayDeferred = async { developerConfigRepository.getGrayConfig() }
                val homePage = (homeDeferred.await() as? AppResult.Success)?.data
                val grayConfig = (grayDeferred.await() as? AppResult.Success)?.data

                if (homePage != null && isDateRangesActive(homePage.enableDateRanges)) {
                    eventBus.tryPost(
                        AppEvent.HomeActionBarConfig(
                            homeTitle = homePage.homeTitle,
                            actionBarBgColor = homePage.toolbarBgColor.ifBlank { null },
                            actionBarBgImageUrl = homePage.toolbarBgUrl.ifBlank { null },
                            secondFloorBgImageUrl = homePage.secondFloorBgUrl.ifBlank { null },
                            secondFloorBgImageBlurPercent = homePage.secondFloorBgBlur.toFloat(),
                        ),
                    )
                } else if (homePage != null) {
                    eventBus.tryPost(AppEvent.HomeActionBarConfig())
                }

                if (homePage != null || grayConfig != null) {
                    _startupEvents.trySend(MainStartupEvent.ConfigLoaded(homePage, grayConfig))
                }
            }
        }
    }

    private fun loadAdvert() {
        launchSafely {
            val advert = (developerConfigRepository.getAdvert() as? AppResult.Success)?.data
            _startupEvents.trySend(MainStartupEvent.AdvertLoaded(advert))
        }
    }

    private fun loadStableUpdate() {
        launchSafely {
            val version = (developerConfigRepository.getAppVersion() as? AppResult.Success)?.data
            _startupEvents.trySend(MainStartupEvent.StableUpdateLoaded(version))
        }
    }

    private fun loadReadLater() {
        launchSafely {
            if (readLaterDelayMs > 0L) {
                delay(readLaterDelayMs)
            }
            val article = try {
                readLaterRepository.getLately(1).firstOrNull()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            _startupEvents.trySend(MainStartupEvent.ReadLaterLoaded(article))
        }
    }

    companion object {
        internal fun isDateRangesActive(dateRanges: List<String>?): Boolean {
            val parsed = DateRange.parse(dateRanges) ?: return true
            return parsed.any { it.containsNow() }
        }
    }
}
