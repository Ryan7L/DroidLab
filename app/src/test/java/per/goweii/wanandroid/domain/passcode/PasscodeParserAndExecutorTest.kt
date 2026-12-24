package per.goweii.wanandroid.domain.passcode

import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import per.goweii.wanandroid.domain.activation.ActivationManager
import per.goweii.wanandroid.domain.activation.ActivationRecord
import per.goweii.wanandroid.domain.activation.ActivationStore
import per.goweii.wanandroid.domain.activation.HmacActivationCodeCodec
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import java.lang.reflect.Proxy
import javax.crypto.Cipher

class PasscodeParserAndExecutorTest {

    private lateinit var authManager: AuthManager
    private lateinit var activationManager: ActivationManager
    private var nextLoginUser: AuthDto = AuthDto(id = 101, username = "alice")

    @Before
    fun setUp() {
        PasscodeNavigator.navigate = null
        authManager = createAuthManager { nextLoginUser }
        activationManager = ActivationManager(
            authManager = authManager,
            store = object : ActivationStore {
                private var record: ActivationRecord? = null
                override fun load(): ActivationRecord? = record
                override fun save(record: ActivationRecord) {
                    this.record = record
                }

                override fun clear() {
                    record = null
                }
            },
            codec = HmacActivationCodeCodec(secret = "passcode_secret"),
        )
    }

    @After
    fun tearDown() {
        PasscodeNavigator.navigate = null
    }

    @Test
    fun `PasscodeConfig fromBuildConfig parses custom templates and falls back safely when blank`() {
        val fallback = PasscodeConfig.fromBuildConfig(
            formatTemplate = "",
            qqFlag = "",
            userProfileFlag = "",
            activationCodeFlag = "",
            webLinkFlag = "",
            aboutAuthorFlag = "",
            generateActivationCodeFlag = "",
            developerUserId = "",
        )
        assertEquals(PasscodeConfig.DEFAULT, fallback)

        val custom = PasscodeConfig.fromBuildConfig(
            formatTemplate = "【%s#%s】",
            qqFlag = "Q",
            userProfileFlag = "U",
            activationCodeFlag = "C",
            webLinkFlag = "W",
            aboutAuthorFlag = "A",
            generateActivationCodeFlag = "G",
            developerUserId = "999",
        )
        assertEquals("【", custom.prefix)
        assertEquals("#", custom.delimiter)
        assertEquals("】", custom.suffix)
        assertEquals("999", custom.developerUserId)

        val customParser = PasscodeParser(custom)
        val formatted = customParser.format(PasscodeType.WEB_LINK, "https://wanandroid.com")
        assertTrue(formatted.startsWith("【W#") && formatted.endsWith("】"))
        assertEquals(Passcode.WebLink("https://wanandroid.com"), customParser.parse("快看 $formatted"))
    }

    @Test
    fun `PasscodeParser round-trips all passcode types and handles colons and invalid percent escapes`() {
        val parser = PasscodeParser.Default

        val webText = parser.format(PasscodeType.WEB_LINK, "https://www.wanandroid.com/blog/show/2?a=1&b=2")
        assertEquals(
            Passcode.WebLink("https://www.wanandroid.com/blog/show/2?a=1&b=2"),
            parser.parse("分享文章 $webText 点击查看"),
        )

        assertEquals(
            Passcode.WebLink("https://www.wanandroid.com:443/article/1"),
            parser.parse("【wan#web:https://www.wanandroid.com:443/article/1】"),
        )

        assertEquals(
            Passcode.WebLink("https://example.com/100%ZZ"),
            parser.parse("【wan#web:https://example.com/100%ZZ】"),
        )

        assertEquals(
            Passcode.UserProfile(12345),
            parser.parse(parser.format(PasscodeType.USER_PROFILE, "uid=12345")),
        )
        assertEquals(
            Passcode.UserProfile(Passcode.UserProfile.INVALID_USER_ID),
            parser.parse("【wan#user:not_a_number】"),
        )
        assertEquals(
            Passcode.QqContact("123456789"),
            parser.parse(parser.format(PasscodeType.QQ_CONTACT, "QQ:123456789")),
        )
        assertEquals(
            Passcode.AboutAuthor,
            parser.parse(parser.format(PasscodeType.ABOUT_AUTHOR)),
        )
        assertEquals(
            Passcode.RedeemActivationCode("ABCDEF1234"),
            parser.parse(parser.format(PasscodeType.ACTIVATION_CODE, "ABCDEF1234")),
        )
        assertEquals(
            Passcode.GenerateActivationCode("999"),
            parser.parse(parser.format(PasscodeType.GENERATE_ACTIVATION_CODE, "999")),
        )
    }

    @Test
    fun `PasscodeParser handles multiple passcodes, unknown flags, and blank flags safely`() {
        val parser = PasscodeParser(
            PasscodeConfig(
                typeFlags = PasscodeConfig.DEFAULT_TYPE_FLAGS + (PasscodeType.ABOUT_AUTHOR to ""),
            ),
        )

        val multiText = "【wan#web:https://a.com】 和 【wan#user:42】"
        assertNull(parser.parse(multiText))
        assertEquals(
            listOf(Passcode.WebLink("https://a.com"), Passcode.UserProfile(42)),
            parser.parseAll(multiText),
        )

        assertEquals(
            Passcode.Unknown(rawType = "future_type", rawContent = "xyz"),
            parser.parse("【wan#future_type:xyz】"),
        )
        assertEquals(
            Passcode.Unknown(rawType = "no_delimiter", rawContent = ""),
            parser.parse("【wan#no_delimiter】"),
        )
        assertEquals(
            Passcode.Unknown(rawType = "", rawContent = "payload"),
            parser.parse("【wan#:payload】"),
        )
        assertNull(parser.parse("普通剪贴板文本"))
    }

    @Test
    fun `PasscodeExecutor dispatches navigation targets and validates invalid content`() {
        val dispatched = mutableListOf<PasscodeTarget>()
        val executor = PasscodeExecutor(
            authManager = authManager,
            activationManager = activationManager,
            navigator = { target ->
                dispatched.add(target)
                true
            },
        )

        assertEquals(
            PasscodeExecutionResult.Navigated(PasscodeTarget.Web("https://wanandroid.com")),
            executor.execute(Passcode.WebLink("https://wanandroid.com")),
        )
        assertEquals(
            PasscodeExecutionResult.Navigated(PasscodeTarget.UserProfile(88)),
            executor.execute(Passcode.UserProfile(88)),
        )
        assertEquals(
            PasscodeExecutionResult.Navigated(PasscodeTarget.QqContact("123456")),
            executor.execute(Passcode.QqContact("123456")),
        )
        assertEquals(
            PasscodeExecutionResult.Navigated(PasscodeTarget.AboutAuthor),
            executor.execute(Passcode.AboutAuthor),
        )
        assertEquals(
            PasscodeExecutionResult.Navigated(PasscodeTarget.Settings),
            executor.execute(Passcode.Unknown("v2", "data")),
        )
        assertEquals(5, dispatched.size)

        val invalidUser = executor.execute(Passcode.UserProfile(-1)) as PasscodeExecutionResult.Failed
        assertEquals(PasscodeExecutionResult.FailureReason.INVALID_CONTENT, invalidUser.reason)

        val invalidWeb = executor.execute(Passcode.WebLink("   ")) as PasscodeExecutionResult.Failed
        assertEquals(PasscodeExecutionResult.FailureReason.INVALID_CONTENT, invalidWeb.reason)

        val invalidQq = executor.execute(Passcode.QqContact("")) as PasscodeExecutionResult.Failed
        assertEquals(PasscodeExecutionResult.FailureReason.INVALID_CONTENT, invalidQq.reason)

        val defaultNavExecutor = PasscodeExecutor(
            authManager = authManager,
            activationManager = activationManager,
        )
        val unconfigured = defaultNavExecutor.execute(Passcode.AboutAuthor) as PasscodeExecutionResult.Failed
        assertEquals(PasscodeExecutionResult.FailureReason.NAVIGATOR_NOT_CONFIGURED, unconfigured.reason)
    }

    @Test
    fun `PasscodeExecutor handles RedeemActivationCode and developer GenerateActivationCode end-to-end`() = runTest {
        val devParser = PasscodeParser(PasscodeConfig(developerUserId = "999"))
        val executor = PasscodeExecutor(
            authManager = authManager,
            activationManager = activationManager,
            parser = devParser,
            navigator = { true },
        )

        val notLoggedRedeem = executor.execute(Passcode.RedeemActivationCode("ANY")) as PasscodeExecutionResult.Failed
        assertEquals(PasscodeExecutionResult.FailureReason.NOT_LOGGED_IN, notLoggedRedeem.reason)

        val notLoggedGen = executor.execute(Passcode.GenerateActivationCode("101")) as PasscodeExecutionResult.Failed
        assertEquals(PasscodeExecutionResult.FailureReason.NOT_LOGGED_IN, notLoggedGen.reason)

        nextLoginUser = AuthDto(id = 101, username = "alice")
        authManager.login("alice", "123456")
        val deniedGen = executor.execute(Passcode.GenerateActivationCode("101")) as PasscodeExecutionResult.Failed
        assertEquals(PasscodeExecutionResult.FailureReason.PERMISSION_DENIED, deniedGen.reason)

        nextLoginUser = AuthDto(id = 999, username = "dev")
        authManager.login("dev", "123456")
        val generated = executor.execute(Passcode.GenerateActivationCode("101"))
            as PasscodeExecutionResult.ActivationCodeGenerated
        assertEquals("101", generated.targetUserId)
        assertEquals(32, generated.activationCode.length)

        val redeemPasscode = devParser.parse(generated.passcodeText) as Passcode.RedeemActivationCode
        assertEquals(generated.activationCode, redeemPasscode.code)

        nextLoginUser = AuthDto(id = 101, username = "alice")
        authManager.login("alice", "123456")
        assertEquals(PasscodeExecutionResult.Activated, executor.execute(redeemPasscode))
        assertTrue(activationManager.isCurrentUserActivated())

        val wrongCode = executor.execute(Passcode.RedeemActivationCode("WRONG")) as PasscodeExecutionResult.Failed
        assertEquals(PasscodeExecutionResult.FailureReason.INVALID_ACTIVATION_CODE, wrongCode.reason)
        assertFalse(activationManager.verifyCode("101", "WRONG"))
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
