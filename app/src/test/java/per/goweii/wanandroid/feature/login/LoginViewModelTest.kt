package per.goweii.wanandroid.feature.login

import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.feature.login.viewmodel.AuthHostCommand
import per.goweii.wanandroid.feature.login.viewmodel.AuthHostViewModel
import per.goweii.wanandroid.feature.login.viewmodel.LoginUiEvent
import per.goweii.wanandroid.feature.login.viewmodel.LoginViewModel
import per.goweii.wanandroid.feature.login.viewmodel.RegisterUiEvent
import per.goweii.wanandroid.feature.login.viewmodel.RegisterViewModel
import java.lang.reflect.Proxy
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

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
    fun `login trims username, updates AuthManager session, and emits Success`() = runTest {
        var receivedUser = ""
        val api = fakeWanApi(
            onLogin = { username, _ ->
                receivedUser = username
                WanResponse(
                    code = 0,
                    data = AuthDto(id = 42, username = username, email = "a@b.com"),
                )
            },
        )
        val bus = FlowEventBus<AppEvent>()
        val authManager = createAuthManager(api = api, eventBus = bus)
        val viewModel = LoginViewModel(authManager)

        viewModel.login("  alice  ", "secret123")

        val event = viewModel.uiEvents.first()
        assertEquals(LoginUiEvent.Success("alice", "secret123"), event)
        assertEquals("alice", receivedUser)
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertTrue(authManager.isLoggedIn)
        assertEquals(42, authManager.userId)
    }

    @Test
    fun `login emits Error on blank credentials or server error without logging in`() = runTest {
        var networkCalls = 0
        val api = fakeWanApi(
            onLogin = { _, _ ->
                networkCalls++
                WanResponse(code = -1, message = "账号密码不匹配！", data = null)
            },
        )
        val authManager = createAuthManager(api = api)
        val viewModel = LoginViewModel(authManager)

        viewModel.login("   ", "123456")
        assertTrue(viewModel.uiEvents.first() is LoginUiEvent.Error)
        assertEquals(0, networkCalls)
        assertFalse(authManager.isLoggedIn)

        viewModel.login("alice", "wrongpass")
        val errorEvent = viewModel.uiEvents.first() as LoginUiEvent.Error
        assertEquals(1, networkCalls)
        assertEquals("账号密码不匹配！", errorEvent.message)
        assertFalse(authManager.isLoggedIn)
    }

    @Test
    fun `in-flight login ignores duplicate submissions`() = runTest {
        var calls = 0
        val gate = CompletableDeferred<WanResponse<AuthDto>>()
        val api = fakeWanApi(
            onLogin = { _, _ ->
                calls++
                gate.await()
            },
        )
        val authManager = createAuthManager(api = api)
        val viewModel = LoginViewModel(authManager)

        viewModel.login("alice", "secret123")
        viewModel.login("alice", "secret123")

        assertEquals(1, calls)
        assertTrue(viewModel.uiState.value.isSubmitting)

        gate.complete(WanResponse(code = 0, data = AuthDto(id = 7, username = "alice")))

        assertEquals(LoginUiEvent.Success("alice", "secret123"), viewModel.uiEvents.first())
        assertFalse(viewModel.uiState.value.isSubmitting)
    }

    @Test
    fun `register validates inputs locally and succeeds on valid credentials`() = runTest {
        var calls = 0
        val api = fakeWanApi(
            onRegister = { username, _, _ ->
                calls++
                WanResponse(code = 0, data = AuthDto(id = 99, username = username))
            },
        )
        val authManager = createAuthManager(api = api)
        val viewModel = RegisterViewModel(authManager)

        viewModel.register("bob", "123456", "654321")
        assertTrue(viewModel.uiEvents.first() is RegisterUiEvent.Error)
        assertEquals(0, calls)

        viewModel.register(" bob ", "123456", "123456")
        assertEquals(RegisterUiEvent.Success("bob", "123456"), viewModel.uiEvents.first())
        assertEquals(1, calls)
        assertEquals(99, authManager.userId)
    }

    @Test
    fun `AuthHostViewModel dispatches navigation, eye animation, and auth success commands`() = runTest(testDispatcher) {
        val hostViewModel = AuthHostViewModel()
        val received = mutableListOf<AuthHostCommand>()
        val job = launch {
            hostViewModel.commands.collect { received += it }
        }

        hostViewModel.switchToRegister()
        hostViewModel.switchToLogin()
        hostViewModel.doEyeAnim(true)
        hostViewModel.notifyPasswordAuthSuccess("alice", "pw")

        assertEquals(
            listOf(
                AuthHostCommand.SwitchToRegister,
                AuthHostCommand.SwitchToLogin,
                AuthHostCommand.EyeAnim(true),
                AuthHostCommand.OnPasswordAuthSuccess("alice", "pw"),
            ),
            received,
        )
        job.cancel()
    }

    @Test
    fun `clearLocalSessionForLegacySync clears session and runs cleaners without rebroadcasting`() = runTest(testDispatcher) {
        val bus = FlowEventBus<AppEvent>()
        val api = fakeWanApi(
            onLogin = { username, _ -> WanResponse(code = 0, data = AuthDto(id = 12, username = username)) },
        )
        val authManager = createAuthManager(api = api, eventBus = bus)
        var cleanerCalls = 0
        authManager.registerLogoutCleaner { cleanerCalls++ }

        val events = mutableListOf<AppEvent>()
        val collector = launch { bus.events.collect { events += it } }

        authManager.login("alice", "secret123")
        assertTrue(authManager.isLoggedIn)
        assertEquals(1, events.size)

        authManager.clearLocalSessionForLegacySync()

        assertFalse(authManager.isLoggedIn)
        assertEquals(1, cleanerCalls)
        // 不应再重复广播 AuthStateChanged，防止 LegacyEventBridge 回环
        assertEquals(1, events.size)
        collector.cancel()
    }

    private fun createAuthManager(
        api: WanApi,
        eventBus: FlowEventBus<AppEvent> = FlowEventBus(),
    ): AuthManager = AuthManager(
        wanApi = api,
        cookieJar = null,
        sessionStore = InMemorySessionStore(),
        biometricAuthenticator = StubBiometricAuthenticator,
        biometricCryptoEngine = StubBiometricCryptoEngine,
        biometricCredentialStore = InMemoryBiometricCredentialStore(),
        eventBus = eventBus,
    )

    private fun fakeWanApi(
        onLogin: suspend (String, String) -> WanResponse<AuthDto> = { _, _ -> error("Unexpected login") },
        onRegister: suspend (String, String, String) -> WanResponse<AuthDto> = { _, _, _ -> error("Unexpected register") },
    ): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader,
        arrayOf(WanApi::class.java),
    ) { _, method, args ->
        when (method.name) {
            "login" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<AuthDto>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onLogin as Function3<String, String, kotlin.coroutines.Continuation<WanResponse<AuthDto>>, Any?>
                invokeSuspend.invoke(args[0] as String, args[1] as String, continuation)
            }

            "register" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<AuthDto>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onRegister as Function4<String, String, String, kotlin.coroutines.Continuation<WanResponse<AuthDto>>, Any?>
                invokeSuspend.invoke(args[0] as String, args[1] as String, args[2] as String, continuation)
            }

            else -> throw UnsupportedOperationException("Unexpected WanApi call: ${method.name}")
        }
    } as WanApi

    private class InMemorySessionStore : AuthSessionStore {
        private var session: AuthSession? = null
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
        ): BiometricPromptOutcome = error("Not used in JVM test")
    }

    private object StubBiometricCryptoEngine : BiometricCryptoEngine {
        override fun createEncryptCipher(): Cipher = error("Not used in JVM test")
        override fun createDecryptCipher(iv: ByteArray): Cipher = error("Not used in JVM test")
        override fun encrypt(cipher: Cipher, plainText: String): EncryptedBiometricPayload = error("Not used in JVM test")
        override fun decrypt(cipher: Cipher, ciphertext: ByteArray): String = error("Not used in JVM test")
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
