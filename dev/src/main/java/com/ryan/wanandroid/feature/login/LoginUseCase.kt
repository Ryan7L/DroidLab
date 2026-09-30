package com.ryan.wanandroid.feature.login

import com.ryan.dev.data.mapper.toModel
import com.ryan.dev.data.repository.WanRepo
import com.ryan.dev.domain.model.AuthModel
import com.ryan.dev.utils.session.UserSessionManager

/**
 * 登录/注册用例：请求 → 写会话 → 返回 [AuthModel]。
 * AuthViewModel 与 QuickAuthViewModel 共用，避免两处复制。
 */
object LoginUseCase {

    suspend fun login(username: String, password: String): Result<AuthModel> {
        return WanRepo.login(username, password)
            .map { it.toModel() }
            .onSuccess { UserSessionManager.get().onLoginSuccess(it) }
            .onFailure { UserSessionManager.get().logout() }
    }

    suspend fun register(
        username: String,
        password: String,
        repassword: String,
    ): Result<AuthModel> {
        return WanRepo.register(username, password, repassword)
            .map { it.toModel() }
            .onSuccess { UserSessionManager.get().onLoginSuccess(it) }
            .onFailure { UserSessionManager.get().logout() }
    }
}
