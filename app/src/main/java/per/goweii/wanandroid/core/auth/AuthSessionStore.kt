package per.goweii.wanandroid.core.auth

import android.content.Context
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.network.NetworkConfig
import per.goweii.wanandroid.core.storage.SharedPrefsHelper
import kotlinx.serialization.json.Json

/**
 * 用户会话快照本地存储接口。
 */
interface AuthSessionStore {
    /** 读取本地会话快照；未保存或反序列化失败时返回 `null`。 */
    fun load(): AuthSession?

    /** 持久化会话快照（实现方应确保存储前剔除密码字段）。 */
    fun save(session: AuthSession)

    /** 清除本地会话快照。 */
    fun clear()
}

/**
 * 基于 [SharedPrefsHelper] + `kotlinx.serialization` 的会话快照存储实现。
 *
 * 仅存储非敏感的展示型用户信息（不含明文密码），并在反序列化异常时自动清理损坏数据。
 */
class SharedPrefsAuthSessionStore(
    context: Context,
    private val json: Json = NetworkConfig.DEFAULT_JSON,
    prefsName: String = PREFS_NAME,
) : AuthSessionStore {

    private val prefs = SharedPrefsHelper(context.applicationContext, prefsName)

    override fun load(): AuthSession? {
        val rawSessionJson = prefs.getStringOrNull(KEY_SESSION_JSON) ?: return null
        return runCatching {
            json.decodeFromString<AuthSession>(rawSessionJson)
        }.onFailure { throwable ->
            AppLogger.w("会话快照解析失败，自动清理旧数据", throwable, tag = TAG)
            clear()
        }.getOrNull()
    }

    override fun save(session: AuthSession) {
        runCatching {
            // 防御性清空可能残留的 password 字段，避免写入非加密存储
            val sanitizedSession = session.copy(user = session.user.copy(password = ""))
            prefs.putString(KEY_SESSION_JSON, json.encodeToString(sanitizedSession))
        }.onFailure { throwable ->
            AppLogger.w("会话快照写入失败", throwable, tag = TAG)
        }
    }

    override fun clear() {
        prefs.remove(KEY_SESSION_JSON)
    }

    companion object {
        private const val TAG = "AuthSessionStore"
        private const val PREFS_NAME = "wanandroid_auth_session_prefs"
        private const val KEY_SESSION_JSON = "auth_session_v1"
    }
}
