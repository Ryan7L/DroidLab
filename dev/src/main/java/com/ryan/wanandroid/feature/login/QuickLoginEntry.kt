package com.ryan.wanandroid.feature.login

import com.ryan.dev.domain.model.LoginCredentials

/**
 * 快捷登录页入口模式。
 */
sealed class QuickLoginEntry {

    /** 开启快捷登录：生物认证通过后保存凭据。 */
    data class Enable(val credentials: LoginCredentials) : QuickLoginEntry()

    /** 使用快捷登录：生物认证通过后自动登录。 */
    data class Use(val fallbackToPasswordLogin: Boolean = true) : QuickLoginEntry()
}
