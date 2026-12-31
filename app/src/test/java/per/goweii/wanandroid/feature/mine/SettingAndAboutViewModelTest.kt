package per.goweii.wanandroid.feature.mine

import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.auth.AuthSession
import per.goweii.wanandroid.core.auth.AuthSessionStore
import per.goweii.wanandroid.core.auth.BiometricPromptConfig
import per.goweii.wanandroid.core.auth.BiometricStatus
import per.goweii.wanandroid.core.auth.biometric.BiometricAuthenticator
import per.goweii.wanandroid.core.auth.biometric.BiometricCredentialStore
import per.goweii.wanandroid.core.auth.biometric.BiometricCryptoEngine
import per.goweii.wanandroid.core.auth.biometric.BiometricPromptOutcome
import per.goweii.wanandroid.core.auth.biometric.EncryptedBiometricPayload
import per.goweii.wanandroid.core.auth.biometric.StoredBiometricRecord
import per.goweii.wanandroid.data.remote.api.DeveloperApi
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.developer.AppVersionDto
import per.goweii.wanandroid.data.remote.dto.developer.DeveloperInfoDto
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.data.remote.response.DevResponse
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.DeveloperConfigRepository
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.feature.mine.viewmodel.AboutAuthorViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.AboutAppUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.AboutAppViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.SettingUiEvent
import per.goweii.wanandroid.feature.mine.viewmodel.SettingViewModel
import per.goweii.wanandroid.feature.mine.viewmodel.UpdateCheckTrigger
import per.goweii.wanandroid.feature.mine.viewmodel.UpdateStatus
import java.lang.reflect.Proxy
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class SettingAndAboutViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `SettingViewModel loads clears cache and logs out via AuthManager`() = runTest(testDispatcher) {
        var cleared = false
        val bus = FlowEventBus<AppEvent>()
        val api = fakeWanApi(onLogout = { WanResponse(code = 0, data = Unit) })
        val sessionStore = InMemorySessionStore(
            AuthSession(
                user = AuthDto(id = 1, username = "Tester"),
            )
        )
        val authManager = createAuthManager(api, sessionStore, bus)
        val vm = SettingViewModel(
            authManager = authManager,
            ioDispatcher = testDispatcher,
            cacheSizeProvider = { if (cleared) "0.00KB" else "12.5MB" },
            cacheClearAction = { cleared = true },
        )

        assertTrue(vm.uiState.value.isLoggedIn)

        vm.loadCacheSize()
        assertEquals("12.5MB", vm.uiState.value.cacheSize)

        vm.clearCache()
        assertTrue(cleared)
        assertEquals("0.00KB", vm.uiState.value.cacheSize)

        val events = mutableListOf<SettingUiEvent>()
        val collector = launch { vm.uiEvents.collect { events += it } }

        vm.logout()
        assertFalse(vm.uiState.value.isLoggedIn)
        assertFalse(authManager.isLoggedIn)
        assertEquals(listOf(SettingUiEvent.LogoutSuccess), events)

        collector.cancel()
    }

    @Test
    fun `business error on logout still clears the settings session and closes the page once`() = runTest(testDispatcher) {
        val api = fakeWanApi(onLogout = { WanResponse(code = -2, message = "remote failure") })
        val store = InMemorySessionStore(AuthSession(user = AuthDto(id = 7, username = "alice")))
        val auth = createAuthManager(api, store, FlowEventBus())
        val vm = SettingViewModel(auth, testDispatcher)
        val events = mutableListOf<SettingUiEvent>()
        val collector = launch { vm.uiEvents.collect { events += it } }
        vm.logout()
        vm.logout()
        assertFalse(auth.isLoggedIn)
        assertFalse(vm.uiState.value.isLoggedIn)
        assertFalse(vm.uiState.value.isBusy)
        assertEquals(null, store.load())
        assertEquals(listOf(SettingUiEvent.LogoutLocalOnly), events)
        collector.cancel()
    }

    @Test
    fun `failed update checks never report latest and failed sharing gives feedback`() = runTest(testDispatcher) {
        var stableFails = true
        val api = fakeDeveloperApi(
            onGetAppVersion = {
                if (stableFails) DevResponse(code = -1, msg = "stable failed")
                else DevResponse(code = 0, data = AppVersionDto())
            },
            onGetBetaAppVersion = { DevResponse(code = -1, msg = "beta failed") },
        )
        val vm = AboutAppViewModel(DeveloperConfigRepository(api)) { _, _ -> false }
        val events = mutableListOf<AboutAppUiEvent>()
        val collector = launch { vm.uiEvents.collect { events += it } }
        vm.checkUpdate(UpdateCheckTrigger.REFRESH)
        assertEquals(UpdateStatus.Failed, vm.uiState.value.updateStatus)
        assertEquals(emptyList<AboutAppUiEvent>(), events)
        vm.checkUpdate(UpdateCheckTrigger.NOTICE)
        vm.checkUpdate(UpdateCheckTrigger.SHARE)
        stableFails = false
        vm.checkUpdate(UpdateCheckTrigger.NOTICE)
        assertEquals(UpdateStatus.Failed, vm.uiState.value.updateStatus)
        assertFalse(vm.uiState.value.isChecking)
        assertEquals(listOf("stable failed", "stable failed", "beta failed"), events.map { (it as AboutAppUiEvent.Error).message })
        collector.cancel()
    }

    @Test
    fun `AboutAppViewModel checks stable then falls back to beta update`() = runTest(testDispatcher) {
        val stableDto = AppVersionDto(versionCode = 92, versionName = "2.3.6", downloadUrl = "https://example.com/stable.apk")
        val betaDto = AppVersionDto(versionCode = 93, versionName = "2.3.7-beta1", downloadUrl = "https://example.com/beta.apk")
        val repo = DeveloperConfigRepository(
            fakeDeveloperApi(
                onGetAppVersion = { DevResponse(code = 0, data = stableDto) },
                onGetBetaAppVersion = { DevResponse(code = 0, data = betaDto) },
            )
        )
        val vm = AboutAppViewModel(
            developerConfigRepository = repo,
            isNewerVersion = { code, _ -> code > 92 },
        )

        val events = mutableListOf<AboutAppUiEvent>()
        val collector = launch { vm.uiEvents.collect { events += it } }

        vm.checkUpdate(UpdateCheckTrigger.NOTICE)
        assertEquals(UpdateStatus.BetaAvailable(betaDto), vm.uiState.value.updateStatus)
        assertEquals(listOf(AboutAppUiEvent.ShowUpdateDialog(betaDto, isBeta = true)), events)

        vm.checkUpdate(UpdateCheckTrigger.SHARE)
        assertEquals(AboutAppUiEvent.ShowShareDialog(stableDto), events.last())

        collector.cancel()
    }

    @Test
    fun `AboutAuthorViewModel loads developer info from DeveloperConfigRepository`() = runTest(testDispatcher) {
        val dto = DeveloperInfoDto(name = "DroidLab", githubUrl = "https://github.com/example")
        val repo = DeveloperConfigRepository(
            fakeDeveloperApi(onGetDeveloperInfo = { DevResponse(code = 0, data = dto) })
        )
        val vm = AboutAuthorViewModel(repo)

        vm.loadDeveloperInfo()
        assertEquals(dto, vm.uiState.value.developerInfo)
    }

    private fun createAuthManager(
        wanApi: WanApi,
        sessionStore: AuthSessionStore,
        eventBus: FlowEventBus<AppEvent>,
    ): AuthManager = AuthManager(
        wanApi = wanApi,
        cookieJar = null,
        sessionStore = sessionStore,
        biometricAuthenticator = StubBiometricAuthenticator,
        biometricCryptoEngine = StubBiometricCryptoEngine,
        biometricCredentialStore = InMemoryBiometricCredentialStore(),
        eventBus = eventBus,
    )

    private fun fakeWanApi(
        onLogout: suspend () -> WanResponse<Unit> = { WanResponse(code = 0, data = Unit) },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "logout" -> (onLogout as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi

    private fun fakeDeveloperApi(
        onGetAppVersion: suspend () -> DevResponse<AppVersionDto> = { DevResponse(code = 0, data = AppVersionDto()) },
        onGetBetaAppVersion: suspend () -> DevResponse<AppVersionDto> = { DevResponse(code = 0, data = AppVersionDto()) },
        onGetDeveloperInfo: suspend () -> DevResponse<DeveloperInfoDto> = { DevResponse(code = 0, data = DeveloperInfoDto()) },
    ): DeveloperApi = Proxy.newProxyInstance(
        DeveloperApi::class.java.classLoader,
        arrayOf(DeveloperApi::class.java),
    ) { _, method, args ->
        @Suppress("UNCHECKED_CAST")
        when (method.name) {
            "getAppVersion" -> (onGetAppVersion as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getBetaAppVersion" -> (onGetBetaAppVersion as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            "getDeveloperInfo" -> (onGetDeveloperInfo as Function1<kotlin.coroutines.Continuation<Any?>, Any?>)
                .invoke(args.last() as kotlin.coroutines.Continuation<Any?>)

            else -> throw UnsupportedOperationException("Unexpected DeveloperApi call: ${method.name}")
        }
    } as DeveloperApi

    private class InMemorySessionStore(initial: AuthSession? = null) : AuthSessionStore {
        private var session: AuthSession? = initial
        override fun load(): AuthSession? = session
        override fun save(session: AuthSession) {
            this.session = session
        }

        override fun clear() {
            session = null
        }
    }

    private object StubBiometricAuthenticator : BiometricAuthenticator {
        override fun checkStatus(): BiometricStatus = BiometricStatus.NO_HARDWARE
        override suspend fun authenticate(
            activity: FragmentActivity,
            config: BiometricPromptConfig,
            cipher: Cipher,
        ): BiometricPromptOutcome = error("Not used")
    }

    private object StubBiometricCryptoEngine : BiometricCryptoEngine {
        override fun createEncryptCipher(): Cipher = error("Not used")
        override fun createDecryptCipher(iv: ByteArray): Cipher = error("Not used")
        override fun encrypt(cipher: Cipher, plainText: String): EncryptedBiometricPayload = error("Not used")
        override fun decrypt(cipher: Cipher, ciphertext: ByteArray): String = error("Not used")
        override fun deleteKey() = Unit
    }

    private class InMemoryBiometricCredentialStore : BiometricCredentialStore {
        private var record: StoredBiometricRecord? = null
        override fun hasCredentials(): Boolean = record != null
        override fun getBoundUsername(): String? = record?.username
        override fun load(): StoredBiometricRecord? = record
        override fun save(username: String, payload: EncryptedBiometricPayload) {
            record = StoredBiometricRecord(username, payload.iv, payload.ciphertext)
        }

        override fun clear() {
            record = null
        }
    }
}
