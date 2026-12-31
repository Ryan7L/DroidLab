package per.goweii.wanandroid.core.auth

import androidx.fragment.app.FragmentActivity
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.network.NetworkConfig
import per.goweii.wanandroid.core.network.cookie.PersistentCookieJar
import per.goweii.wanandroid.core.network.error.ApiException
import per.goweii.wanandroid.core.network.error.BusinessException
import per.goweii.wanandroid.core.network.error.runNetworkCall
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.data.remote.ApiHosts
import per.goweii.wanandroid.data.remote.ApiRegistry
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.data.remote.dto.wan.UserInfoDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.core.auth.biometric.AndroidBiometricAuthenticator
import per.goweii.wanandroid.core.auth.biometric.AndroidKeystoreBiometricCryptoEngine
import per.goweii.wanandroid.core.auth.biometric.BiometricAuthenticator
import per.goweii.wanandroid.core.auth.biometric.BiometricCredentialStore
import per.goweii.wanandroid.core.auth.biometric.BiometricCryptoEngine
import per.goweii.wanandroid.core.auth.biometric.BiometricPromptOutcome
import per.goweii.wanandroid.core.auth.biometric.SharedPrefsBiometricCredentialStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.CopyOnWriteArrayList

/**
 * WanAndroid 身份认证与生物识别统一管理器（无 UI 层耦合）。
 *
 * 核心能力：
 * 1. **账号密码注册 / 登录 / 退出**：对接 [WanApi]，配合 [PersistentCookieJar] 自动持久化登录态；
 * 2. **冷启动会话恢复与 `-1001` 自动失效收敛**：启动时校对本地会话快照与持久化 Cookie，
 *    会话过期时自动清理并经 [AppEventBus] 广播 [AppEvent.AuthStateChanged] / [AppEvent.AuthExpired]；
 * 3. **硬件级生物识别（指纹等强生物特征）登录**：基于 Android Keystore `AES-256-GCM` +
 *    `BiometricPrompt.CryptoObject`，仅在生物识别通过后解锁加密凭证并向 WanAndroid 换取真实 Cookie 会话；
 *    系统生物特征变更触发 `KeyPermanentlyInvalidatedException` 时自动清理失效凭证并给出明确原因。
 */
class AuthManager(
    private val wanApi: WanApi,
    private val cookieJar: PersistentCookieJar?,
    private val sessionStore: AuthSessionStore,
    private val biometricAuthenticator: BiometricAuthenticator,
    private val biometricCryptoEngine: BiometricCryptoEngine,
    private val biometricCredentialStore: BiometricCredentialStore,
    private val eventBus: FlowEventBus<AppEvent> = AppEventBus,
    private val json: Json = NetworkConfig.DEFAULT_JSON,
    private val sessionCookieUrl: HttpUrl = ApiHosts.WAN_ANDROID_BASE_URL.toHttpUrl(),
) {

    /** 串行化登录、注册、退出、会话刷新与生物识别凭证操作，防止并发改写登录态。 */
    private val authMutex = Mutex()

    /**
     * 「会话失效待跳转」原子标志。
     * 解决 `SharedFlow(replay = 0)` 在页面退到后台（STOPPED）时漏收事件，以及多观察器并发竞争重复跳转登录页的问题。
     */
    private val sessionExpiredRedirectPending = MutableStateFlow(false)
    internal val pendingLoginRedirect = sessionExpiredRedirectPending.asStateFlow()
    private var nextGeneration = 1L

    /** 登出或会话失效时需一并执行的额外清理器（如清空用户态本地缓存、推送别名等）。 */
    private val logoutCleaners = CopyOnWriteArrayList<() -> Unit>()

    private val _authState = MutableStateFlow(restoreInitialState())
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _isBiometricEnabled = MutableStateFlow(biometricCredentialStore.hasCredentials())
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

    /** 当前是否处于已登录态。 */
    val isLoggedIn: Boolean
        get() = _authState.value is AuthState.LoggedIn

    /** 当前登录会话快照（未登录为 null）。 */
    val currentSession: AuthSession?
        get() = (_authState.value as? AuthState.LoggedIn)?.session

    /** 当前登录用户信息（未登录为 null）。 */
    val currentUser: AuthDto?
        get() = currentSession?.user

    /** 当前登录用户 ID（未登录返回 0）。 */
    val userId: Int
        get() = currentUser?.id ?: 0

    /** 已开启生物识别登录时对应的绑定用户名（用于登录页展示“使用指纹登录 xxx”）。 */
    val biometricBoundUsername: String?
        get() = biometricCredentialStore.getBoundUsername()

    // ==================== 1. 注册 / 登录 / 刷新 / 退出 ====================

    /**
     * 账号注册（注册成功后 WanAndroid 服务端会直接下发登录 Cookie 并进入已登录态）。
     */
    suspend fun register(
        username: String,
        password: String,
        repassword: String,
    ): AppResult<AuthDto> {
        val trimmedUsername = username.trim()
        validateRegisterInputs(trimmedUsername, password, repassword)?.let { return it }

        return authMutex.withLock {
            runNetworkCall {
                val user = wanApi.register(trimmedUsername, password, repassword).requireData()
                persistLoginSuccess(user)
                user
            }
        }
    }

    /**
     * 账号密码登录。
     */
    suspend fun login(
        username: String,
        password: String,
    ): AppResult<AuthDto> {
        val trimmedUsername = username.trim()
        validateLoginInputs(trimmedUsername, password)?.let { return it }

        return authMutex.withLock {
            loginInternal(trimmedUsername, password)
        }
    }

    /**
     * 向服务端同步最新用户信息（积分、排名、收藏数、个人资料），同时校验 Cookie 会话是否仍有效。
     *
     * 若服务端返回 `-1001`，会自动触发 [handleAuthExpired] 清理本地登录态并广播失效事件。
     */
    suspend fun refreshUserInfo(): AppResult<UserInfoDto> = authMutex.withLock {
        runNetworkCall {
            val response = wanApi.getUserInfo()
            if (response.isAuthExpired) {
                clearSessionInternal(notifyExpired = true, reason = response.message)
                throw ApiException(code = response.code, displayMessage = response.message)
            }
            val userInfo = response.requireData()
            val session = AuthSession(
                user = userInfo.userInfo.copy(password = ""),
                coinInfo = userInfo.coinInfo,
                collectCount = userInfo.collectArticleInfo.count,
            )
            sessionStore.save(session)
            val previous = _authState.value as? AuthState.LoggedIn
            val generation = previous?.takeIf { it.session.user.id == session.user.id }?.generation
                ?: nextGeneration++
            sessionExpiredRedirectPending.value = false
            _authState.value = AuthState.LoggedIn(session, generation)
            userInfo
        }
    }

    /**
     * 退出登录。
     *
     * 无论服务端 `user/logout/json` 请求是否成功（例如无网场景），本地 Cookie 与会话快照都会被无条件清理。
     *
     * @param clearBiometric 是否同时清除本地已开启的生物识别加密凭证；默认 `false` 以保留指纹快捷再次登录能力。
     */
    suspend fun logout(clearBiometric: Boolean = false): AppResult<Unit> = authMutex.withLock {
        val remoteResult = try {
            val response = wanApi.logout()
            if (response.isSuccess || response.isAuthExpired) {
                AppResult.Success(Unit)
            } else {
                val apiException = ApiException(code = response.code, displayMessage = response.message)
                AppResult.Error(
                    message = apiException.displayMessage,
                    code = apiException.code,
                    throwable = apiException,
                )
            }
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (throwable: Throwable) {
            AppLogger.w("远端退出接口异常，仍将继续清理本地登录态", throwable, tag = TAG)
            AppResult.Success(Unit)
        } finally {
            // 无论远端退出是否成功，均无条件清空本地会话，避免断网时卡在伪登录态
            clearSessionInternal(notifyExpired = false, reason = null)
            if (clearBiometric) {
                disableBiometricLoginInternal()
            }
        }
        remoteResult
    }

    /**
     * 统一处理业务接口返回的登录态失效（`errorCode == -1001`）。
     *
     * 若当前本就处于未登录态则幂等忽略，避免未登录接口并发失败时反复触发踢下线跳转。
     * Repository 请在请求前调用 [expiryHandlerForRequest]，以便识别过期响应。
     */
    suspend fun handleAuthExpired(reason: String? = null) =
        handleAuthExpired(reason, currentGeneration)

    private val currentGeneration: Long?
        get() = (_authState.value as? AuthState.LoggedIn)?.generation

    /** 必须在发出请求前捕获，不能等到收到 -1001 后再读取登录批次。 */
    internal fun expiryHandlerForRequest(): suspend (String) -> Unit {
        val expected = currentGeneration
        return { reason -> handleAuthExpired(reason, expected) }
    }

    private suspend fun handleAuthExpired(reason: String?, expected: Long?) {
        authMutex.withLock {
            if (expected == null || expected != currentGeneration) return@withLock
            clearSessionInternal(notifyExpired = true, reason = reason)
        }
    }

    /**
     * 过渡期供 [per.goweii.wanandroid.core.event.LegacyEventBridge] 在旧版页面退出登录后同步清理新架构本地会话使用。
     * 仅清理本地会话与清理器，不重复广播 [AppEvent.AuthStateChanged]，避免事件回环。
     */
    internal suspend fun clearLocalSessionForLegacySync() {
        authMutex.withLock {
            if (_authState.value !is AuthState.LoggedIn) return@withLock
            sessionExpiredRedirectPending.value = false
            cookieJar?.clear()
            sessionStore.clear()
            _authState.value = AuthState.LoggedOut
            logoutCleaners.forEach { cleaner ->
                runCatching(cleaner).onFailure { throwable ->
                    AppLogger.w("执行 logoutCleaner 失败", throwable, tag = TAG)
                }
            }
        }
    }

    /**
     * 原子消费一次「会话失效待跳转」标记。多个订阅方竞争时仅有一个拿到 `true`，确保只跳一次登录页。
     */
    fun consumeSessionExpiredRedirect(): Boolean = sessionExpiredRedirectPending.compareAndSet(true, false)

    /**
     * 注册退出登录或会话失效时的额外清理回调（线程安全）。
     */
    fun registerLogoutCleaner(cleaner: () -> Unit) {
        logoutCleaners.addIfAbsent(cleaner)
    }

    /**
     * 反注册退出清理回调。
     */
    fun unregisterLogoutCleaner(cleaner: () -> Unit) {
        logoutCleaners.remove(cleaner)
    }

    // ==================== 2. 生物识别（指纹等强生物特征） ====================

    /** 查询当前设备强生物识别能力状态。 */
    fun getBiometricStatus(): BiometricStatus = biometricAuthenticator.checkStatus()

    /** 当前是否满足一键生物识别登录条件（设备可用 + 本地已加密保存凭证）。 */
    fun canUseBiometricLogin(): Boolean =
        getBiometricStatus() == BiometricStatus.AVAILABLE && biometricCredentialStore.hasCredentials()

    /**
     * 开启（或覆盖更新）生物识别登录。
     *
     * 流程：校验设备支持 → 生成/获取 Keystore 强生物识别 AES-GCM 密钥 → 拉起系统 `BiometricPrompt` →
     * 认证通过后使用系统解锁的 `Cipher` 加密账号密码并落盘。
     *
     * 建议在用户刚刚完成密码登录（或重新校验密码）后调用。
     */
    suspend fun enableBiometricLogin(
        activity: FragmentActivity,
        username: String,
        password: String,
        promptConfig: BiometricPromptConfig = BiometricPromptConfig.forEnable(),
    ): AppResult<Unit> {
        val trimmedUsername = username.trim()
        validateLoginInputs(trimmedUsername, password)?.let { return it }

        val status = getBiometricStatus()
        if (status != BiometricStatus.AVAILABLE) {
            return biometricError(
                reason = BiometricFailureReason.NOT_AVAILABLE,
                message = formatBiometricUnavailableMessage(status),
            )
        }

        return authMutex.withLock {
            try {
                val encryptCipher = biometricCryptoEngine.createEncryptCipher()
                when (val outcome = biometricAuthenticator.authenticate(activity, promptConfig, encryptCipher)) {
                    is BiometricPromptOutcome.Failure -> {
                        biometricError(outcome.reason, outcome.message)
                    }

                    is BiometricPromptOutcome.Success -> {
                        // 明文 JSON 仅瞬时存在于内存，立即经由硬件解锁的 Cipher 加密后再落盘
                        val plainJson = json.encodeToString(
                            BiometricCredentials.serializer(),
                            BiometricCredentials(trimmedUsername, password),
                        )
                        val encryptedPayload = biometricCryptoEngine.encrypt(outcome.cipher, plainJson)
                        biometricCredentialStore.save(trimmedUsername, encryptedPayload)
                        _isBiometricEnabled.value = true
                        AppResult.Success(Unit)
                    }
                }
            } catch (cancellationException: CancellationException) {
                // 保持协程结构化取消语义，不吞掉取消异常
                throw cancellationException
            } catch (biometricException: BiometricAuthException) {
                AppResult.Error(
                    message = biometricException.displayMessage,
                    code = biometricException.code,
                    throwable = biometricException,
                )
            } catch (throwable: Throwable) {
                AppLogger.w("开启生物识别登录失败", throwable, tag = TAG)
                biometricError(
                    reason = BiometricFailureReason.CRYPTO_ERROR,
                    message = "开启生物识别登录失败，请重试",
                    cause = throwable,
                )
            }
        }
    }

    /**
     * 使用生物识别一键登录 WanAndroid。
     *
     * 流程：读取本地密文凭证 → 初始化 Keystore 解密 `Cipher` → 拉起系统 `BiometricPrompt` →
     * 认证通过后解密凭证 → 自动调用 WanAndroid `user/login` 获取有效 Cookie 会话。
     *
     * 若用户曾在系统设置中变更指纹导致 Keystore 密钥失效，会自动关闭本地生物识别开关并返回
     * [BiometricFailureReason.KEY_INVALIDATED]。
     */
    suspend fun loginWithBiometric(
        activity: FragmentActivity,
        promptConfig: BiometricPromptConfig = BiometricPromptConfig.forLogin(biometricBoundUsername),
    ): AppResult<AuthDto> {
        val record = biometricCredentialStore.load()
            ?: return biometricError(
                reason = BiometricFailureReason.NOT_ENROLLED_LOCALLY,
                message = "尚未开启生物识别登录，请先使用密码登录并在设置中开启",
            )

        val status = getBiometricStatus()
        if (status != BiometricStatus.AVAILABLE) {
            return biometricError(
                reason = BiometricFailureReason.NOT_AVAILABLE,
                message = formatBiometricUnavailableMessage(status),
            )
        }

        return authMutex.withLock {
            val credentials = try {
                val decryptCipher = biometricCryptoEngine.createDecryptCipher(record.iv)
                when (val outcome = biometricAuthenticator.authenticate(activity, promptConfig, decryptCipher)) {
                    is BiometricPromptOutcome.Failure -> {
                        return@withLock biometricError(outcome.reason, outcome.message)
                    }

                    is BiometricPromptOutcome.Success -> {
                        val plainJson = biometricCryptoEngine.decrypt(outcome.cipher, record.ciphertext)
                        json.decodeFromString(BiometricCredentials.serializer(), plainJson)
                    }
                }
            } catch (cancellationException: CancellationException) {
                throw cancellationException
            } catch (biometricException: BiometricAuthException) {
                // 系统生物特征变更导致密钥永久失效时，自动关闭生物识别开关并清理失效密文
                if (biometricException.reason == BiometricFailureReason.KEY_INVALIDATED) {
                    disableBiometricLoginInternal()
                }
                return@withLock AppResult.Error(
                    message = biometricException.displayMessage,
                    code = biometricException.code,
                    throwable = biometricException,
                )
            } catch (throwable: Throwable) {
                AppLogger.w("生物识别凭证解密失败，清理异常凭证", throwable, tag = TAG)
                disableBiometricLoginInternal()
                return@withLock biometricError(
                    reason = BiometricFailureReason.CRYPTO_ERROR,
                    message = "生物识别凭证解密失败，请重新使用密码登录",
                    cause = throwable,
                )
            }

            // 凭证解密后向服务端换取真实 Cookie 会话，不绕过远端鉴权
            loginInternal(credentials.username, credentials.password)
        }
    }

    /**
     * 关闭生物识别登录，同时清理密文存储并删除 Keystore 密钥。
     */
    fun disableBiometricLogin() {
        disableBiometricLoginInternal()
    }

    // ==================== 内部辅助方法 ====================

    private suspend fun loginInternal(username: String, password: String): AppResult<AuthDto> =
        runNetworkCall {
            val user = wanApi.login(username, password).requireData()
            persistLoginSuccess(user)
            user
        }

    private fun persistLoginSuccess(user: AuthDto) {
        sessionExpiredRedirectPending.value = false
        val sanitizedUser = user.copy(password = "")
        // 同一账号重新登录时保留已有积分快照，避免切换回页面时短暂闪烁为空
        val session = AuthSession(
            user = sanitizedUser,
            coinInfo = currentSession?.takeIf { it.user.id == sanitizedUser.id }?.coinInfo,
            collectCount = sanitizedUser.collectIds.size,
        )
        sessionStore.save(session)
        _authState.value = AuthState.LoggedIn(session, nextGeneration++)
        eventBus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = true, username = sanitizedUser.username))
    }

    private fun clearSessionInternal(notifyExpired: Boolean, reason: String?) {
        val wasLoggedIn = _authState.value is AuthState.LoggedIn
        if (notifyExpired && !wasLoggedIn) {
            // 本就未登录时忽略服务端 -1001，防止反复弹窗/跳转登录页
            return
        }

        cookieJar?.clear()
        sessionStore.clear()
        _authState.value = AuthState.LoggedOut
        logoutCleaners.forEach { cleaner ->
            runCatching(cleaner).onFailure { throwable ->
                AppLogger.w("执行 logoutCleaner 失败", throwable, tag = TAG)
            }
        }
        sessionExpiredRedirectPending.value = notifyExpired
        if (wasLoggedIn) {
            eventBus.tryPost(AppEvent.AuthStateChanged(isLoggedIn = false, username = null))
        }
        if (notifyExpired) {
            eventBus.tryPost(AppEvent.AuthExpired(reason = reason?.takeIf { it.isNotBlank() }))
        }
    }

    private fun disableBiometricLoginInternal() {
        biometricCredentialStore.clear()
        biometricCryptoEngine.deleteKey()
        _isBiometricEnabled.value = false
    }

    private fun restoreInitialState(): AuthState {
        val cachedSession = sessionStore.load() ?: return AuthState.LoggedOut
        // 冷启动时交叉校验持久化登录 Cookie，防止 Cookie 已过期或被清除后仍展示伪登录态
        if (cookieJar != null && !hasValidSessionCookie(cookieJar)) {
            sessionStore.clear()
            return AuthState.LoggedOut
        }
        return AuthState.LoggedIn(cachedSession)
    }

    private fun hasValidSessionCookie(targetCookieJar: PersistentCookieJar): Boolean =
        targetCookieJar.hasValidCookie(sessionCookieUrl, COOKIE_TOKEN_PASS) ||
            targetCookieJar.hasValidCookie(sessionCookieUrl, COOKIE_TOKEN_PASS_DOMAIN)

    private fun validateLoginInputs(username: String, password: String): AppResult.Error? {
        if (username.isBlank()) {
            return validationError("用户名不能为空")
        }
        if (password.isBlank()) {
            return validationError("密码不能为空")
        }
        return null
    }

    private fun validateRegisterInputs(
        username: String,
        password: String,
        repassword: String,
    ): AppResult.Error? {
        if (username.length < MIN_USERNAME_LENGTH) {
            return validationError("用户名长度不能少于 $MIN_USERNAME_LENGTH 位")
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            return validationError("密码长度不能少于 $MIN_PASSWORD_LENGTH 位")
        }
        if (password != repassword) {
            return validationError("两次输入的密码不一致")
        }
        return null
    }

    private fun validationError(message: String): AppResult.Error {
        val exception = BusinessException(displayMessage = message)
        return AppResult.Error(message = exception.displayMessage, code = exception.code, throwable = exception)
    }

    private fun biometricError(
        reason: BiometricFailureReason,
        message: String,
        cause: Throwable? = null,
    ): AppResult.Error {
        val exception = BiometricAuthException(reason = reason, displayMessage = message, cause = cause)
        return AppResult.Error(message = exception.displayMessage, code = exception.code, throwable = exception)
    }

    private fun formatBiometricUnavailableMessage(status: BiometricStatus): String = when (status) {
        BiometricStatus.AVAILABLE -> ""
        BiometricStatus.NO_HARDWARE -> "当前设备不支持指纹或生物识别硬件"
        BiometricStatus.HARDWARE_UNAVAILABLE -> "生物识别硬件暂不可用，请稍后重试"
        BiometricStatus.NONE_ENROLLED -> "尚未在系统设置中录入指纹或生物特征"
        BiometricStatus.SECURITY_UPDATE_REQUIRED -> "系统需要安全更新后才支持生物识别"
        BiometricStatus.UNSUPPORTED -> "当前系统暂不支持强生物识别"
    }

    companion object {
        private const val TAG = "AuthManager"
        private const val MIN_USERNAME_LENGTH = 3
        private const val MIN_PASSWORD_LENGTH = 6
        private const val COOKIE_TOKEN_PASS = "token_pass"
        private const val COOKIE_TOKEN_PASS_DOMAIN = "token_pass_wanandroid_com"

        @Volatile
        private var instance: AuthManager? = null

        /**
         * 获取全局 [AuthManager] 单例（依赖已完成初始化的 `AppManager` 与 `NetworkConfig`）。
         */
        fun getInstance(): AuthManager = instance ?: synchronized(this) {
            instance ?: createDefault().also { instance = it }
        }

        private fun createDefault(): AuthManager {
            val application = AppManager.app
            val networkConfig = NetworkConfig.getInstance()
            return AuthManager(
                wanApi = ApiRegistry.wanApi,
                cookieJar = networkConfig.cookieJar,
                sessionStore = SharedPrefsAuthSessionStore(application, networkConfig.defaultJson),
                biometricAuthenticator = AndroidBiometricAuthenticator(application),
                biometricCryptoEngine = AndroidKeystoreBiometricCryptoEngine(),
                biometricCredentialStore = SharedPrefsBiometricCredentialStore(application),
                eventBus = AppEventBus,
                json = networkConfig.defaultJson,
            )
        }
    }
}
