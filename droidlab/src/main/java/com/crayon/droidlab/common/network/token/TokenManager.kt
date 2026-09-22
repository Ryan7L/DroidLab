@file:Suppress("DEPRECATION")

package com.crayon.droidlab.common.network.token

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.core.content.edit

/**
 * 通用 Token 管理器
 *
 * 支持多个 API 的 Token 统一管理，每个 Token 通过 [name] 命名空间隔离。
 * 使用 [EncryptedSharedPreferences] 加密存储，防止 Token 被明文读取。
 *
 * ## 使用方式
 *
 * ```kotlin
 * // 1. 初始化（App.onCreate 中）
 * val tokenManager = TokenManager(context)
 *
 * // 2. 注册获取器（各 API 模块自行注册）
 * tokenManager.registerFetcher("poetry") {
 *     poetryApi.getToken().data
 * }
 *
 * // 3. 使用（在 Repository 或 ViewModel 中）
 * val token = tokenManager.getOrFetchToken("poetry")
 * ```
 *
 * ## 存储原理
 * 所有 Token 存储在同一个加密 SharedPreferences 文件中，
 * Key 格式为 `token_{name}`，不同命名空间互不干扰。
 *
 * ## 弃用说明
 * [EncryptedSharedPreferences] 和 [MasterKey] 在 security-crypto 1.1.0 中被标记为弃用，
 * Android 官方推荐迁移至 DataStore + 自定义加密，但目前无直接稳定替代品。
 * 等待官方提供稳定替代方案后再迁移，当前仍为安全可用的加密存储方案。
 */
class TokenManager(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    /** 每个命名空间的并发锁，防止同一 Token 被重复获取 */
    private val mutexMap = mutableMapOf<String, Mutex>()

    /** Token 获取器注册表 */
    private val fetchers = mutableMapOf<String, suspend () -> String?>()

    /**
     * 注册 Token 获取器
     *
     * @param name    Token 命名空间（如 "poetry"、"github"）
     * @param fetcher 远程获取 Token 的挂起函数
     */
    fun registerFetcher(name: String, fetcher: suspend () -> String?) {
        fetchers[name] = fetcher
    }

    /**
     * 获取本地 Token（可能为 null）
     *
     * @param name Token 命名空间
     */
    fun getToken(name: String): String? {
        return prefs.getString(keyFor(name), null)
    }

    /**
     * 手动保存 Token
     *
     * @param name  Token 命名空间
     * @param token Token 值
     */
    fun saveToken(name: String, token: String) {
        prefs.edit { putString(keyFor(name), token) }
    }

    /**
     * 获取 Token：本地有则直接返回，无则通过已注册的 fetcher 远程获取并持久化。
     *
     * 使用 [Mutex] 保证同一命名空间并发安全。
     *
     * @param name Token 命名空间
     * @return Token 字符串，获取失败返回 null
     * @throws IllegalStateException 未注册对应 fetcher 且本地无缓存时抛出
     */
    suspend fun getOrFetchToken(name: String): String? {
        getToken(name)?.let { return it }
        val mutex = mutexMap.getOrPut(name) { Mutex() }
        return mutex.withLock {
            // double-check：拿到锁后再检查一次
            getToken(name) ?: run {
                val fetcher = fetchers[name]
                    ?: throw IllegalStateException("No fetcher registered for token '$name'")
                val token = fetcher()
                token?.let { saveToken(name, it) }
                token
            }
        }
    }

    /**
     * 清除指定命名空间的 Token
     */
    fun clearToken(name: String) {
        prefs.edit { remove(keyFor(name)) }
    }

    /**
     * 清除所有 Token
     */
    fun clearAll() {
        prefs.edit { clear() }
    }

    private fun keyFor(name: String) = "${KEY_PREFIX}${name}"

    companion object {
        private const val PREFS_NAME = "api_token_prefs"
        private const val KEY_PREFIX = "token_"
    }
}
