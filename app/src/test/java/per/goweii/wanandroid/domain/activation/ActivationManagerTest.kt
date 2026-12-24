package per.goweii.wanandroid.domain.activation

import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.auth.AuthSession
import per.goweii.wanandroid.core.auth.AuthSessionStore
import per.goweii.wanandroid.core.auth.BiometricFailureReason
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
import java.lang.reflect.Proxy
import javax.crypto.Cipher

class ActivationManagerTest {

    private lateinit var store: InMemoryActivationStore
    private lateinit var authManager: AuthManager
    private lateinit var activationManager: ActivationManager
    private var nextLoginUser: AuthDto = AuthDto(id = 101, username = "alice")

    @Before
    fun setUp() {
        store = InMemoryActivationStore()
        authManager = createAuthManager { nextLoginUser }
        activationManager = ActivationManager(
            authManager = authManager,
            store = store,
            codec = HmacActivationCodeCodec(secret = "test_secret_v1"),
        )
    }

    @Test
    fun `HmacActivationCodeCodec generates deterministic 32-char uppercase hex and verifies case-insensitively`() {
        val codec = HmacActivationCodeCodec(secret = "secret_alpha")
        val otherCodec = HmacActivationCodeCodec(secret = "secret_beta")

        val code = codec.generate("10086")
        assertEquals(32, code.length)
        assertTrue(code.all { it in '0'..'9' || it in 'A'..'F' })
        assertEquals(code, codec.generate(" 10086 "))
        assertNotEquals(code, otherCodec.generate("10086"))

        assertTrue(codec.verify("10086", code))
        assertTrue(codec.verify("10086", "  ${code.lowercase()}  "))
        assertFalse(codec.verify("10087", code))
        assertFalse(otherCodec.verify("10086", code))
        assertFalse(codec.verify("", code))
        assertFalse(codec.verify("10086", ""))
        assertEquals("", codec.generate("   "))
        assertEquals("", HmacActivationCodeCodec(secret = "").generate("10086"))
    }

    @Test
    fun `unauthenticated activate returns NotLoggedIn and never writes record for userId 0`() {
        val zeroCode = activationManager.generateCode("0")

        assertFalse(activationManager.isCurrentUserActivated())
        assertFalse(activationManager.isActivated.value)
        assertEquals(ActivationResult.NotLoggedIn, activationManager.activate(zeroCode))
        assertNull(store.load())
        assertNull(activationManager.getSavedCode())
    }

    @Test
    fun `activate verifies code for current user, persists it, and isolates across account switch`() = runTest {
        nextLoginUser = AuthDto(id = 101, username = "alice")
        authManager.login("alice", "123456")

        assertEquals(ActivationResult.InvalidCode, activationManager.activate("INVALID_CODE"))
        assertFalse(activationManager.isActivated.value)

        val aliceCode = activationManager.generateCode("101")
        assertEquals(ActivationResult.Success, activationManager.activate(" ${aliceCode.lowercase()} "))
        assertTrue(activationManager.isActivated.value)
        assertTrue(activationManager.isCurrentUserActivated())
        assertEquals(aliceCode, activationManager.getSavedCode())

        nextLoginUser = AuthDto(id = 202, username = "bob")
        authManager.login("bob", "123456")

        assertFalse(activationManager.isCurrentUserActivated())
        assertFalse(activationManager.isActivated.value)
        assertNull(activationManager.getSavedCode())
    }

    @Test
    fun `logout resets isActivated state via registered logoutCleaner`() = runTest {
        nextLoginUser = AuthDto(id = 101, username = "alice")
        authManager.login("alice", "123456")
        val aliceCode = activationManager.generateCode("101")
        assertEquals(ActivationResult.Success, activationManager.activate(aliceCode))
        assertTrue(activationManager.isActivated.value)

        authManager.logout()

        assertFalse(activationManager.isActivated.value)
        assertFalse(activationManager.isCurrentUserActivated())
    }

    @Test
    fun `clear removes stored record and resets state`() = runTest {
        nextLoginUser = AuthDto(id = 101, username = "alice")
        authManager.login("alice", "123456")
        val aliceCode = activationManager.generateCode("101")
        assertEquals(ActivationResult.Success, activationManager.activate(aliceCode))

        activationManager.clear()

        assertNull(store.load())
        assertFalse(activationManager.isActivated.value)
        assertFalse(activationManager.isCurrentUserActivated())
    }

    private class InMemoryActivationStore : ActivationStore {
        private var record: ActivationRecord? = null
        override fun load(): ActivationRecord? = record
        override fun save(record: ActivationRecord) {
            this.record = record
        }

        override fun clear() {
            record = null
        }
    }

    private fun createAuthManager(userProvider: () -> AuthDto): AuthManager {
        val api = Proxy.newProxyInstance(
            WanApi::class.java.classLoader,
            arrayOf(WanApi::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "login" -> WanResponse(code = 0, data = userProvider())
                "logout" -> WanResponse<Unit?>(code = 0, data = null)
                else -> error("Unexpected WanApi call: ${method.name}")
            }
        } as WanApi

        return AuthManager(
            wanApi = api,
            cookieJar = null,
            sessionStore = object : AuthSessionStore {
                private var session: AuthSession? = null
                override fun load(): AuthSession? = session
                override fun save(session: AuthSession) {
                    this.session = session
                }

                override fun clear() {
                    session = null
                }
            },
            biometricAuthenticator = object : BiometricAuthenticator {
                override fun checkStatus(): BiometricStatus = BiometricStatus.NO_HARDWARE
                override suspend fun authenticate(
                    activity: FragmentActivity,
                    config: BiometricPromptConfig,
                    cipher: Cipher,
                ): BiometricPromptOutcome = BiometricPromptOutcome.Failure(
                    BiometricFailureReason.NOT_AVAILABLE,
                    "no hw",
                )
            },
            biometricCryptoEngine = object : BiometricCryptoEngine {
                override fun createEncryptCipher(): Cipher = error("unused")
                override fun createDecryptCipher(iv: ByteArray): Cipher = error("unused")
                override fun encrypt(cipher: Cipher, plainText: String): EncryptedBiometricPayload = error("unused")
                override fun decrypt(cipher: Cipher, ciphertext: ByteArray): String = error("unused")
                override fun deleteKey() = Unit
            },
            biometricCredentialStore = object : BiometricCredentialStore {
                override fun hasCredentials(): Boolean = false
                override fun getBoundUsername(): String? = null
                override fun load(): StoredBiometricRecord? = null
                override fun save(username: String, payload: EncryptedBiometricPayload) = Unit
                override fun clear() = Unit
            },
            eventBus = FlowEventBus<AppEvent>(),
        )
    }
}
