package per.goweii.wanandroid.testing

import androidx.fragment.app.FragmentActivity
import javax.crypto.Cipher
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
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.AuthDto

fun createSignedInTestAuthManager(wanApi: WanApi, eventBus: FlowEventBus<AppEvent>) =
    createTestAuthManager(wanApi, eventBus, InMemorySessionStore(AuthSession(AuthDto(id = 7, username = "alice"))))

class InMemorySessionStore(initial: AuthSession? = null) : AuthSessionStore {
    private var session: AuthSession? = initial
    override fun load(): AuthSession? = session
    override fun save(session: AuthSession) {
        this.session = session
    }

    override fun clear() {
        session = null
    }
}

object StubBiometricAuthenticator : BiometricAuthenticator {
    override fun checkStatus(): BiometricStatus = BiometricStatus.NO_HARDWARE
    override suspend fun authenticate(
        activity: FragmentActivity,
        config: BiometricPromptConfig,
        cipher: Cipher,
    ): BiometricPromptOutcome = error("Not used in test")
}

object StubBiometricCryptoEngine : BiometricCryptoEngine {
    override fun createEncryptCipher(): Cipher = error("Not used in test")
    override fun createDecryptCipher(iv: ByteArray): Cipher = error("Not used in test")
    override fun encrypt(cipher: Cipher, plainText: String): EncryptedBiometricPayload = error("Not used in test")
    override fun decrypt(cipher: Cipher, ciphertext: ByteArray): String = error("Not used in test")
    override fun deleteKey() = Unit
}

class InMemoryBiometricCredentialStore : BiometricCredentialStore {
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

fun createTestAuthManager(
    wanApi: WanApi,
    eventBus: FlowEventBus<AppEvent> = FlowEventBus(),
    sessionStore: AuthSessionStore = InMemorySessionStore(),
): AuthManager = AuthManager(
    wanApi = wanApi,
    cookieJar = null,
    sessionStore = sessionStore,
    biometricAuthenticator = StubBiometricAuthenticator,
    biometricCryptoEngine = StubBiometricCryptoEngine,
    biometricCredentialStore = InMemoryBiometricCredentialStore(),
    eventBus = eventBus,
)
