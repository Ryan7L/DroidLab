package per.goweii.wanandroid.feature.mine.viewmodel

import com.scwang.smart.refresh.layout.ktx.PageResult
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.auth.AuthState
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.repository.MineRepository
import per.goweii.wanandroid.data.repository.ReadRecordRepository
import per.goweii.wanandroid.ui.base.BaseViewModel

/** 我的页 UI 状态快照。 */
data class MineUiState(
    val isLoggedIn: Boolean = false,
    val userId: Int = 0,
    val username: String = "",
    val avatarUrl: String = "",
    val coinCount: Int? = null,
    val level: Int? = null,
    val rank: String? = null,
    val collectCount: Int? = null,
    val unreadCount: Int = 0,
    val readRecordCount: Int = 0,
)

/**
 * 个人中心 ViewModel：
 * - 响应式订阅 [AuthManager.authState]，实时驱动登录/未登录态、积分/等级/排名/收藏数展示；
 * - 可选订阅 [ReadRecordRepository.observeAll]，实时反馈本地阅读历史条目数；
 * - 负责未读站内消息数拉取并通过 [AppEvent.MessageUnreadCountChanged] 同步主框架底栏角标。
 */
class MineViewModel(
    private val authManager: AuthManager,
    private val mineRepository: MineRepository,
    private val readRecordRepository: ReadRecordRepository? = null,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow(MineUiState())
    val uiState: StateFlow<MineUiState> = _uiState.asStateFlow()
    
    private var hasFetchedRemote: Boolean = false
    private var lastLoggedInUserId: Int = 0
    
    init {
        launchSafely {
            authManager.authState.collect { state ->
                when (state) {
                    is AuthState.LoggedIn -> {
                        val session = state.session
                        val coin = session.coinInfo
                        val newUserId = session.user.id
                        val userChanged = lastLoggedInUserId != newUserId
                        lastLoggedInUserId = newUserId
                        _uiState.update {
                            it.copy(
                                isLoggedIn = true,
                                userId = newUserId,
                                username = session.user.displayName,
                                avatarUrl = session.user.icon,
                                coinCount = coin?.coinCount
                                    ?: it.coinCount.takeUnless { userChanged },
                                level = coin?.level ?: it.level.takeUnless { userChanged },
                                rank = coin?.rank?.takeIf { r -> r.isNotBlank() }
                                    ?: it.rank.takeUnless { userChanged },
                                collectCount = session.collectCount,
                            )
                        }
                        if (userChanged) {
                            hasFetchedRemote = false
                            refreshAllAsync()
                        }
                    }
                    
                    AuthState.LoggedOut -> {
                        val wasLoggedIn = lastLoggedInUserId != 0
                        lastLoggedInUserId = 0
                        hasFetchedRemote = false
                        _uiState.update { current ->
                            MineUiState(readRecordCount = current.readRecordCount)
                        }
                        if (wasLoggedIn) {
                            eventBus.tryPost(AppEvent.MessageUnreadCountChanged(0))
                        }
                    }
                }
            }
        }
        
        launchSafely {
            eventBus.events.collect { event ->
                if (event is AppEvent.MessageUnreadUpdated) {
                    refreshUnreadCount()
                }
            }
        }
        
        if (readRecordRepository != null) {
            launchSafely {
                readRecordRepository.observeAll()
                    .map { it.size }
                    .distinctUntilChanged()
                    .collect { count ->
                        _uiState.update { it.copy(readRecordCount = count) }
                    }
            }
        }
    }
    
    fun loadInitialIfNeeded() {
        if (!authManager.isLoggedIn) {
            eventBus.tryPost(AppEvent.MessageUnreadCountChanged(0))
            return
        }
        if (!hasFetchedRemote) {
            refreshAllAsync()
        }
    }
    
    fun refreshUnreadCount() {
        if (!authManager.isLoggedIn) {
            _uiState.update { it.copy(unreadCount = 0) }
            eventBus.tryPost(AppEvent.MessageUnreadCountChanged(0))
            return
        }
        launchSafely {
            fetchUnreadCountInternal()
        }
    }
    
    suspend fun refreshForPageRequest(): PageResult {
        if (!authManager.isLoggedIn) {
            return PageResult.Cancelled
        }
        return coroutineScope {
            val userDeferred = async { mineRepository.refreshUserInfo() }
            val unreadDeferred = async { fetchUnreadCountInternal() }
            val userResult = userDeferred.await()
            unreadDeferred.await()
            when (userResult) {
                is AppResult.Success -> {
                    hasFetchedRemote = true
                    PageResult.Success(hasMore = false)
                }
                
                is AppResult.Error -> {
                    PageResult.Failure(userResult.throwable)
                }
            }
        }
    }
    
    private fun refreshAllAsync() {
        if (!authManager.isLoggedIn) return
        hasFetchedRemote = true
        launchSafely {
            coroutineScope {
                val userDeferred = async { mineRepository.refreshUserInfo() }
                val unreadDeferred = async { fetchUnreadCountInternal() }
                val userResult = userDeferred.await()
                unreadDeferred.await()
                if (userResult is AppResult.Error) {
                    hasFetchedRemote = false
                }
            }
        }
    }
    
    private suspend fun fetchUnreadCountInternal() {
        val expected = (authManager.authState.value as? AuthState.LoggedIn)?.generation ?: return
        when (val result = mineRepository.getUnreadMessageCount()) {
            is AppResult.Success -> {
                // 请求在途期间已登出/切号：丢弃旧账号的未读数，不能再写回铃铛与底栏角标。
                val current = (authManager.authState.value as? AuthState.LoggedIn)?.generation
                if (current != expected) return
                val count = result.data.coerceAtLeast(0)
                _uiState.update { it.copy(unreadCount = count) }
                eventBus.tryPost(AppEvent.MessageUnreadCountChanged(count))
            }
            
            is AppResult.Error -> Unit
        }
    }
}
