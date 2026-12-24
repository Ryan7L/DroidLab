package per.goweii.wanandroid.core.auth

import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.auth.biometric.BiometricAuthenticator
import per.goweii.wanandroid.core.auth.biometric.BiometricCredentialStore
import per.goweii.wanandroid.core.auth.biometric.BiometricCryptoEngine
import per.goweii.wanandroid.core.auth.biometric.BiometricPromptOutcome
import per.goweii.wanandroid.core.auth.biometric.EncryptedBiometricPayload
import per.goweii.wanandroid.core.auth.biometric.StoredBiometricRecord
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.core.result.AppResult
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto
import per.goweii.wanandroid.data.remote.dto.wan.UserInfoDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import java.io.IOException
import java.lang.reflect.Proxy
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class AuthManagerTest {

    @Test
    fun `login trims username persists sanitized session and emits AuthStateChanged`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val store = InMemorySessionStore()
        var observedUsername: String? = null
        val api = fakeWanApi(onLogin = { username, _ ->
            observedUsername = username
            WanResponse(code = 0, data = AuthDto(id = 7, username = username, password = "raw-password"))
        })
        val manager = createAuthManager(api, store, bus)
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = manager.login("  bob  ", "pw123456")

        assertTrue(result is AppResult.Success)
        assertEquals("bob", observedUsername)
        assertTrue(manager.isLoggedIn)
        assertEquals(7, manager.userId)
        assertEquals("bob", manager.currentUser?.username)
        assertEquals("", manager.currentUser?.password)
        assertEquals("bob", store.load()?.user?.username)
        val stateEvent = events.filterIsInstance<AppEvent.AuthStateChanged>().single()
        assertTrue(stateEvent.isLoggedIn)
        assertEquals("bob", stateEvent.username)
        job.cancel()
    }

    @Test
    fun `login rejects blank inputs without calling the api`() = runTest {
        val api = fakeWanApi()
        val manager = createAuthManager(api, InMemorySessionStore(), FlowEventBus())

        assertTrue(manager.login(" ", "pw123456") is AppResult.Error)
        assertTrue(manager.login("bob", " ") is AppResult.Error)
        assertFalse(manager.isLoggedIn)
    }

    @Test
    fun `logout clears local session and runs cleaners even if the remote call fails`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val store = InMemorySessionStore()
        val api = fakeWanApi(
            onLogin = { username, _ -> WanResponse(code = 0, data = AuthDto(id = 1, username = username)) },
            onLogout = { throw IOException("offline") },
        )
        val manager = createAuthManager(api, store, bus)
        manager.login("bob", "pw123456")
        var cleanerCalls = 0
        manager.registerLogoutCleaner { cleanerCalls++ }
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = manager.logout()

        assertTrue(result is AppResult.Success)
        assertFalse(manager.isLoggedIn)
        assertNull(store.load())
        assertEquals(1, cleanerCalls)
        val stateEvents = events.filterIsInstance<AppEvent.AuthStateChanged>()
        assertEquals(listOf(false), stateEvents.map { it.isLoggedIn })
        job.cancel()
    }

    @Test
    fun `handleAuthExpired marks redirect only when logged in and the flag is one-shot`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val api = fakeWanApi(
            onLogin = { username, _ -> WanResponse(code = 0, data = AuthDto(id = 1, username = username)) },
        )
        val manager = createAuthManager(api, InMemorySessionStore(), bus)
        manager.login("bob", "pw123456")
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        manager.handleAuthExpired("token expired")

        assertFalse(manager.isLoggedIn)
        assertTrue(manager.consumeSessionExpiredRedirect())
        assertFalse(manager.consumeSessionExpiredRedirect())
        val expired = events.filterIsInstance<AppEvent.AuthExpired>().single()
        assertEquals("token expired", expired.reason)
        assertEquals(false, events.filterIsInstance<AppEvent.AuthStateChanged>().single().isLoggedIn)
        job.cancel()
    }

    @Test
    fun `handleAuthExpired is ignored while already logged out`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val manager = createAuthManager(fakeWanApi(), InMemorySessionStore(), bus)
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        manager.handleAuthExpired("nobody")

        assertFalse(manager.consumeSessionExpiredRedirect())
        assertTrue(events.isEmpty())
        job.cancel()
    }

    @Test
    fun `refreshUserInfo -1001 clears the session and marks the session expired`() = runTest {
        val bus = FlowEventBus<AppEvent>()
        val store = InMemorySessionStore()
        val api = fakeWanApi(
            onLogin = { username, _ -> WanResponse(code = 0, data = AuthDto(id = 1, username = username)) },
            onGetUserInfo = { WanResponse(code = -1001, message = "请先登录") },
        )
        val manager = createAuthManager(api, store, bus)
        manager.login("bob", "pw123456")
        val events = mutableListOf<AppEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) { bus.events.toList(events) }

        val result = manager.refreshUserInfo()

        assertTrue(result is AppResult.Error)
        assertFalse(manager.isLoggedIn)
        assertNull(store.load())
        assertTrue(manager.consumeSessionExpiredRedirect())
        assertTrue(events.any { it is AppEvent.AuthExpired && it.reason == "请先登录" })
        job.cancel()
    }

    private fun createAuthManager(
        api: WanApi,
        store: AuthSessionStore,
        bus: FlowEventBus<AppEvent>,
    ): AuthManager = AuthManager(
        wanApi = api,
        cookieJar = null,
        sessionStore = store,
        biometricAuthenticator = StubBiometricAuthenticator,
        biometricCryptoEngine = StubBiometricCryptoEngine,
        biometricCredentialStore = InMemoryBiometricCredentialStore(),
        eventBus = bus,
    )

    private fun fakeWanApi(
        onLogin: suspend (String, String) -> WanResponse<AuthDto> = { _, _ -> error("Unexpected login") },
        onLogout: suspend () -> WanResponse<Unit> = { error("Unexpected logout") },
        onGetUserInfo: suspend () -> WanResponse<UserInfoDto> = { error("Unexpected getUserInfo") },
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

            "logout" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<Unit>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onLogout as Function1<kotlin.coroutines.Continuation<WanResponse<Unit>>, Any?>
                invokeSuspend.invoke(continuation)
            }

            "getUserInfo" -> {
                @Suppress("UNCHECKED_CAST")
                val continuation = args.last() as kotlin.coroutines.Continuation<WanResponse<UserInfoDto>>
                @Suppress("UNCHECKED_CAST")
                val invokeSuspend = onGetUserInfo as Function1<kotlin.coroutines.Continuation<WanResponse<UserInfoDto>>, Any?>
                invokeSuspend.invoke(continuation)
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
