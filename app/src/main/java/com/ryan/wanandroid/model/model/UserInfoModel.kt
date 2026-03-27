package com.ryan.wanandroid.model.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient


/**
 * 用户信息展示模型（内存 + 持久化）
 *
 * 安全原则：不存储任何形式的明文密码。
 * 登录凭证（账号 + 密码）由 [BiometricCredentialStore] 单独加密管理。
 *
 */
@Parcelize
@Serializable
data class UserInfoModel(
    val email: String?,
    val username: String,
    val id: Int,
    val sex: Int,
    val signature: String?,
    val avatar: String?,
    val cover: String?,
) : Parcelable

/**
 * 登录凭证载体，仅在内存中流转，不落盘。
 * 生物认证加密存储时，加密的是此对象的序列化内容。
 */
@Serializable
data class LoginCredential(
    val username: String,
    val password: String
)