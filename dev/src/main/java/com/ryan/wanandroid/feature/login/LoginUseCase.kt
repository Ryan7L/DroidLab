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

/**
 * 退出登录用例。
 *
 * 顺序：服务端注销（使 Cookie 失效）→ 本地会话 + Cookie 清理。
 * 服务端失败也会清本地，避免停在「半登录」状态。
 *
 * TODO: 旧栈 `MineRequest.logout` 已废弃，统一走 [WanRepo.logout]。
 *       双网络栈 Cookie 清理见 `UserSessionManager.registerLogoutCleaner`。
 */
object LogoutUseCase {

    suspend fun logout(): Result<Unit> {
        val server = WanRepo.logout().map { }
        UserSessionManager.get().logout()
        return server
    }
}
