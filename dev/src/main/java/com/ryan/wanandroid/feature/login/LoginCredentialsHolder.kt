package com.ryan.wanandroid.feature.login

import com.ryan.dev.domain.model.LoginCredentials

/**
 * 进程内一次性传递登录凭据，避免密码塞进 Intent Extra。
 *
 * 写入后由 QuickLoginActivity 立刻 [consume]；不落盘、不进日志。
 */
object LoginCredentialsHolder {

    @Volatile
    private var pending: LoginCredentials? = null

    fun set(credentials: LoginCredentials) {
        pending = credentials
    }

    /** 取出并清空，保证只消费一次。 */
    fun consume(): LoginCredentials? = pending.also { pending = null }
}
