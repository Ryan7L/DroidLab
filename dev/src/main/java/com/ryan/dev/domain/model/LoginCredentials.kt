package com.ryan.dev.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 登录凭据（用户名 + 密码）。
 *
 * 仅用于快捷登录的加解密暂存与 Intent 传递，**不是**会话用户，
 * 会话用户统一为 [AuthModel]。
 */
@Serializable
data class LoginCredentials(
    val username: String,
    val password: String,
) : java.io.Serializable {
    val isEmpty: Boolean get() = username.isBlank() || password.isBlank()

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(raw: String): LoginCredentials? = try {
            json.decodeFromString(serializer(), raw)
        } catch (_: Exception) {
            null
        }
    }
}
